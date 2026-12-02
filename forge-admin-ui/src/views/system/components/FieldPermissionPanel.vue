<script setup>
import { computed, h, onMounted, ref, watch } from 'vue'
import {
  NAlert,
  NButton,
  NDataTable,
  NEmpty,
  NInput,
  NPagination,
  NRadioButton,
  NRadioGroup,
  NSelect,
  NSpace,
  NTag,
  NTooltip,
  NTreeSelect,
  useMessage,
} from 'naive-ui'
import { AiSearch, AiToolbarAction } from '@/components/ai-form'
import SystemTableCell from '@/components/common/SystemTableCell.vue'
import { crudConfigPage, crudConfigRender } from '@/api/ai/lowcode'
import {
  deleteFieldPermission,
  getFieldPermissionDetail,
  listFieldPermissionSummaries,
  refreshFieldPermissionCache,
  saveFieldPermission,
} from '@/api/system/fieldPermission'
import { request } from '@/utils/request'

defineOptions({ name: 'FieldPermissionPanel' })

const message = useMessage()

/** list | edit */
const viewMode = ref('list')
const summaryLoading = ref(false)
const summaries = ref([])
const listPage = ref(1)
const listPageSize = ref(10)
const searchParams = ref({ keyword: '' })

const loading = ref(false)
const saving = ref(false)
const refreshing = ref(false)
const menuLoading = ref(false)
const lowcodeLoading = ref(false)
const loaded = ref(false)

/** menu | lowcode */
const sourceType = ref('menu')
const menuTreeValue = ref(null)
const lowcodeValue = ref(null)
const objectCode = ref(null)
const objectLabel = ref('')

const menuTreeOptions = ref([])
const menuKeyToCode = ref(new Map())
const menuCodeToLabel = ref(new Map())
const lowcodeOptions = ref([])
const lowcodeLoaded = ref(false)
const roleOptions = ref([])
const fieldOptions = ref([])
const rows = ref([])

const modeOptions = [
  { label: '开放（全员可见可写）', value: 'OPEN' },
  { label: '受限（按角色授权）', value: 'RESTRICTED' },
]
const actionOptions = [
  { label: '隐藏', value: 'HIDE' },
  { label: '打码', value: 'MASK' },
]
const maskRuleOptions = [
  { label: '整段 ****', value: 'ALL_STAR' },
  { label: '手机号', value: 'PHONE' },
  { label: '身份证', value: 'ID_CARD' },
  { label: '邮箱', value: 'EMAIL' },
  { label: '姓名', value: 'NAME' },
  { label: '银行卡', value: 'BANK_CARD' },
  { label: '自定义', value: 'CUSTOM' },
]

const searchSchema = [
  {
    field: 'keyword',
    label: '业务对象',
    type: 'input',
    props: { placeholder: '搜索页面名称或 objectCode' },
  },
]

const searchPanelVisible = ref(true)
const refreshHint = ref('保存后自动更新权限')

const fieldAclHelp = '列表里的 objectCode 必须与后端 @FieldAcl(objectCode="xxx") 完全一致才会生效。手写页一般用菜单 featureCode 或路径末段；低代码只用 configKey，不要带 lowcode-runtime? 前缀。'

function emptyRow() {
  return {
    fieldCode: '',
    fieldLabel: '',
    mode: 'RESTRICTED',
    unauthorizedAction: 'HIDE',
    maskRule: 'ALL_STAR',
    maskPattern: '',
    viewRoleIds: [],
    editRoleIds: [],
  }
}

/** 历史脏数据：lowcode-runtime?configKey=xxx&appId=yyy → xxx */
function normalizeObjectCode(raw) {
  const s = String(raw || '').trim()
  if (!s)
    return ''
  if (s.includes('configKey=')) {
    try {
      const query = s.includes('?') ? s.slice(s.indexOf('?') + 1) : s
      const key = new URLSearchParams(query).get('configKey')
      if (key?.trim())
        return key.trim()
    }
    catch {
      // ignore
    }
  }
  return s
}

