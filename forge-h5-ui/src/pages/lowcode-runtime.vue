<template>
  <AiLayoutPage
    :title="pageChrome.title"
    :subtitle="pageChrome.subtitle"
    :show-nav="false"
    :safe-bottom="pageChrome.safeBottom"
    :padded="pageChrome.padded"
    :refresher-enabled="mode === 'list'"
    :refreshing="listRefreshing"
    @refresh="refreshListByPull"
  >
    <AiFeedbackHost />
    <InitiatorSelectSheet />
    <view v-if="loading" class="runtime-state">
      <AiListSkeleton :rows="4" />
    </view>
    <view v-else-if="errorMessage" class="runtime-state">
      <AiResult type="error" :title="errorMessage" description="请检查应用发布状态或联系管理员" />
      <AiButton block variant="secondary" @click="loadRuntime">重新加载</AiButton>
    </view>

    <LowcodeRuntimeList
      v-else-if="mode === 'list'"
      :config="config" :title="title" :total="total" :page="page" :page-size="pageSize"
      :search-expanded="searchExpanded" :search-fields="searchFields" :search-data="searchData"
      :records="records" :columns="visibleColumns" :dict-options="dictOptions"
      :context="searchRuntimeContext" :permissions="authStore.permissions"
      @toggle-search="toggleSearch" @create="openCreate" @search-change="loadListDebounced"
      @reset-search="resetSearch" @search="loadList" @open-row="openDetail"
      @action="runAction" @change-page="changePage"
    />

    <view v-else class="runtime-detail-workspace">
      <view class="runtime-detail-main">
      <!-- 单据审批状态；页面配置了自定义底部栏时按钮放在状态卡内 -->
      <LowcodeDocumentFlowStatus :show-actions="!defaultFooterVisible" @action="runDocumentFlowAction" />
      <LowcodeFlowTimeline
        v-if="flowInteraction.timeline.enabled && (flowHistoryLoading || flowHistory.length)"
        :title="flowInteraction.timeline.title" :loading="flowHistoryLoading" :items="flowHistory"
      />
      <template v-if="hasComposedPageZones">
        <template v-for="zone in runtimePageZones" :key="zone.zoneId">
          <PageSectionRenderer
            v-if="zone.zoneType === 'form' && runtimeZoneHasSections(zone)"
            :sections="runtimeZonePageSections(zone)"
            :main-fields="runtimeZoneMainFields(zone)"
            :main-data="mainData"
            :children="allChildren"
            :child-data="childData"
            :mode="mode"
            :dict-options="dictOptions"
            :runtime-context="runtimeContext"
            :bottom-bar="runtimeZoneBottomBar(zone)"
            :bottom-action-loading="bottomActionLoading"
            :permissions="authStore.permissions"
            :field-linkages="runtimeZoneFieldLinkages(zone)"
            :flow-interaction="flowInteraction"
            :current-flow-node-key="currentFlowNodeKey"
            @main-field-event="payload => handleRuntimeZoneFieldEvent(zone, payload)"
            @child-field-event="payload => handleChildFieldEvent(payload.child, payload.row, payload.payload)"
            @add-child-row="addChildRow"
            @remove-child-row="payload => removeChildRow(payload.child, payload.index)"
            @set-child-form-ref="payload => setChildFormRef(payload.child, payload.row, payload.rowIndex, payload.instance)"
            @set-main-form-ref="payload => setMainSectionFormRef(zone, payload)"
            @bottom-action="handleBottomAction"
            @child-action="payload => runAction(payload.action, payload.row, payload.child)"
            @child-toolbar-action="payload => handleToolbarAction(payload.action, payload.child)"
          />
          <view v-else-if="zone.zoneType === 'form'" class="runtime-form-card">
            <view class="runtime-form-card__head">
              <text class="runtime-form-card__title">{{ mode === 'create' ? '新建' : mode === 'detail' ? '详情' : '编辑' }}{{ title }}</text>
              <text class="runtime-form-card__desc">填写后保存，字段会按配置自动联动</text>
            </view>
            <LowcodeForm
              :ref="instance => setRuntimeFormRef(zone, instance)"
              :fields="runtimeZoneMainFields(zone)"
              :nodes="runtimeZoneNodes(zone)"
              :data="mainData"
              :dict-options="dictOptions"
              :readonly="mode === 'detail'"
              :context="runtimeContext"
              :field-linkages="runtimeZoneFieldLinkages(zone)"
              @field-event="payload => handleRuntimeZoneFieldEvent(zone, payload)"
              @action="handleInlineNodeAction"
            />
          </view>
          <view v-else-if="zone.zoneType === 'actions'" class="runtime-zone-actions">
            <AiButton
              v-for="action in runtimeZoneActions(zone)"
              :key="action.actionCode || action.key || action.type || action.label"
              :variant="action.variant || 'secondary'"
              size="sm"
              :disabled="action.disabled === true"
              @click="handleRuntimeZoneAction(action)"
            >
              {{ action.label || action.actionName || action.actionCode || action.type }}
            </AiButton>
          </view>
          <LowcodeChildCards
            v-else-if="zone.zoneType === 'list'" :children="runtimeZoneChildren(zone)" :mode="mode"
            :child-data="childData" :dict-options="dictOptions" :context="runtimeContext"
            :field-linkages="runtimeZoneFieldLinkages(zone)" :config="config" :permissions="authStore.permissions"
            @toolbar-action="payload => handleToolbarAction(payload.action, payload.child)" @add-row="addChildRow"
            @remove-row="payload => removeChildRow(payload.child, payload.index)"
            @set-form-ref="payload => setChildFormRef(payload.child, payload.row, payload.rowIndex, payload.instance)"
            @field-event="payload => handleChildFieldEvent(payload.child, payload.row, payload.payload)"
            @row-action="payload => runAction(payload.action, payload.row, payload.child)"
          />
        </template>
        <LowcodeRuntimeFooter
          v-if="!hasComposedBottomBar" :mode="mode" :saving="saving" :can-edit="canEdit" :can-save="canSave"
          @cancel="goList" @save="save" @edit="openEdit" @flow-action="runDocumentFlowAction"
        />
      </template>

      <template v-else-if="hasPageSections">
        <PageSectionRenderer
          :sections="pageSections"
          :main-fields="mainFields"
          :main-data="mainData"
          :children="allChildren"
          :child-data="childData"
          :mode="mode"
          :dict-options="dictOptions"
          :runtime-context="runtimeContext"
          :bottom-bar="bottomBar"
          :bottom-action-loading="bottomActionLoading"
          :permissions="authStore.permissions"
          :field-linkages="fieldLinkages"
          :flow-interaction="flowInteraction"
          :current-flow-node-key="currentFlowNodeKey"
          @main-field-event="handleMainFieldEvent"
          @child-field-event="payload => handleChildFieldEvent(payload.child, payload.row, payload.payload)"
          @add-child-row="addChildRow"
          @remove-child-row="payload => removeChildRow(payload.child, payload.index)"
          @set-child-form-ref="payload => setChildFormRef(payload.child, payload.row, payload.rowIndex, payload.instance)"
          @set-main-form-ref="payload => setMainSectionFormRef(null, payload)"
          @bottom-action="handleBottomAction"
          @child-action="payload => runAction(payload.action, payload.row, payload.child)"
          @child-toolbar-action="payload => handleToolbarAction(payload.action, payload.child)"
        />
        <LowcodeRuntimeFooter
          v-if="!hasConfiguredBottomBar" :mode="mode" :saving="saving" :can-edit="canEdit" :can-save="canSave"
          @cancel="goList" @save="save" @edit="openEdit" @flow-action="runDocumentFlowAction"
        />
      </template>

      <template v-else>
        <view class="runtime-form-card">
          <view class="runtime-form-card__head">
            <text class="runtime-form-card__title">{{ mode === 'create' ? '新建' : mode === 'detail' ? '详情' : '编辑' }}{{ title }}</text>
            <text class="runtime-form-card__desc">{{ mode === 'detail' ? '只读查看已保存信息' : '填写后保存，字段会按配置自动联动' }}</text>
          </view>
          <LowcodeForm
            ref="mainFormRef"
            :fields="mainFields"
            :nodes="mainNodes"
            :data="mainData"
            :dict-options="dictOptions"
            :readonly="mode === 'detail'"
            :context="runtimeContext"
            :field-linkages="fieldLinkages"
            @field-event="handleMainFieldEvent"
            @action="handleInlineNodeAction"
          />
        </view>

        <LowcodeChildCards
          :children="visibleChildren" :mode="mode" :child-data="childData" :dict-options="dictOptions"
          :context="runtimeContext" :field-linkages="fieldLinkages" :config="config" :permissions="authStore.permissions"
          @toolbar-action="payload => handleToolbarAction(payload.action, payload.child)" @add-row="addChildRow"
          @remove-row="payload => removeChildRow(payload.child, payload.index)"
          @set-form-ref="payload => setChildFormRef(payload.child, payload.row, payload.rowIndex, payload.instance)"
          @field-event="payload => handleChildFieldEvent(payload.child, payload.row, payload.payload)"
          @row-action="payload => runAction(payload.action, payload.row, payload.child)"
        />

        <LowcodeRuntimeFooter
          :mode="mode" :saving="saving" :can-edit="canEdit" :can-save="canSave"
          @cancel="goList" @save="save" @edit="openEdit" @flow-action="runDocumentFlowAction"
        />
      </template>
      </view>
      <AiHelpPanel
        class="runtime-detail-help"
        :title="mode === 'detail' ? '查看说明' : '填写说明'"
        :description="mode === 'detail' ? '当前页面为只读状态。' : '按页面配置完成必填信息后保存。'"
        :items="runtimeHelpItems"
      />
    </view>
  </AiLayoutPage>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { onLoad, onShow, onUnload } from '@dcloudio/uni-app'
