<template>
  <div class="dict-data-page">
    <header class="dict-data-header">
      <button
        v-if="showBack"
        type="button"
        class="dict-data-back"
        aria-label="返回字典类型"
        @click="handleBack"
      >
        <i class="i-lucide:arrow-left" aria-hidden="true" />
        <span>返回</span>
      </button>

      <div class="dict-data-identity">
        <div class="dict-data-identity__icon" aria-hidden="true">
          <i class="i-lucide:book-type" />
        </div>
        <div class="dict-data-identity__body">
          <div class="dict-data-identity__title-row">
            <h1 class="dict-data-identity__title">
              字典数据管理
            </h1>
            <span v-if="dictTypeName" class="dict-data-identity__name">{{ dictTypeName }}</span>
          </div>
          <div v-if="currentDictType" class="dict-data-identity__meta">
            <span class="dict-data-identity__meta-label">类型编码</span>
            <code class="dict-data-identity__code">{{ currentDictType }}</code>
            <button
              type="button"
              class="dict-data-identity__copy"
              title="复制类型编码"
              aria-label="复制类型编码"
              @click="copyDictType"
            >
              <i class="i-lucide:copy" aria-hidden="true" />
              复制
            </button>
          </div>
          <p v-else class="dict-data-identity__empty">
            未指定字典类型，请从字典类型页进入
          </p>
        </div>
      </div>
    </header>

    <AiCrudPage
      ref="crudRef"
      api="/system/dict/data"
      :api-config="apiConfig"
      :load-detail-on-edit="true"
      :search-schema="searchSchema"
      :columns="tableColumns"
      :edit-schema="editSchema"
      :public-params="publicParams"
      :before-load-list="handleBeforeLoadList"
      :before-render-list="handleBeforeRenderList"
      row-key="dictCode"
      add-button-text="新增字典数据"
      :before-submit="handleBeforeSubmit"
      :before-delete="handleBeforeDelete"
      :before-render-form="handleBeforeRenderForm"
      :before-render-detail="handleBeforeRenderDetail"
      :edit-grid-cols="24"
      edit-label-placement="top"
      edit-label-align="left"
      :edit-x-gap="16"
      :edit-y-gap="8"
      edit-form-class="system-edit-form"
      edit-size="small"
      modal-width="960px"
      :show-pagination="!isTreeMode"
      :table-props="tableProps"
      :lazy="true"
      @add="handleToolbarAdd"
      @submit-success="handleSubmitSuccess"
    >
      <template #toolbar-end>
        <n-button v-if="isTreeMode" size="small" @click="toggleExpandAll">
          {{ expandAll ? '折叠全部' : '展开全部' }}
        </n-button>
      </template>

      <template #toolbar-right-start>
        <n-radio-group :value="viewMode" size="small" @update:value="handleViewModeChange">
          <n-radio-button v-for="item in viewModeOptions" :key="item.value" :value="item.value">
            {{ item.label }}
          </n-radio-button>
        </n-radio-group>
      </template>
    </AiCrudPage>
  </div>
</template>

<script setup>
import { NTag } from 'naive-ui'
import { computed, h, nextTick, onMounted, ref, watch } from 'vue'
import { AiCrudPage } from '@/components/ai-form'
import SystemTableCell from '@/components/common/SystemTableCell.vue'
import { clearDictCache, getDictData } from '@/composables/useDict'
import { DICT_TAG_TYPE_OPTIONS } from '@/constants/dict-options'
import { request } from '@/utils'
import { buildSystemEditCards } from '../schemas/systemEditLayout'

defineOptions({ name: 'DictDataPanel' })

const props = defineProps({
  dictType: { type: String, default: '' },
  dictName: { type: String, default: '' },
  /** 独立路由页显示返回；抽屉内由抽屉关闭，隐藏返回 */
  showBack: { type: Boolean, default: true },
})

const emit = defineEmits(['close'])

const ROOT_PARENT_CODE = 0

const crudRef = ref(null)

// 进页即带上 dictType，避免先空后赋值触发 AiCrudPage publicParams watch 叠加载
const currentDictType = ref(props.dictType ? String(props.dictType) : '')
const dictTypeName = ref(props.dictName ? String(props.dictName) : '')
const parentDictOptions = ref([createRootOption()])
const allDictData = ref([])
const pendingParentDictCode = ref(ROOT_PARENT_CODE)
const editingDictCode = ref(null)
const latestListParams = ref({})
const viewMode = ref('list')
const expandAll = ref(true)
const expandedKeys = ref([])