function resolveObjectCode(node) {
  const feature = String(node.featureCode || '').trim()
  if (feature)
    return normalizeObjectCode(feature)

  const raw = String(node.path || '').trim()
  if (!raw || raw.startsWith('http'))
    return ''

  const [pathname, query = ''] = raw.split('?')
  const params = new URLSearchParams(query)
  const configKey = String(params.get('configKey') || '').trim()
  if (configKey)
    return configKey

  const parts = pathname.replace(/\/+$/, '').split('/').filter(Boolean)
  let last = parts.length ? parts[parts.length - 1] : ''
  last = last.split('?')[0]
  if (!last || last === 'lowcode-runtime' || last === 'app-entry')
    return ''
  return last
}

function buildMenuTree(nodes, keyMap = new Map(), labelMap = new Map()) {
  const result = []
  const seenCodes = new Set()
  for (const node of nodes || []) {
    const type = Number(node.resourceType ?? node.type)
    const name = node.resourceName || node.name || node.meta?.title || ''
    const children = buildMenuTree(node.children || [], keyMap, labelMap)
    const code = resolveObjectCode(node)
    const isPage = type === 2 && Boolean(code)

    if (!isPage && !children.length)
      continue

    if (isPage) {
      if (seenCodes.has(code)) {
        if (children.length) {
          result.push({
            key: `d-${node.id || name}`,
            label: name,
            disabled: true,
            children,
          })
        }
        continue
      }
      seenCodes.add(code)
      const key = `m-${node.id || code}`
      keyMap.set(key, code)
      if (!labelMap.has(code))
        labelMap.set(code, name)
      result.push({
        key,
        label: name,
        objectCode: code,
        children: children.length ? children : undefined,
      })
    }
    else {
      result.push({
        key: `d-${node.id || name}`,
        label: name,
        disabled: true,
        children,
      })
    }
  }
  return result
}

function extractFieldOptions(cfg) {
  const fields = new Map()
  const buckets = [
    ...(Array.isArray(cfg?.columnsSchema) ? cfg.columnsSchema : []),
    ...(Array.isArray(cfg?.editSchema) ? cfg.editSchema : []),
    ...(Array.isArray(cfg?.searchSchema) ? cfg.searchSchema : []),
  ]
  for (const col of buckets) {
    const code = col?.field || col?.fieldCode || col?.prop || col?.key
    if (!code)
      continue
    const label = col.label || col.title || col.fieldName || code
    if (!fields.has(code))
      fields.set(code, label)
  }
  return Array.from(fields.entries()).map(([value, label]) => ({
    value,
    label: label === value ? value : `${label}（${value}）`,
  }))
}

function resolveDisplayName(code) {
  if (!code)
    return ''
  const normalized = normalizeObjectCode(code)
  return menuCodeToLabel.value.get(normalized)
    || menuCodeToLabel.value.get(code)
    || lowcodeOptions.value.find(item => item.value === normalized || item.value === code)?.label
    || normalized
    || code
}

const filteredSummaries = computed(() => {
  const kw = String(searchParams.value?.keyword || '').trim().toLowerCase()
  const list = summaries.value.map(row => ({
    ...row,
    _displayName: resolveDisplayName(row.objectCode),
    _canonicalCode: normalizeObjectCode(row.objectCode),
  }))
  if (!kw)
    return list
  return list.filter((row) => {
    const code = String(row.objectCode || '').toLowerCase()
    const canon = String(row._canonicalCode || '').toLowerCase()
    const name = String(row._displayName || '').toLowerCase()
    const labels = (row.fieldLabels || []).join(' ').toLowerCase()
    return code.includes(kw) || canon.includes(kw) || name.includes(kw) || labels.includes(kw)
  })
})

const pagedSummaries = computed(() => {
  const start = (listPage.value - 1) * listPageSize.value
  return filteredSummaries.value.slice(start, start + listPageSize.value)
})

const listTotal = computed(() => filteredSummaries.value.length)

const fieldAclSnippet = computed(() => {
  const code = normalizeObjectCode(objectCode.value) || 'yourObjectCode'
  return `@FieldAcl(objectCode = "${code}")`
})

const dirtyObjectCode = computed(() => {
  if (!objectCode.value)
    return false
  return normalizeObjectCode(objectCode.value) !== objectCode.value
})