import { storeToRefs } from 'pinia'
import AiButton from '@/components/AiButton.vue'
import AiFeedbackHost from '@/components/feedback/AiFeedbackHost.vue'
import AiHelpPanel from '@/components/AiHelpPanel.vue'
import AiLayoutPage from '@/components/AiLayoutPage.vue'
import AiListSkeleton from '@/components/AiListSkeleton.vue'
import AiResult from '@/components/AiResult.vue'
import InitiatorSelectSheet from '@/components/flow/InitiatorSelectSheet.vue'
import LowcodeChildCards from '@/components/lowcode/LowcodeChildCards.vue'
import LowcodeDocumentFlowStatus from '@/components/lowcode/LowcodeDocumentFlowStatus.vue'
import LowcodeFlowTimeline from '@/components/lowcode/LowcodeFlowTimeline.vue'
import LowcodeForm from '@/components/lowcode/LowcodeForm.vue'
import LowcodeRuntimeList from '@/components/lowcode/LowcodeRuntimeList.vue'
import LowcodeRuntimeFooter from '@/components/lowcode/LowcodeRuntimeFooter.vue'
import PageSectionRenderer from '@/components/lowcode/PageSectionRenderer.vue'
import { useLowcodeDocumentFlow } from '@/composables/lowcode/useLowcodeDocumentFlow'
import { useLowcodeFieldEvents } from '@/composables/lowcode/useLowcodeFieldEvents'
import { useLowcodeFlowRuntime } from '@/composables/lowcode/useLowcodeFlowRuntime'
import { useLowcodeFormRegistry } from '@/composables/lowcode/useLowcodeFormRegistry'
import { useLowcodeRuntimeData } from '@/composables/lowcode/useLowcodeRuntimeData'
import api from '@/api'
import { useAuthStore, useInitiatorSelectStore, useLowcodeRuntimeStore } from '@/store'
import { showActionSheetDialog, showConfirmDialog, showPromptDialog } from '@/utils/dialog'
import { toast } from '@/utils/notify'
import {
  actionInputSchema,
  actionVisible,
  buildActionPayload,
  hasActionPermission,
  resolveActionDefinition,
  resolveActionPermission,
} from '@/utils/lowcode-runtime'