const viewModeOptions = [
  { label: '平铺列表', value: 'list' },
  { label: '树形结构', value: 'tree' },
]

// 字典状态选项
const statusOptions = [
  { label: '正常', value: 1 },
  { label: '禁用', value: 0 },
]

// 是否默认选项
const isDefaultOptions = [
  { label: '是', value: 'Y' },
  { label: '否', value: 'N' },
]

const isTreeMode = computed(() => viewMode.value === 'tree')

const apiConfig = computed(() => ({
  list: isTreeMode.value ? 'get@/system/dict/data/list' : 'get@/system/dict/data/page',
  detail: 'post@/system/dict/data/getById',
  add: 'post@/system/dict/data/add',
  update: 'post@/system/dict/data/edit',
  delete: 'post@/system/dict/data/removeBatch',
}))

// 公共查询参数
const publicParams = computed(() => {
  return currentDictType.value ? { dictType: currentDictType.value } : {}
})

const dictLabelMap = computed(() => {
  const map = new Map()
  allDictData.value.forEach((item) => {
    map.set(item.dictCode, item.dictLabel)
  })
  return map
})

const tableProps = computed(() => {
  if (!isTreeMode.value) {
    return {}
  }

  return {
    indent: 24,
    expandOnClick: true,
    expandedRowKeys: expandedKeys.value,
    onUpdateExpandedRowKeys: handleExpandedKeysUpdate,
  }
})

// 搜索表单配置
const searchSchema = [
  {
    field: 'dictLabel',
    label: '字典标签',
    type: 'input',
    props: {
      placeholder: '请输入字典标签',
    },
  },
  {
    field: 'dictValue',
    label: '字典键值',
    type: 'input',
    props: {
      placeholder: '请输入字典键值',
    },
  },
  {
    field: 'dictStatus',
    label: '状态',
    type: 'select',
    props: {
      placeholder: '请选择状态',
      options: statusOptions,
    },
  },
]

// 表格列配置
const tableColumns = computed(() => [
  {
    prop: 'dictLabel',
    label: '字典项',
    minWidth: 190,
    render: row => h(SystemTableCell, {
      title: row.dictLabel,
      subtitle: row.dictValue,
      interactive: true,
      tooltip: `查看字典项：${row.dictLabel || row.dictValue || '-'}`,
      onActivate: () => crudRef.value?.showDetail(row),
    }),
  },
  {
    prop: 'parentDictCode',
    label: '上级节点',
    width: 160,
    render: row => getParentDictLabel(row.parentDictCode),
  },
  {
    prop: 'dictSort',
    label: '排序',
    width: 100,
  },
  {
    prop: 'dictStatus',
    label: '状态',
    width: 100,
    render: (row) => {
      return h(NTag, { type: row.dictStatus === 1 ? 'success' : 'error', size: 'small' }, { default: () => row.dictStatus === 1 ? '正常' : '禁用' },
      )
    },
  },
  {
    prop: 'isDefault',
    label: '是否默认',
    width: 100,
    render: (row) => {
      return h(NTag, { type: row.isDefault === 'Y' ? 'success' : 'default', size: 'small' }, { default: () => row.isDefault === 'Y' ? '是' : '否' },
      )
    },
  },
  {
    prop: 'listClass',
    label: '标签类型',
    width: 120,
    render: (row) => {
      if (!row.listClass)
        return '-'
      const typeMap = {
        default: { text: '默认', type: 'default' },
        success: { text: '成功', type: 'success' },
        info: { text: '信息', type: 'info' },
        warning: { text: '警告', type: 'warning' },
        error: { text: '错误', type: 'error' },
        // 兼容旧的命名
        primary: { text: '信息', type: 'info' },
        danger: { text: '错误', type: 'error' },
      }
      const config = typeMap[row.listClass] || { text: row.listClass, type: 'default' }

      // 如果是 default 类型，显示普通文字
      if (config.type === 'default') {
        return h('span', config.text)
      }

      // 其他类型显示标签
      return h(NTag, { type: config.type, size: 'small' }, { default: () => config.text })
    },
  },
  {
    prop: 'cssClass',
    label: '样式属性',
    width: 120,
  },
  {
    prop: 'remark',
    label: '备注',
    minWidth: 180,
  },
  {
    prop: 'createTime',
    label: '创建时间',
    width: 172,
  },
  {
    prop: 'action',
    label: '操作',
    width: 160,
    fixed: 'right',
    actions: [
      { label: '新增下级', key: 'addChild', type: 'primary', onClick: handleAddChild },
      { label: '编辑', key: 'edit', type: 'primary', onClick: handleEdit },
      { label: '删除', key: 'delete', type: 'error', onClick: handleDelete },
    ],
  },
])