function renderSummaryActions(row) {
  return h('div', { class: 'table-action-column' }, [
    h('a', {
      class: 'table-action-link type-primary',
      title: '编辑',
      onClick: (e) => {
        e?.preventDefault()
        e?.stopPropagation()
        openEdit(row.objectCode)
      },
    }, '编辑'),
    h('span', { class: 'table-action-divider' }, ' | '),
    h('a', {
      class: 'table-action-link danger',
      title: '删除',
      onClick: (e) => {
        e?.preventDefault()
        e?.stopPropagation()
        handleDelete(row)
      },
    }, '删除'),
  ])
}

function renderFieldPreview(row) {
  const labels = (row.fieldLabels || []).filter(Boolean)
  if (!labels.length)
    return h('span', { class: 'empty-text' }, '未配置字段')

  const first = labels[0]
  const rest = labels.length - 1
  return h('div', { class: 'field-preview-tags' }, [
    h(NTag, { size: 'small', bordered: false }, { default: () => first }),
    rest > 0
      ? h(NTag, { size: 'small', bordered: false, type: 'info' }, { default: () => `+${rest}` })
      : null,
  ])
}

const summaryColumns = computed(() => [
  {
    title: '业务对象',
    key: 'objectCode',
    minWidth: 240,
    render: row => h(SystemTableCell, {
      title: row._displayName || resolveDisplayName(row.objectCode),
      subtitle: normalizeObjectCode(row.objectCode) || row.objectCode,
      interactive: true,
      tooltip: `编辑字段权限：${row._displayName || row.objectCode}`,
      onActivate: () => openEdit(row.objectCode),
    }),
  },
  {
    title: '已配字段',
    key: 'fieldCount',
    width: 110,
    render: row => h(NTag, { size: 'small', type: 'info', bordered: false }, {
      default: () => `${row.fieldCount || 0} 个`,
    }),
  },
  {
    title: '字段预览',
    key: 'fieldLabels',
    minWidth: 220,
    render: renderFieldPreview,
  },
  {
    title: '操作',
    key: 'action',
    width: 150,
    fixed: 'right',
    className: 'forge-table-action-column',
    render: renderSummaryActions,
  },
])

const columns = computed(() => [
  {
    title: '字段编码',
    key: 'fieldCode',
    width: 180,
    render(row) {
      if (fieldOptions.value.length) {
        return h(NSelect, {
          value: row.fieldCode || null,
          size: 'small',
          filterable: true,
          clearable: true,
          options: fieldOptions.value,
          placeholder: '选择字段',
          onUpdateValue: (v) => {
            row.fieldCode = v || ''
            const hit = fieldOptions.value.find(item => item.value === v)
            if (hit && !row.fieldLabel) {
              const raw = String(hit.label || '').replace(/（[^）]*）$/, '').trim()
              row.fieldLabel = raw || v
            }
          },
        })
      }
      return h(NInput, {
        value: row.fieldCode,
        size: 'small',
        placeholder: '如 phone',
        onUpdateValue: v => (row.fieldCode = v),
      })
    },
  },
  {
    title: '显示名',
    key: 'fieldLabel',
    width: 120,
    render(row) {
      return h(NInput, {
        value: row.fieldLabel,
        size: 'small',
        placeholder: '手机号',
        onUpdateValue: v => (row.fieldLabel = v),
      })
    },
  },
  {
    title: '模式',
    key: 'mode',
    width: 170,
    render(row) {
      return h(NSelect, {
        value: row.mode,
        size: 'small',
        options: modeOptions,
        onUpdateValue: v => (row.mode = v),
      })
    },
  },
  {
    title: '无权限时',
    key: 'unauthorizedAction',
    width: 110,
    render(row) {
      return h(NSelect, {
        value: row.unauthorizedAction,
        size: 'small',
        options: actionOptions,
        disabled: row.mode === 'OPEN',
        onUpdateValue: v => (row.unauthorizedAction = v),
      })
    },
  },
  {
    title: '打码规则',
    key: 'maskRule',
    width: 120,
    render(row) {
      return h(NSelect, {
        value: row.maskRule,
        size: 'small',
        options: maskRuleOptions,
        disabled: row.mode === 'OPEN' || row.unauthorizedAction !== 'MASK',
        onUpdateValue: v => (row.maskRule = v),
      })
    },
  },
  {
    title: '自定义掩码',
    key: 'maskPattern',
    width: 110,
    render(row) {
      return h(NInput, {
        value: row.maskPattern,
        size: 'small',
        placeholder: '****',
        disabled: row.maskRule !== 'CUSTOM',
        onUpdateValue: v => (row.maskPattern = v),
      })
    },
  },
  {
    title: '可看明文角色',
    key: 'viewRoleIds',
    minWidth: 200,
    render(row) {
      return h(NSelect, {
        value: row.viewRoleIds || [],
        size: 'small',
        multiple: true,
        filterable: true,
        maxTagCount: 2,
        options: roleOptions.value,
        disabled: row.mode === 'OPEN',
        onUpdateValue: v => (row.viewRoleIds = v),
      })
    },
  },
  {
    title: '可写角色',
    key: 'editRoleIds',
    minWidth: 200,
    render(row) {
      return h(NSelect, {
        value: row.editRoleIds || [],
        size: 'small',
        multiple: true,
        filterable: true,
        maxTagCount: 2,
        options: roleOptions.value,
        disabled: row.mode === 'OPEN',
        onUpdateValue: v => (row.editRoleIds = v),
      })
    },
  },
  {
    title: '操作',
    key: 'actions',
    width: 72,
    render(_row, index) {
      return h(NButton, {
        size: 'small',
        quaternary: true,
        type: 'error',
        onClick: () => rows.value.splice(index, 1),
      }, { default: () => '删除' })
    },
  },
])