const authStore = useAuthStore()
const listRefreshing = ref(false)
const runtimeStore = useLowcodeRuntimeStore()
const {
  configKey, title, loading, saving, errorMessage, config, mode, currentId, records, total, page,
  searchExpanded, bottomActionLoading, formDesignerSchema, runtimePageZones, hasComposedPageZones,
  mainFields, mainNodes, searchFields, visibleColumns, hasPageSections, pageSections, flowInteraction,
  bottomBar, fieldLinkages, allChildren, visibleChildren, currentFlowNodeKey, currentFlowTaskId,
  currentProcessInstanceId, hasConfiguredBottomBar, canEdit, canSave, pageChrome,
} = storeToRefs(runtimeStore)
const { routeQuery, searchData, mainData, childData, dictOptions } = runtimeStore
const pageSize = runtimeStore.pageSize
watch(title, value => {
  if (value) uni.setNavigationBarTitle({ title: value })
})
const runtimeHelpItems = computed(() => mode.value === 'detail'
  ? ['字段内容来自当前业务记录', '附件、明细和关联信息保持只读展示']
  : ['带 * 的字段为必填项', '关联选项会根据当前表单内容实时更新', '确认信息无误后再保存提交'])
const hasComposedBottomBar = computed(() => runtimePageZones.value.some(zone => {
  const schema = runtimeZoneFormSchema(zone)
  const hasBar = Array.isArray(schema?.bottomBar?.actions) && schema.bottomBar.actions.length > 0
  const hasSave = zone.zoneType === 'actions' && runtimeZoneActions(zone).some(action => String(action.type || '').toLowerCase() === 'save')
  return hasBar || hasSave
}))
// 与模板中三处 LowcodeRuntimeFooter 的 v-if 保持一致。
const defaultFooterVisible = computed(() => {
  if (hasComposedPageZones.value) return !hasComposedBottomBar.value
  if (hasPageSections.value) return !hasConfiguredBottomBar.value
  return true
})
const runtimeContext = computed(() => ({
  routeQuery,
  user: authStore.userInfo || {},
  currentUser: authStore.userInfo || {},
}))
const formRegistry = useLowcodeFormRegistry({
  isComposedPage: () => hasComposedPageZones.value,
  hasPageSections: () => hasPageSections.value,
  notify: toast,
})
const {
  mainFormRef, childRowScope, setChildFormRef, setRuntimeFormRef, setMainSectionFormRef,
  validateForms, clearChildForms, dispose: disposeFormRegistry,
} = formRegistry
const { dispatchFieldEvent, cancelFieldEvents } = useLowcodeFieldEvents({
  api,
  routeQuery,
  getContext: () => runtimeContext.value,
  getRowScope: row => childRowScope(row),
  notify: toast,
})
const searchRuntimeContext = computed(() => ({ ...runtimeContext.value, isSearch: true }))
const { flowHistory, flowHistoryLoading, loadFlowHistoryIfNeeded, runFlowAction } = useLowcodeFlowRuntime({
  api,
  getInteraction: () => flowInteraction.value,
  getTaskContext: () => ({
    taskId: currentFlowTaskId.value,
    processInstanceId: currentProcessInstanceId.value,
    taskDefKey: currentFlowNodeKey.value,
    objectCode: config.value.objectCode,
    recordId: mainData.id || currentId.value,
  }),
  confirmAction,
  promptActionInput,
  notify: toast,
  reload: id => runtimeData.loadDetail(id),
})
const documentFlow = useLowcodeDocumentFlow({
  getContext: () => ({
    objectCode: config.value.objectCode,
    recordId: mainData.id || mainData[config.value.rowKey || 'id'] || currentId.value,
    mode: mode.value,
    config: config.value,
    record: mainData,
  }),
  validate: () => validateForms(),
  persist: options => persistRecord(options),
  reloadDetail: id => { runtimeStore.openDetail({ [config.value.rowKey || 'id']: id }); return loadDetail(id) },
  handleError,
})
const initiatorSelectStore = useInitiatorSelectStore()
const runtimeData = useLowcodeRuntimeData({
  runtimeStore,
  api,
  getMainFields: () => mainFields.value,
  getChildren: () => allChildren.value,
  onFormLoad: dispatchFormLoad,
  onDetailLoaded: () => Promise.all([loadFlowHistoryIfNeeded(), documentFlow.load()]),
  onFormReset: () => { flowHistory.value = []; clearChildForms(); documentFlow.reset() },
  handleError,
})
const { loadRuntime, loadList, loadListDebounced, resetSearch, loadDetail, initializeForm, dispose: disposeRuntimeData } = runtimeData