// 编辑表单配置（与用户管理同款布局）
const editSchema = computed(() => buildSystemEditCards([
  {
    label: '基础信息',
    icon: 'forge:module',
    fields: [
      {
        field: 'parentDictCode',
        label: '上级节点',
        type: 'treeSelect',
        defaultValue: ROOT_PARENT_CODE,
        props: {
          placeholder: '请选择上级节点',
          clearable: true,
          filterable: true,
          defaultExpandAll: true,
        },
        options: () => parentDictOptions.value,
      },
      {
        field: 'dictType',
        label: '字典类型',
        type: 'input',
        rules: [{ required: true, message: '字典类型不能为空', trigger: 'blur' }],
        defaultValue: currentDictType.value,
        props: {
          placeholder: '字典类型',
          disabled: true,
          readonly: true,
        },
      },
      {
        field: 'dictLabel',
        label: '字典标签',
        type: 'input',
        rules: [{ required: true, message: '请输入字典标签', trigger: 'blur' }],
        props: { placeholder: '请输入字典标签' },
      },
      {
        field: 'dictValue',
        label: '字典键值',
        type: 'input',
        rules: [{ required: true, message: '请输入字典键值', trigger: 'blur' }],
        props: { placeholder: '请输入字典键值' },
      },
      {
        field: 'dictSort',
        label: '排序',
        type: 'number',
        defaultValue: 0,
        props: { placeholder: '排序值', min: 0 },
      },
      {
        field: 'dictStatus',
        label: '状态',
        type: 'radio',
        defaultValue: 1,
        rules: [{ required: true, type: 'number', message: '请选择状态', trigger: 'change' }],
        props: { options: statusOptions },
      },
      {
        field: 'isDefault',
        label: '是否默认',
        type: 'radio',
        defaultValue: 'N',
        props: { options: isDefaultOptions },
      },
    ],
  },
  {
    label: '扩展信息',
    icon: 'forge:actions',
    fields: [
      {
        field: 'listClass',
        label: '标签类型',
        type: 'select',
        defaultValue: 'default',
        props: {
          placeholder: '请选择标签类型',
          options: DICT_TAG_TYPE_OPTIONS,
        },
      },
      {
        field: 'cssClass',
        label: '样式属性',
        type: 'input',
        props: { placeholder: '请输入样式属性（可选）' },
      },
      {
        field: 'remark',
        label: '备注',
        type: 'textarea',
        props: { placeholder: '请输入备注', rows: 3 },
      },
    ],
  },
]))

async function loadParentDictOptions(currentDictCode = null) {
  if (!currentDictType.value) {
    parentDictOptions.value = [createRootOption()]
    allDictData.value = []
    return
  }

  try {
    const res = await request.get('/system/dict/data/list', {
      params: {
        dictType: currentDictType.value,
      },
    })

    if (res.code === 200) {
      allDictData.value = Array.isArray(res.data) ? res.data : []

      const excludedDictCodes = collectExcludedDictCodes(allDictData.value, currentDictCode)
      const availableDictData = allDictData.value.filter(item => !excludedDictCodes.has(item.dictCode))
      const treeData = buildDictTree(availableDictData)

      parentDictOptions.value = [
        createRootOption(),
        ...convertToTreeSelectOptions(treeData),
      ]
    }
  }
  catch (error) {
    console.error('加载上级字典选项失败:', error)
    parentDictOptions.value = [createRootOption()]
  }
}

function createRootOption() {
  return {
    label: '顶级节点',
    value: ROOT_PARENT_CODE,
    key: ROOT_PARENT_CODE,
  }
}

function isRootParentCode(parentDictCode) {
  return parentDictCode === null
    || parentDictCode === undefined
    || parentDictCode === ''
    || Number(parentDictCode) === ROOT_PARENT_CODE
}

function normalizeParentDictCode(parentDictCode) {
  return isRootParentCode(parentDictCode) ? ROOT_PARENT_CODE : parentDictCode
}