async function loadRoles() {
  try {
    const res = await request.get('/system/role/page', { params: { pageNum: 1, pageSize: 200 } })
    const list = res?.data?.records || []
    roleOptions.value = list.map(item => ({
      label: item.roleName || item.roleKey || String(item.id),
      value: item.id,
    }))
  }
  catch {
    roleOptions.value = []
  }
}

async function loadMenuTree() {
  menuLoading.value = true
  try {
    const res = await request.get('/system/resource/tree', { needTip: false })
    const list = Array.isArray(res) ? res : (Array.isArray(res?.data) ? res.data : [])
    const keyMap = new Map()
    const labelMap = new Map()
    menuTreeOptions.value = buildMenuTree(list, keyMap, labelMap)
    menuKeyToCode.value = keyMap
    menuCodeToLabel.value = labelMap
  }
  catch {
    menuTreeOptions.value = []
    menuKeyToCode.value = new Map()
    menuCodeToLabel.value = new Map()
  }
  finally {
    menuLoading.value = false
  }
}

async function loadLowcodeOptions() {
  if (lowcodeLoaded.value)
    return
  lowcodeLoading.value = true
  try {
    const res = await crudConfigPage({ pageNum: 1, pageSize: 200 })
    const records = res?.data?.records || res?.records || []
    lowcodeOptions.value = records
      .filter(item => item?.configKey)
      .map(item => ({
        value: item.configKey,
        label: item.menuName || item.objectName || item.tableComment || item.appName || item.configKey,
      }))
    lowcodeLoaded.value = true
  }
  catch {
    lowcodeOptions.value = []
  }
  finally {
    lowcodeLoading.value = false
  }
}

async function loadSummaries() {
  summaryLoading.value = true
  try {
    const res = await listFieldPermissionSummaries()
    summaries.value = Array.isArray(res?.data) ? res.data : (Array.isArray(res) ? res : [])
    const maxPage = Math.max(1, Math.ceil((filteredSummaries.value.length || 1) / listPageSize.value))
    if (listPage.value > maxPage)
      listPage.value = maxPage
  }
  catch (e) {
    summaries.value = []
    message.error(e?.message || '加载已配置列表失败')
  }
  finally {
    summaryLoading.value = false
  }
}

async function loadFieldCandidates(code) {
  fieldOptions.value = []
  const key = normalizeObjectCode(code)
  if (!key || sourceType.value !== 'lowcode')
    return
  try {
    const res = await crudConfigRender(key, false, { needTip: false, timeout: 8000 })
    const cfg = res?.data || res || {}
    fieldOptions.value = extractFieldOptions(cfg)
  }
  catch {
    fieldOptions.value = []
  }
}