async function refreshListByPull() {
  if (mode.value !== 'list' || listRefreshing.value) return
  listRefreshing.value = true
  try { await loadList() }
  catch (error) { handleError(error) }
  finally { listRefreshing.value = false }
}

onLoad(async query => {
  runtimeStore.initializeRoute(query || {})
  documentFlow.setCreateSubmit(query?.flow === '1')
  documentFlow.setCreateProcess(query?.process)
  await loadRuntime()
})

// 从审批详情等页面返回时审批状态可能已变化；首次展示由 onLoad 负责，不重复加载
let pageShownOnce = false
onShow(() => {
  if (!pageShownOnce) {
    pageShownOnce = true
    return
  }
  if (mode.value === 'detail' && currentId.value && !loading.value)
    loadDetail(currentId.value).catch(handleError)
})

onUnload(() => {
  documentFlow.reset()
  initiatorSelectStore.cancel()
  disposeRuntimeData()
  cancelFieldEvents()
  disposeFormRegistry()
})

function childRows(child) { return runtimeStore.childRows(child) }
function addChildRow(child) { runtimeStore.addChildRow(child) }
function removeChildRow(child, index) { runtimeStore.removeChildRow(child, index) }

function runtimeZoneFormSchema(zone) { return runtimeStore.runtimeZoneFormSchema(zone) }
function runtimeZoneMainFields(zone) { return runtimeStore.runtimeZoneMainFields(zone) }
function runtimeZoneNodes(zone) { return runtimeStore.runtimeZoneNodes(zone) }
function runtimeZoneHasSections(zone) { return runtimeStore.runtimeZoneHasSections(zone) }
function runtimeZonePageSections(zone) { return runtimeStore.runtimeZonePageSections(zone) }
function runtimeZoneBottomBar(zone) { return runtimeStore.runtimeZoneBottomBar(zone) }
function runtimeZoneFieldLinkages(zone) { return runtimeStore.runtimeZoneFieldLinkages(zone) }