function buildDictTree(list) {
  const nodeMap = new Map()
  const tree = []

  list.forEach((item) => {
    nodeMap.set(item.dictCode, {
      ...item,
      children: [],
    })
  })

  nodeMap.forEach((node) => {
    const parentDictCode = normalizeParentDictCode(node.parentDictCode)

    if (!isRootParentCode(parentDictCode) && nodeMap.has(parentDictCode) && parentDictCode !== node.dictCode) {
      nodeMap.get(parentDictCode).children.push(node)
    }
    else {
      tree.push(node)
    }
  })

  sortDictTree(tree)
  return tree
}

function sortDictTree(list) {
  list.sort((left, right) => {
    const leftSort = Number(left.dictSort ?? 0)
    const rightSort = Number(right.dictSort ?? 0)

    if (leftSort !== rightSort) {
      return leftSort - rightSort
    }

    return Number(left.dictCode ?? 0) - Number(right.dictCode ?? 0)
  })

  list.forEach((item) => {
    if (item.children && item.children.length > 0) {
      sortDictTree(item.children)
    }
    else {
      delete item.children
    }
  })
}

function convertToTreeSelectOptions(list) {
  return list.map(item => ({
    label: item.dictLabel,
    value: item.dictCode,
    key: item.dictCode,
    children: item.children && item.children.length > 0
      ? convertToTreeSelectOptions(item.children)
      : undefined,
  }))
}

function collectExcludedDictCodes(list, currentDictCode) {
  if (!currentDictCode) {
    return new Set()
  }

  const childrenMap = new Map()
  list.forEach((item) => {
    const parentDictCode = normalizeParentDictCode(item.parentDictCode)
    if (!isRootParentCode(parentDictCode)) {
      const children = childrenMap.get(parentDictCode) || []
      children.push(item.dictCode)
      childrenMap.set(parentDictCode, children)
    }
  })

  const excluded = new Set([currentDictCode])
  const queue = [currentDictCode]

  while (queue.length > 0) {
    const parentDictCode = queue.shift()
    const children = childrenMap.get(parentDictCode) || []

    children.forEach((dictCode) => {
      if (!excluded.has(dictCode)) {
        excluded.add(dictCode)
        queue.push(dictCode)
      }
    })
  }

  return excluded
}

function filterTreeModeList(list) {
  if (!isTreeMode.value) {
    return list
  }

  const { dictLabel, dictValue, dictStatus } = latestListParams.value

  return list.filter((item) => {
    const labelMatched = !dictLabel || String(item.dictLabel || '').includes(dictLabel)
    const valueMatched = !dictValue || String(item.dictValue || '').includes(dictValue)
    const statusMatched = dictStatus === null
      || dictStatus === undefined
      || dictStatus === ''
      || Number(item.dictStatus) === Number(dictStatus)

    return labelMatched && valueMatched && statusMatched
  })
}

function getAllKeys(list, keys = []) {
  list.forEach((item) => {
    keys.push(item.dictCode)
    if (item.children && item.children.length > 0) {
      getAllKeys(item.children, keys)
    }
  })
  return keys
}

function getParentDictLabel(parentDictCode) {
  if (isRootParentCode(parentDictCode)) {
    return '顶级节点'
  }

  return dictLabelMap.value.get(parentDictCode)
    || dictLabelMap.value.get(Number(parentDictCode))
    || parentDictCode
}

function handleBeforeLoadList(params) {
  latestListParams.value = { ...params }
  return params
}

function handleBeforeRenderList(list) {
  if (!isTreeMode.value) {
    expandedKeys.value = []
    return list
  }

  const treeList = buildDictTree(filterTreeModeList(list))
  expandedKeys.value = expandAll.value ? getAllKeys(treeList) : []
  return treeList
}

// 表单渲染前处理（新增时设置默认值）
function handleBeforeRenderForm(data) {
  if (!data) {
    return {
      dictType: currentDictType.value,
      parentDictCode: pendingParentDictCode.value,
    }
  }

  editingDictCode.value = data.dictCode || null
  return data
}

function handleBeforeRenderDetail(data) {
  return {
    ...data,
    parentDictCode: normalizeParentDictCode(data?.parentDictCode),
  }
}

// 提交前处理
function handleBeforeSubmit(formData) {
  if (formData.dictCode && Number(formData.dictCode) === Number(formData.parentDictCode)) {
    window.$message.warning('上级节点不能选择自己')
    return false
  }

  if (currentDictType.value) {
    formData.dictType = currentDictType.value
  }

  formData.parentDictCode = isRootParentCode(formData.parentDictCode) ? null : formData.parentDictCode
  return formData
}

function handleBack() {
  emit('close')
}