async function loadDetail() {
  if (!objectCode.value) {
    message.warning('请先选择业务对象')
    return
  }
  loading.value = true
  try {
    await loadFieldCandidates(objectCode.value)
    const res = await getFieldPermissionDetail(objectCode.value)
    const policies = res?.data?.policies || []
    const grants = res?.data?.roleGrants || []
    const grantMap = new Map()
    for (const g of grants) {
      const key = g.fieldCode
      if (!grantMap.has(key))
        grantMap.set(key, { viewRoleIds: [], editRoleIds: [] })
      const bucket = grantMap.get(key)
      if (g.canView === 1)
        bucket.viewRoleIds.push(g.roleId)
      if (g.canEdit === 1)
        bucket.editRoleIds.push(g.roleId)
    }
    rows.value = policies.length
      ? policies.map((p) => {
          const g = grantMap.get(p.fieldCode) || { viewRoleIds: [], editRoleIds: [] }
          return {
            fieldCode: p.fieldCode,
            fieldLabel: p.fieldLabel || '',
            mode: p.mode || 'RESTRICTED',
            unauthorizedAction: p.unauthorizedAction || 'HIDE',
            maskRule: p.maskRule || 'ALL_STAR',
            maskPattern: p.maskPattern || '',
            viewRoleIds: g.viewRoleIds,
            editRoleIds: g.editRoleIds,
          }
        })
      : []
    loaded.value = true
    objectLabel.value = resolveDisplayName(objectCode.value)
  }
  catch (e) {
    message.error(e?.message || '加载失败')
  }
  finally {
    loading.value = false
  }
}

function syncSourceForCode(code) {
  if (!code)
    return
  const canon = normalizeObjectCode(code)
  const inLowcode = lowcodeOptions.value.some(item => item.value === canon || item.value === code)
  if (inLowcode || String(code).includes('configKey=') || String(code).includes('lowcode-runtime')) {
    sourceType.value = 'lowcode'
    lowcodeValue.value = inLowcode ? (lowcodeOptions.value.find(i => i.value === canon || i.value === code)?.value || canon) : canon
    menuTreeValue.value = null
    return
  }
  sourceType.value = 'menu'
  lowcodeValue.value = null
  let foundKey = null
  for (const [key, value] of menuKeyToCode.value.entries()) {
    if (value === code || value === canon) {
      foundKey = key
      break
    }
  }
  menuTreeValue.value = foundKey
}

async function openEdit(code, opts = {}) {
  const create = Boolean(opts.create)
  viewMode.value = 'edit'
  loaded.value = false
  rows.value = []
  fieldOptions.value = []
  objectCode.value = code || null
  objectLabel.value = code ? resolveDisplayName(code) : ''

  if (code) {
    if (!lowcodeLoaded.value)
      await loadLowcodeOptions()
    syncSourceForCode(code)
    await loadDetail()
  }
  else if (create) {
    sourceType.value = 'menu'
    menuTreeValue.value = null
    lowcodeValue.value = null
  }
}

function backToList() {
  viewMode.value = 'list'
  objectCode.value = null
  objectLabel.value = ''
  menuTreeValue.value = null
  lowcodeValue.value = null
  rows.value = []
  loaded.value = false
  fieldOptions.value = []
  loadSummaries()
}

async function handleSave() {
  if (!objectCode.value) {
    message.warning('请先选择业务对象')
    return
  }
  // 保存时强制规范 objectCode，避免再次写入 lowcode-runtime?... 脏值
  const saveCode = normalizeObjectCode(objectCode.value)
  if (!saveCode) {
    message.warning('业务对象编码无效')
    return
  }
  const policies = []
  const roleGrants = []
  for (const row of rows.value) {
    if (!row.fieldCode?.trim())
      continue
    policies.push({
      fieldCode: row.fieldCode.trim(),
      fieldLabel: row.fieldLabel,
      mode: row.mode || 'RESTRICTED',
      unauthorizedAction: row.unauthorizedAction || 'HIDE',
      maskRule: row.maskRule,
      maskPattern: row.maskPattern,
    })
    const viewIds = new Set(row.viewRoleIds || [])
    const editIds = new Set(row.editRoleIds || [])
    for (const id of editIds)
      viewIds.add(id)
    for (const roleId of viewIds) {
      roleGrants.push({
        roleId,
        fieldCode: row.fieldCode.trim(),
        canView: 1,
        canEdit: editIds.has(roleId) ? 1 : 0,
      })
    }
  }
  saving.value = true
  try {
    await saveFieldPermission({
      objectCode: saveCode,
      policies,
      roleGrants,
    })
    if (objectCode.value !== saveCode) {
      objectCode.value = saveCode
      objectLabel.value = resolveDisplayName(saveCode)
      message.success(`已保存到规范编码 ${saveCode}（请同步 @FieldAcl）`)
    }
    else {
      message.success('已保存')
    }
    refreshHint.value = '配置已保存，请重新打开业务页面'
    loaded.value = true
    await loadSummaries()
  }
  catch (e) {
    message.error(e?.message || '保存失败')
  }
  finally {
    saving.value = false
  }
}