function runtimeZoneActions(zone = {}) {
  const configured = Array.isArray(zone?.props?.actions)
    ? zone.props.actions
    : Array.isArray(zone?.actions) ? zone.actions : []
  const fallback = Array.isArray(config.value?.options?.actions) ? config.value.options.actions : []
  const source = configured.length ? configured : fallback
  return source
    .map(action => typeof action === 'string' ? resolveActionDefinition(config.value, { actionCode: action }) : resolveActionDefinition(config.value, action))
    .filter(action => action && actionVisible(action, mainData))
    .filter(action => canSave.value || String(action.type).toLowerCase() !== 'save')
    .map(action => resolveActionPermission(action, authStore.permissions))
    .filter(Boolean)
}

function runtimeZoneChildren(zone) { return runtimeStore.runtimeZoneChildren(zone) }

async function handleRuntimeZoneAction(action) {
  const type = String(action?.type || '').toLowerCase()
  if (['save', 'reset', 'action', 'cancel', 'flow_action'].includes(type)) {
    await handleBottomAction(action)
    return
  }
  await runAction(action, mainData)
}

async function handleInlineNodeAction(action = {}) {
  const resolved = { ...(action.props || {}), ...action }
  if (String(resolved.type || '').toLowerCase() === 'back') {
    goBack()
    return
  }
  if (!resolved.actionCode && !resolved.key && !resolved.type) {
    toast('该页面操作尚未绑定业务动作', { type: 'warning' })
    return
  }
  await handleRuntimeZoneAction(resolved)
}

function goBack() {
  const pages = getCurrentPages()
  if (pages.length > 1) {
    uni.navigateBack()
    return
  }
  uni.switchTab({
    url: '/pages/index/index',
    fail: () => uni.reLaunch({ url: '/pages/index/index' }),
  })
}