async function copyDictType() {
  const value = String(currentDictType.value || '').trim()
  if (!value)
    return
  try {
    if (navigator.clipboard?.writeText)
      await navigator.clipboard.writeText(value)
    else {
      const input = document.createElement('textarea')
      input.value = value
      input.setAttribute('readonly', 'readonly')
      input.style.position = 'fixed'
      input.style.left = '-9999px'
      document.body.appendChild(input)
      input.select()
      document.execCommand('copy')
      document.body.removeChild(input)
    }
    window.$message?.success('类型编码已复制')
  }
  catch {
    window.$message?.error('复制失败')
  }
}

function handleExpandedKeysUpdate(keys) {
  expandedKeys.value = keys

  if (!isTreeMode.value) {
    return
  }

  const tableData = crudRef.value?.getTableData() || []
  const allKeys = getAllKeys(tableData)
  expandAll.value = allKeys.length > 0 && keys.length === allKeys.length
}

function toggleExpandAll() {
  expandAll.value = !expandAll.value

  if (expandAll.value) {
    const tableData = crudRef.value?.getTableData() || []
    expandedKeys.value = getAllKeys(tableData)
  }
  else {
    expandedKeys.value = []
  }
}

function handleViewModeChange(value) {
  if (viewMode.value === value) {
    return
  }

  viewMode.value = value

  if (!isTreeMode.value) {
    expandedKeys.value = []
  }

  nextTick(() => {
    crudRef.value?.loadList()
  })
}

async function handleBeforeDelete(rows = []) {
  const dictCodes = rows
    .map(row => row?.dictCode)
    .filter(dictCode => dictCode !== null && dictCode !== undefined && dictCode !== '')

  if (dictCodes.length === 0) {
    window.$message.warning('请选择要删除的字典数据')
    return false
  }

  window.$dialog.warning({
    title: '确认删除',
    content: `确定要删除选中的 ${dictCodes.length} 条字典数据吗？删除后将无法恢复！`,
    positiveText: '删除',
    negativeText: '取消',
    onPositiveClick: async () => {
      try {
        const res = await request.post('/system/dict/data/removeBatch', dictCodes)
        if (res.code === 200) {
          window.$message.success('删除成功')
          await invalidateRuntimeDictCache()
          crudRef.value?.clearSelection()
          await loadParentDictOptions()
          crudRef.value?.refresh()
        }
      }
      catch {
        window.$message.error('删除失败')
      }
    },
  })

  return false
}

async function handleToolbarAdd() {
  pendingParentDictCode.value = ROOT_PARENT_CODE
  editingDictCode.value = null
  await loadParentDictOptions()
}

async function handleAddChild(row) {
  pendingParentDictCode.value = row.dictCode
  editingDictCode.value = null
  await loadParentDictOptions()
  crudRef.value?.showAdd()
  await nextTick()
  pendingParentDictCode.value = ROOT_PARENT_CODE
}

// 编辑
async function handleEdit(row) {
  editingDictCode.value = row.dictCode || null
  await loadParentDictOptions(editingDictCode.value)
  crudRef.value?.showEdit(row)
}

// 删除
function handleDelete(row) {
  window.$dialog.warning({
    title: '确认删除',
    content: '确定要删除该字典数据吗？删除后将无法恢复！',
    positiveText: '确定',
    negativeText: '取消',
    onPositiveClick: async () => {
      try {
        const res = await request.post('/system/dict/data/remove', null, {
          params: { dictCode: row.dictCode },
        })
        if (res.code === 200) {
          window.$message.success('删除成功')
          await invalidateRuntimeDictCache()
          await loadParentDictOptions()
          crudRef.value?.refresh()
        }
      }
      catch {
        window.$message.error('删除失败')
      }
    },
  })
}

async function invalidateRuntimeDictCache() {
  const dictType = currentDictType.value
  if (!dictType)
    return
  // 先清前端缓存再强制回填，组织管理等已打开页的 useDict 才能收到新选项
  clearDictCache(dictType)
  await getDictData(dictType, true)
}

async function handleSubmitSuccess() {
  pendingParentDictCode.value = ROOT_PARENT_CODE
  editingDictCode.value = null
  await invalidateRuntimeDictCache()
  await loadParentDictOptions()
}

function syncDictTypeFromProps() {
  const nextType = props.dictType ? String(props.dictType) : ''
  const nextName = props.dictName ? String(props.dictName) : ''
  const typeChanged = nextType !== currentDictType.value
  currentDictType.value = nextType
  dictTypeName.value = nextName
  return typeChanged
}