async function handleRefreshCache() {
  refreshing.value = true
  try {
    await refreshFieldPermissionCache()
    refreshHint.value = '缓存已刷新，请重新打开业务页面'
    message.success('字段权限缓存已刷新')
  }
  catch (e) {
    message.error(e?.message || '刷新失败')
  }
  finally {
    refreshing.value = false
  }
}

function handleDelete(row) {
  const name = row._displayName || resolveDisplayName(row.objectCode) || row.objectCode
  const code = row.objectCode
  window.$dialog.warning({
    title: '确认删除',
    content: `删除「${name}」的字段权限后，该业务对象将不再按策略隐藏/打码。后端 @FieldAcl(objectCode="${normalizeObjectCode(code)}") 也会失去对应配置。`,
    positiveText: '确认删除',
    negativeText: '取消',
    onPositiveClick: async () => {
      try {
        const res = await deleteFieldPermission(code)
        if (res?.code === 200 || res === true || res?.success) {
          message.success('已删除')
          await loadSummaries()
          return true
        }
        message.error(res?.msg || res?.message || '删除失败')
        return false
      }
      catch (e) {
        message.error(e?.message || '删除失败')
        return false
      }
    },
  })
}

function addField() {
  if (!objectCode.value) {
    message.warning('请先选择业务对象')
    return
  }
  loaded.value = true
  rows.value.push(emptyRow())
}

function applyObjectCode(next) {
  const code = next ? normalizeObjectCode(next) : null
  if (objectCode.value === code)
    return
  objectCode.value = code
  objectLabel.value = code ? resolveDisplayName(code) : ''
  rows.value = []
  loaded.value = false
  fieldOptions.value = []
  if (code)
    loadDetail()
}

function handleSearch() {
  listPage.value = 1
}

function handleReset() {
  searchParams.value = { keyword: '' }
  listPage.value = 1
}

watch(sourceType, async (type) => {
  if (viewMode.value !== 'edit')
    return
  menuTreeValue.value = null
  lowcodeValue.value = null
  applyObjectCode(null)
  if (type === 'lowcode')
    await loadLowcodeOptions()
})

watch(menuTreeValue, (key) => {
  if (viewMode.value !== 'edit' || sourceType.value !== 'menu')
    return
  applyObjectCode(key ? (menuKeyToCode.value.get(key) || null) : null)
})

watch(lowcodeValue, (value) => {
  if (viewMode.value !== 'edit' || sourceType.value !== 'lowcode')
    return
  applyObjectCode(value || null)
})

onMounted(async () => {
  await Promise.all([loadRoles(), loadMenuTree(), loadLowcodeOptions(), loadSummaries()])
})
</script>