function openCreate() { runtimeStore.openCreate(); initializeForm() }
function openDetail(row) { runtimeStore.openDetail(row); loadDetail(currentId.value).catch(handleError) }
function openEdit() { if (canEdit.value) runtimeStore.openEdit() }
function goList() { runtimeStore.goList(); loadList().catch(handleError) }
function changePage(delta) { runtimeStore.changePage(delta); loadList().catch(handleError) }
function toggleSearch() { runtimeStore.toggleSearch() }

async function save() {
  await persistRecord()
}
function runDocumentFlowAction(button) { return documentFlow.run(button) }

async function persistRecord({ validate = true, navigate = true, notify = true, requireRecordId = false } = {}) {
  if (!canSave.value)
    return null
  if (validate && !validateForms())
    return null
  saving.value = true
  try {
    const childrenPayload = runtimeStore.buildChildrenPayload()
    // DynamicCrud accepts the nested main/children envelope for master-detail
    // objects, while a plain object expects writable fields at the top level.
    // Sending `{ main: ... }` for the latter makes the server see no writable
    // fields at all.
    const payload = Object.keys(childrenPayload).length
      ? { main: { ...mainData }, children: childrenPayload }
      : { ...mainData }
    const response = mode.value === 'create'
      ? await api.createLowcodeRecord(configKey.value, payload)
      : await api.updateLowcodeRecord(configKey.value, payload)
    const savedMain = response?.data?.main || response?.data || null
    if (savedMain && typeof savedMain === 'object')
      Object.assign(mainData, savedMain)
    const recordId = mainData.id || mainData[config.value.rowKey || 'id']
    if (requireRecordId && !recordId)
      throw new Error('新建记录未返回主键，无法继续执行业务动作')
    if (recordId) {
      currentId.value = String(recordId)
      mode.value = 'edit'
    }
    if (notify)
      toast('保存成功', { type: 'success' })
    if (navigate)
      goList()
    return savedMain || mainData
  }
  catch (error) {
    handleError(error)
    return null
  }
  finally { saving.value = false }
}

async function handleMainFieldEvent(payload = {}) {
  await dispatchFieldEvent({ trigger: payload.trigger, field: payload.field || payload.action || payload.node || {}, data: payload.data, fields: mainFields.value, rules: formDesignerSchema.value?.settings?.governance?.fieldEvents, scan: payload.scan })
}
async function handleRuntimeZoneFieldEvent(zone, payload = {}) {
  const schema = runtimeZoneFormSchema(zone)
  await dispatchFieldEvent({ trigger: payload.trigger, field: payload.field || payload.action || payload.node || {}, data: payload.data, fields: runtimeZoneMainFields(zone), rules: schema?.settings?.governance?.fieldEvents, scan: payload.scan })
}
async function handleChildFieldEvent(child, row, { trigger, field, data, scan }) { await dispatchFieldEvent({ trigger, field, data, fields: child.fields, rules: child.fieldEvents, scan, child }) }

async function dispatchFormLoad(data, fields) {
  const rules = formDesignerSchema.value?.settings?.governance?.fieldEvents || []
  await dispatchFieldEvent({ trigger: 'FORM_LOAD', field: { field: '' }, data, fields, rules })
}

async function runAction(action, row, child, { confirmed = false } = {}) {
  const resolved = resolveActionDefinition(config.value, action)
  if (!actionVisible(resolved, row)) return
  if (!hasActionPermission(resolved, authStore.permissions)) {
    toast('当前账号无权执行此操作', { type: 'warning' })
    return
  }
  if (!confirmed && !await confirmAction(resolved)) return
  const inputs = actionInputSchema(resolved)
  const formData = {}
  for (const input of inputs) {
    const value = await promptActionInput(input)
    if (value === null) return
    formData[input.name] = input.type === 'INTEGER' || input.type === 'NUMBER' ? Number(value) : value
  }
  try {
    const objectCode = resolveActionObjectCode(child)
    const parentId = child ? (mainData.id || mainData[config.value.rowKey || 'id']) : undefined
    const response = await api.executeBusinessAction(buildActionPayload({
      action: resolved,
      config: config.value,
      objectCode,
      recordId: row?.id || row?.[config.value.rowKey || 'id'] || mainData.id,
      parentRecordId: parentId,
      childRecordId: child ? (row?.id || '') : undefined,
      relationKey: child?.relationKey,
      formData,
      routeQuery,
    }))
    const result = response?.data || {}
    if (String(result.executeStatus || '').toUpperCase() === 'FAILED') throw new Error(result.message || resolved.failureMessage || '动作执行失败')
    toast(resolved.successMessage || result.message || '操作成功', { type: 'success' })
    if (child && parentId) await loadDetail(parentId)
    else if (mode.value === 'list') await loadList()
    else if (mainData.id) await loadDetail(mainData.id)
  }
  catch (error) { handleError(error) }
}