// 初始化：setup 已带好 dictType；仅在类型未再变化时手动拉一次，避免与 publicParams watch 叠请求被 abort
onMounted(async () => {
  const typeChanged = syncDictTypeFromProps()
  await loadParentDictOptions()
  await nextTick()
  if (!typeChanged)
    crudRef.value?.loadList()
})

watch(
  () => [props.dictType, props.dictName],
  async () => {
    const typeChanged = syncDictTypeFromProps()
    if (!typeChanged)
      return
    await loadParentDictOptions()
    // dictType 变化由 AiCrudPage 的 publicParams watch 负责 loadList，此处不再手动 refresh
  },
)
</script>

<style scoped>
.dict-data-page {
  height: 100%;
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-height: 0;
}

.dict-data-header {
  flex-shrink: 0;
  display: flex;
  align-items: stretch;
  gap: 12px;
  margin-bottom: 4px;
  padding: 12px 14px;
  background: var(--bg-primary, #fff);
  border: 1px solid var(--border-light, #e5e7eb);
  border-radius: 0;
}

.dict-data-back {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  align-self: center;
  height: 32px;
  padding: 0 10px;
  border: 1px solid var(--border-light, #e5e7eb);
  border-radius: 0;
  background: var(--bg-primary, #fff);
  color: var(--text-secondary, #64748b);
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition:
    color 0.15s ease,
    border-color 0.15s ease,
    background-color 0.15s ease;
}

.dict-data-back i {
  width: 16px;
  height: 16px;
  font-size: 16px;
}

.dict-data-back:hover {
  color: var(--text-primary, #0f172a);
  border-color: color-mix(in srgb, var(--primary-color, #356de0) 35%, var(--border-light, #e5e7eb));
  background: color-mix(in srgb, var(--primary-color, #356de0) 6%, #fff);
}

.dict-data-identity {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  min-width: 0;
  flex: 1;
}

.dict-data-identity__icon {
  width: 32px;
  height: 32px;
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 0;
  background: color-mix(in srgb, var(--primary-color, #356de0) 10%, #fff);
  color: var(--primary-color, #356de0);
}

.dict-data-identity__icon i {
  width: 18px;
  height: 18px;
  font-size: 18px;
}

.dict-data-identity__body {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.dict-data-identity__title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex-wrap: wrap;
}

.dict-data-identity__title {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  line-height: 1.3;
  color: var(--text-primary, #0f172a);
}

.dict-data-identity__name {
  display: inline-flex;
  align-items: center;
  max-width: 100%;
  height: 22px;
  padding: 0 8px;
  border: 1px solid color-mix(in srgb, var(--primary-color, #356de0) 22%, transparent);
  border-radius: 0;
  background: color-mix(in srgb, var(--primary-color, #356de0) 8%, #fff);
  color: color-mix(in srgb, var(--primary-color, #356de0) 82%, #0f172a);
  font-size: 12px;
  font-weight: 500;
  line-height: 1;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.dict-data-identity__meta {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex-wrap: wrap;
}

.dict-data-identity__meta-label {
  flex-shrink: 0;
  color: var(--text-tertiary, #94a3b8);
  font-size: 12px;
}

.dict-data-identity__code {
  min-width: 0;
  max-width: 100%;
  padding: 2px 6px;
  border-radius: 0;
  background: var(--bg-secondary, #f6f8fb);
  border: 1px solid var(--border-light, #e5e7eb);
  color: var(--text-secondary, #475569);
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12px;
  line-height: 1.4;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dict-data-identity__copy {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 24px;
  padding: 0 8px;
  border: 0;
  border-radius: 0;
  background: transparent;
  color: var(--primary-color, #356de0);
  font-size: 12px;
  font-weight: 500;
  cursor: pointer;
}

.dict-data-identity__copy i {
  width: 13px;
  height: 13px;
  font-size: 13px;
}

.dict-data-identity__copy:hover {
  background: color-mix(in srgb, var(--primary-color, #356de0) 8%, transparent);
}

.dict-data-identity__empty {
  margin: 0;
  color: var(--text-tertiary, #94a3b8);
  font-size: 12px;
}

.dict-data-page :deep(.ai-crud-page) {
  flex: 1;
  min-height: 0;
}

@media (max-width: 720px) {
  .dict-data-header {
    flex-direction: column;
    align-items: stretch;
    gap: 10px;
  }

  .dict-data-back {
    align-self: flex-start;
  }
}
</style>