<template>
  <div class="field-permission-panel">
    <!-- 列表：对齐同页「数据范围」AiCrud 布局（搜索 / 工具栏 / 表格 / 分页） -->
    <div v-if="viewMode === 'list'" class="field-permission-list ai-crud-page">
      <div v-show="searchPanelVisible" class="ai-crud-search">
        <AiSearch
          v-model="searchParams"
          :schema="searchSchema"
          :grid-cols="3"
          label-width="84"
          :max-visible-fields="2"
          :y-gap="8"
          @search="handleSearch"
          @reset="handleReset"
        />
      </div>

      <div class="ai-crud-main">
        <div class="ai-crud-table">
          <div class="ai-table-wrapper">
            <div class="ai-table-toolbar">
              <div class="ai-table-toolbar-left">
                <div class="ai-crud-toolbar">
                  <div class="toolbar-left">
                    <NButton type="primary" size="small" @click="openEdit(null, { create: true })">
                      新增配置
                    </NButton>
                    <NTooltip trigger="hover" :style="{ maxWidth: '360px' }">
                      <template #trigger>
                        <NButton size="small" :loading="refreshing" :disabled="refreshing" @click="handleRefreshCache">
                          <template #icon>
                            <span class="i-lucide:refresh-cw" aria-hidden="true" />
                          </template>
                          刷新字段权限
                        </NButton>
                      </template>
                      {{ fieldAclHelp }}
                    </NTooltip>
                  </div>
                </div>
              </div>
              <div class="ai-table-toolbar-right">
                <span class="permission-update-hint" role="status">{{ refreshHint }}</span>
                <NButton size="small" quaternary :loading="summaryLoading" @click="loadSummaries">
                  刷新列表
                </NButton>
                <AiToolbarAction
                  :columns="summaryColumns"
                  :show-refresh="true"
                  :show-density="false"
                  :show-column-filter="false"
                  :show-render-mode-switch="false"
                  :show-search-toggle="true"
                  :search-visible="searchPanelVisible"
                  @refresh="loadSummaries"
                  @search-toggle="searchPanelVisible = !searchPanelVisible"
                />
              </div>
            </div>

            <NDataTable
              v-if="summaryLoading || listTotal > 0"
              :columns="summaryColumns"
              :data="pagedSummaries"
              :loading="summaryLoading"
              :row-key="row => row.objectCode"
              :bordered="false"
              :single-line="true"
              size="small"
              :scroll-x="760"
            />
            <div v-else class="field-permission-empty">
              <NEmpty description="暂无字段权限配置">
                <template #extra>
                  <NButton size="small" type="primary" @click="openEdit(null, { create: true })">
                    新增配置
                  </NButton>
                </template>
              </NEmpty>
            </div>

            <div v-if="listTotal > 0" class="field-permission-list__pagination">
              <NPagination
                v-model:page="listPage"
                v-model:page-size="listPageSize"
                :item-count="listTotal"
                :page-sizes="[10, 20, 50]"
                show-size-picker
                show-quick-jumper
                size="small"
              >
                <template #prefix="{ itemCount }">
                  共 {{ itemCount }} 条
                </template>
              </NPagination>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 编辑某一业务对象 -->
    <div v-else class="field-permission-edit">
      <div class="field-permission-edit-bar">
        <NButton size="small" quaternary @click="backToList">
          <template #icon>
            <span class="i-lucide:arrow-left" aria-hidden="true" />
          </template>
          返回列表
        </NButton>
        <div class="field-permission-edit-bar__title">
          <span>{{ objectLabel || '新增字段权限' }}</span>
          <NTag v-if="objectCode" size="small" :bordered="false" type="warning">
            objectCode = {{ normalizeObjectCode(objectCode) }}
          </NTag>
        </div>
      </div>

      <NAlert v-if="dirtyObjectCode" type="warning" :bordered="false" class="field-acl-tip">
        当前库里存的是脏编码（带 lowcode-runtime 查询串）。保存后会自动规范为
        <code>{{ normalizeObjectCode(objectCode) }}</code>
        ，请把后端改成
        <code>{{ fieldAclSnippet }}</code>。
      </NAlert>
      <NAlert v-else type="info" :bordered="false" class="field-acl-tip">
        手写 Controller 请标注
        <code>{{ fieldAclSnippet }}</code>
        ，与上方业务对象编码一致才会生效。
      </NAlert>

      <div class="field-permission-toolbar">
        <div class="field-permission-field">
          <div class="field-permission-field__label">
            配置来源
          </div>
          <NRadioGroup v-model:value="sourceType" size="small" class="field-permission-source">
            <NRadioButton value="menu">
              手写页面
            </NRadioButton>
            <NRadioButton value="lowcode">
              低代码
            </NRadioButton>
          </NRadioGroup>
        </div>

        <div class="field-permission-field field-permission-field--object">
          <div class="field-permission-field__label">
            业务对象
          </div>
          <NTreeSelect
            v-if="sourceType === 'menu'"
            v-model:value="menuTreeValue"
            class="field-permission-object"
            filterable
            clearable
            :loading="menuLoading"
            :options="menuTreeOptions"
            key-field="key"
            label-field="label"
            placeholder="从菜单树选择页面"
            :default-expand-all="false"
          />
          <NSelect
            v-else
            v-model:value="lowcodeValue"
            class="field-permission-object"
            filterable
            clearable
            :loading="lowcodeLoading"
            :options="lowcodeOptions"
            placeholder="选择低代码配置"
          />
        </div>

        <div class="field-permission-field field-permission-field--actions">
          <div class="field-permission-field__label field-permission-field__label--spacer">
            操作
          </div>
          <div class="field-permission-toolbar__actions">
            <NButton size="small" :loading="loading" :disabled="!objectCode" @click="loadDetail">
              加载
            </NButton>
            <NButton size="small" :disabled="!objectCode" @click="addField">
              新增字段
            </NButton>
            <NButton type="primary" size="small" :loading="saving" :disabled="!objectCode" @click="handleSave">
              保存
            </NButton>
          </div>
        </div>
      </div>

      <div class="field-permission-table">
        <NDataTable
          v-if="loaded || rows.length"
          :columns="columns"
          :data="rows"
          :bordered="false"
          :single-line="false"
          size="small"
          :scroll-x="1180"
        />
        <div v-else class="field-permission-empty">
          <NEmpty :description="objectCode ? '暂无字段策略，可新增字段' : '请先选择业务对象'">
            <template #extra>
              <NSpace>
                <NButton size="small" :disabled="!objectCode" @click="addField">
                  新增字段
                </NButton>
              </NSpace>
            </template>
          </NEmpty>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.field-permission-panel {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
  height: 100%;
}