async function handleBottomAction(action) {
  if (bottomActionLoading.value)
    return
  if (!hasActionPermission(action, authStore.permissions)) {
    toast('当前账号无权执行此操作', { type: 'warning' })
    return
  }
  bottomActionLoading.value = bottomActionKey(action)
  try {
    switch (String(action.type || '').toLowerCase()) {
      case 'save':
        await persistRecord()
        break
      case 'reset':
        initializeForm()
        toast('已清空', { type: 'info' })
        break
      case 'action':
        await runBottomBusinessAction(action)
        break
      case 'flow_action':
        await runFlowAction(action)
        break
      case 'cancel':
        goList()
        break
    }
  }
  finally {
    bottomActionLoading.value = ''
  }
}

async function runBottomBusinessAction(action) {
  const resolved = resolveActionDefinition(config.value, action)
  if (!actionVisible(resolved, mainData))
    return
  if (mode.value !== 'create') {
    await runAction(resolved, mainData)
    return
  }
  if (!validateForms())
    return
  if (!await confirmAction(resolved))
    return
  const saved = await persistRecord({ validate: false, navigate: false, notify: false, requireRecordId: true })
  if (saved)
    await runAction(resolved, mainData, null, { confirmed: true })
}

async function handleToolbarAction(action, child) {
  const resolved = resolveActionDefinition(config.value, action)
  if (!hasActionPermission(resolved, authStore.permissions)) {
    toast('当前账号无权执行此操作', { type: 'warning' })
    return
  }
  const actionRelationKey = resolved?.relationKey || child?.relationKey
  const targetChild = allChildren.value.find(c =>
    c.relationKey === actionRelationKey || c.key === actionRelationKey) || child
  if (!targetChild) {
    toast('未找到操作目标子表配置', { type: 'warning' })
    return
  }
  const items = childRows(targetChild).filter(row => row?.id)
  if (!items.length) {
    toast('请先添加并保存子表数据', { type: 'warning' })
    return
  }
  if (items.length === 1) {
    await runAction(resolved, items[0], targetChild)
    return
  }
  const actions = items.map((item, index) => {
    const titleField = targetChild?.titleField
    const labelVal = titleField && item[titleField]
      ? item[titleField]
      : item.name || item.productName || item[config.value.rowKey || 'id'] || '记录'
    return { name: String(labelVal), value: index }
  })
  const tapIndex = await showActionSheetDialog({ title: '选择操作记录', actions })
  if (tapIndex < 0 || tapIndex >= items.length)
    return
  await runAction(resolved, items[tapIndex], targetChild)
}
function resolveActionObjectCode(child) {
  return child?.businessObjectCode
    || config.value?.objectCode
    || child?.objectCode
    || child?.targetObjectCode
}
function handleError(error) { toast(error?.message || '操作失败，请稍后重试', { type: 'error' }) }
function confirmAction(action) {
  return showConfirmDialog({
    title: action.label || action.actionName || '确认操作',
    description: action.confirmText || `确认执行“${action.label || action.actionName || '操作'}”吗？`,
  })
}
function promptActionInput(input) {
  return showPromptDialog({
    title: input.label || input.name,
    placeholder: input.placeholder || `请输入${input.label || input.name}`,
  })
}
function bottomActionKey(action) { return `${action.type}:${action.actionCode || action.label || ''}` }
</script>

<style lang="scss" scoped src="./styles/lowcode-runtime.scss"></style>
