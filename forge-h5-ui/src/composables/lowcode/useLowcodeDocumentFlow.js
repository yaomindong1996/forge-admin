import api from '@/api'
import {
  CREATE_SUBMIT_KEY,
  useAuthStore,
  useBadgeStore,
  useDocumentFlowStore,
  useInitiatorSelectStore,
} from '@/store'
import { showConfirmDialog } from '@/utils/dialog'
import {
  DOCUMENT_FLOW_ACTION,
  collectProcessStartActions,
  resolveProcessRunFailure,
} from '@/utils/document-flow-actions'
import { normalizeInitiatorSelectNodes } from '@/utils/initiator-select'
import { actionVisible } from '@/utils/lowcode-runtime'
import { buildFlowTaskDetailUrl } from '@/utils/message-flow-navigation'
import { toast } from '@/utils/notify'
import { FLOW_PERMISSIONS } from '@/utils/permission'

/**
 * 低代码单据审批：按钮来自后端运行态 runtimeActions，前端只负责交互编排。
 * getContext 返回 { objectCode, recordId, mode, config, record }；persist 复用页面保存逻辑并返回保存结果。
 * config 中投影的业务流程启动动作（START_PROCESS）与对象主流程并存，按记录显示条件过滤。
 */
export function useLowcodeDocumentFlow({ getContext, validate, persist, reloadDetail, handleError }) {
  const store = useDocumentFlowStore()
  const authStore = useAuthStore()
  const initiatorStore = useInitiatorSelectStore()
  const badgeStore = useBadgeStore()
  let loadSeq = 0
  let loadedRecordKey = ''

  // —— 运行态加载 ——
  async function load() {
    const { objectCode, recordId } = getContext()
    const seq = ++loadSeq
    // 切换记录时先清空，避免按钮仍指向上一条单据的流程实例；同一记录刷新保留旧状态，避免状态卡闪烁。
    const recordKey = `${objectCode || ''}:${recordId || ''}`
    if (recordKey !== loadedRecordKey) store.setRuntime(null)
    loadedRecordKey = recordKey
    syncPermissions()
    syncProcessActions()
    if (!objectCode || !recordId || !authStore.hasPermission(FLOW_PERMISSIONS.runtime)) {
      store.setRuntime(null)
      return null
    }
    try {
      const response = await api.getBusinessDocumentRuntime(objectCode, recordId)
      if (seq === loadSeq) store.setRuntime(response?.data || null)
    }
    catch (error) {
      // 未启用单据模式的对象同样会走到这里，详情页不展示审批区即可。
      if (seq === loadSeq) store.setRuntime(null)
    }
    return store.runtime
  }

  // 新建页初始化表单时也会调用：此时渲染配置已加载，指定了业务流程的新建页在这里同步按钮。
  function reset() {
    loadSeq += 1
    loadedRecordKey = ''
    store.reset()
    syncPermissions()
    if (store.createProcessCode && getContext().mode === 'create') syncProcessActions()
  }

  function setCreateSubmit(enabled) {
    store.createSubmit = Boolean(enabled)
    syncPermissions()
  }

  function setCreateProcess(processCode) {
    store.createProcessCode = String(processCode || '').trim()
  }

  function syncPermissions() {
    const { config } = getContext()
    const access = config?.operationAccess?.flowActions
    store.permissions = {
      start: authStore.hasPermission(FLOW_PERMISSIONS.start) && access?.startFlow !== false,
      resubmit: authStore.hasPermission(FLOW_PERMISSIONS.start) && access?.resubmitFlow !== false,
      withdraw: authStore.hasPermission(FLOW_PERMISSIONS.withdraw),
      processStart: authStore.hasPermission(FLOW_PERMISSIONS.processStart),
    }
  }

  function syncProcessActions() {
    const { config, record } = getContext()
    store.setProcessActions(collectProcessStartActions(config).filter(action =>
      config?.operationAccess?.flowActions?.[action.key] !== false && actionVisible(action, record || {})))
  }

  // —— 动作分发 ——
  async function run(button) {
    if (!button || button.disabled || store.loadingKey) return
    if (button.actionType === DOCUMENT_FLOW_ACTION.HANDLE) {
      openTask()
      return
    }
    store.loadingKey = button.key
    try {
      if (button.key === CREATE_SUBMIT_KEY) await submitCreated()
      else if (button.actionType === DOCUMENT_FLOW_ACTION.START) await submitExisting()
      else if (button.actionType === DOCUMENT_FLOW_ACTION.RESUBMIT) await resubmit()
      else if (button.actionType === DOCUMENT_FLOW_ACTION.WITHDRAW) await withdraw()
      else if (button.actionType === DOCUMENT_FLOW_ACTION.START_PROCESS) await startProcess(button)
    }
    catch (error) {
      handleError(error)
    }
    finally {
      store.loadingKey = ''
    }
  }

  async function confirm(title, description, isDestructive = false) {
    return showConfirmDialog({ title, description, isDestructive })
  }

  // 新建/编辑态先保存表单，详情态直接使用已保存记录。
  async function saveIfEditing() {
    if (getContext().mode === 'detail') return true
    const saved = await persist({ validate: false, navigate: false, notify: false, requireRecordId: true })
    return Boolean(saved)
  }

  async function submitCreated() {
    if (!validate()) return
    if (!await confirm('提交审批', '将先保存当前填写内容，再提交审批，确认继续吗？')) return
    if (!await saveIfEditing()) return
    const runtime = await load()
    const canStart = (runtime?.runtimeActions || []).some(action =>
      action?.visible !== false && String(action?.actionType || action?.key || '').toUpperCase() === DOCUMENT_FLOW_ACTION.START)
    if (!canStart) {
      toast('已保存，当前单据暂不可提交审批', { type: 'warning' })
      await reloadDetail(getContext().recordId)
      return
    }
    await startFlow()
  }

  async function submitExisting() {
    if (getContext().mode !== 'detail' && !validate()) return
    if (!await confirm('提交审批', '确认提交该单据进入审批吗？')) return
    if (!await saveIfEditing()) return
    await startFlow()
  }

  // 自选审批人节点必须全部选择后才能发起，取消选择则不发起。
  async function startFlow() {
    const { objectCode, recordId } = getContext()
    const configResponse = await api.getBusinessFlowStartConfig(objectCode)
    const nodes = configResponse?.data?.initiatorSelectNodes || []
    let variables = {}
    if (normalizeInitiatorSelectNodes(nodes).length) {
      const selections = await initiatorStore.open(nodes)
      if (!selections) {
        toast('已取消提交，单据已保存', { type: 'info' })
        await reloadDetail(recordId)
        return
      }
      variables = { PROCESS_START_USER: selections }
    }
    await api.startBusinessDocumentFlow({ objectCode, recordId, variables })
    await afterSuccess('已提交审批', recordId)
  }

  // 应用级业务流程：与管理端共用 start-config / start 接口，新建页同样先保存再发起。
  async function startProcess(button) {
    const editing = getContext().mode !== 'detail'
    if (editing && !validate()) return
    const description = button.confirmText
      || (editing ? `将先保存当前填写内容，再发起「${button.label}」，确认继续吗？` : `确认发起「${button.label}」吗？`)
    if (!await confirm(button.label, description)) return
    if (!await saveIfEditing()) return
    const { objectCode, recordId } = getContext()
    const configResponse = await api.getBusinessProcessStartConfig(button.applicationCode, button.processCode)
    const nodes = configResponse?.data?.initiatorSelectNodes || []
    let variables = {}
    if (normalizeInitiatorSelectNodes(nodes).length) {
      const selections = await initiatorStore.open(nodes)
      if (!selections) {
        toast(editing ? '已取消发起，单据已保存' : '已取消发起', { type: 'info' })
        await reloadDetail(recordId)
        return
      }
      variables = { PROCESS_START_USER: selections }
    }
    const response = await api.startBusinessProcess(button.applicationCode, button.processCode, {
      recordId: String(recordId),
      objectCode: button.objectCode || objectCode,
      variables,
    })
    // 失败的运行不计入已发起，按钮保留以便处理原因后重试（与管理端一致）
    const failure = resolveProcessRunFailure(response?.data)
    if (failure) {
      toast(`业务流程启动失败：${failure}`, { type: 'warning' })
      await reloadDetail(recordId)
      return
    }
    await afterSuccess('业务流程已启动', recordId)
  }

  async function resubmit() {
    const runtime = store.runtime || {}
    const task = runtime.myTask || {}
    if (!task.taskId) throw new Error('未找到待重新提交的任务，请刷新后重试')
    if (getContext().mode !== 'detail' && !validate()) return
    if (!await confirm('重新提交', '确认按当前内容重新提交审批吗？')) return
    if (!await saveIfEditing()) return
    await api.resubmitBusinessDocumentFlow({
      taskId: task.taskId,
      taskDefKey: task.taskDefKey,
      processInstanceId: task.processInstanceId || runtime.processInstanceId,
      businessKey: runtime.businessKey,
    })
    await afterSuccess('已重新提交', getContext().recordId)
  }

  async function withdraw() {
    const runtime = store.runtime || {}
    const { objectCode, recordId } = getContext()
    if (!await confirm('撤回审批', '撤回后流程将终止，可修改后重新提交，确认撤回吗？', true)) return
    await api.withdrawBusinessDocumentFlow({
      objectCode,
      recordId,
      processInstanceId: runtime.processInstanceId,
      businessKey: runtime.businessKey,
      comment: '申请人撤回',
    })
    await afterSuccess('已撤回', recordId)
  }

  function openTask() {
    const url = buildFlowTaskDetailUrl(store.runtime?.myTask?.taskId)
    if (!url) {
      toast('未找到待办任务，请刷新后重试', { type: 'warning' })
      return
    }
    uni.navigateTo({ url })
  }

  async function afterSuccess(message, recordId) {
    toast(message, { type: 'success' })
    badgeStore.refresh().catch(() => {})
    await reloadDetail(recordId)
  }

  return { load, reset, run, setCreateSubmit, setCreateProcess }
}