.field-permission-list {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
  height: 100%;
}

.field-permission-list :deep(.ai-crud-main),
.field-permission-list :deep(.ai-crud-table),
.field-permission-list :deep(.ai-table-wrapper) {
  display: flex;
  flex: 1 1 auto;
  flex-direction: column;
  min-height: 0;
}

.field-permission-list :deep(.ai-table-toolbar) {
  flex: 0 0 auto;
}

.field-permission-list :deep(.ai-table-toolbar-right) {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.permission-update-hint {
  color: var(--text-tertiary);
  font-size: 12px;
}

.field-preview-tags {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.field-permission-list__pagination {
  display: flex;
  flex: 0 0 auto;
  justify-content: flex-end;
  margin-top: 12px;
  padding-top: 8px;
}

.field-permission-edit {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
}

.field-acl-tip {
  margin-bottom: 12px;
}

.field-acl-tip :deep(code) {
  padding: 1px 6px;
  border-radius: 4px;
  background: rgba(0, 0, 0, 0.04);
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12px;
}

.field-permission-edit-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.field-permission-edit-bar__title {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  font-weight: 500;
}

.field-permission-toolbar {
  display: grid;
  grid-template-columns: 200px minmax(260px, 1fr) auto;
  gap: 12px 16px;
  align-items: end;
  margin-bottom: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--border-light);
}

.field-permission-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}

.field-permission-field__label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 18px;
  color: var(--text-secondary);
  font-size: 13px;
  line-height: 18px;
}

.field-permission-field__label--spacer {
  visibility: hidden;
}

.field-help-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  margin-left: 4px;
  padding: 0;
  border: 0;
  color: var(--text-tertiary);
  font-size: 14px;
  line-height: 1;
  background: transparent;
  cursor: help;
}

.field-help-btn:hover {
  color: var(--primary-color);
}

.field-permission-source,
.field-permission-object,
.field-permission-toolbar__actions {
  height: 34px;
}

.field-permission-object {
  width: 100%;
}

.field-permission-toolbar__actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.field-permission-table {
  position: relative;
  flex: 1;
  min-height: 280px;
}

.field-permission-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 280px;
  border: 1px dashed var(--border-light);
  border-radius: 6px;
}

.empty-text {
  color: var(--text-tertiary);
  font-size: 12px;
}

.toolbar-left {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

@media (max-width: 960px) {
  .field-permission-toolbar {
    grid-template-columns: 1fr;
    align-items: stretch;
  }

  .field-permission-field__label--spacer {
    display: none;
  }

  .field-permission-source,
  .field-permission-object,
  .field-permission-toolbar__actions {
    height: auto;
    min-height: 34px;
  }
}
</style>
