<template>
  <div class="data-permission-workbench">
    <div class="data-permission-workbench__header">
      <div class="data-permission-workbench__identity">
        <span class="data-permission-workbench__icon" aria-hidden="true"><span class="i-lucide:shield" /></span>
        <div>
          <div class="data-permission-workbench__title">
            数据权限配置
            <NTooltip placement="bottom-start" :style="{ maxWidth: '300px' }">
              <template #trigger>
                <button type="button" class="data-permission-help" aria-label="说明">
                  <span class="i-lucide:circle-help" aria-hidden="true" />
                </button>
              </template>
              在这里维护业务页面的数据范围接入和查看字段规则。角色授权在角色管理中配置。
            </NTooltip>
          </div>
          <div class="data-permission-workbench__desc">
            维护数据范围接入，按业务查看角色字段权限
          </div>
        </div>
      </div>
      <NPopover v-if="activeTab === 'field'" trigger="click" placement="bottom-end">
        <template #trigger>
          <NButton size="small">
            <template #icon>
              <span class="i-lucide:book-open" aria-hidden="true" />
            </template>
            操作指南
          </NButton>
        </template>
        <ol class="data-permission-guide">
          <li>选择角色和适用页面。</li>
          <li>逐个设置字段权限，或勾选后批量设置。脱敏字段可以选择规则。</li>
          <li>检查改动后点「保存配置」。</li>
        </ol>
      </NPopover>
    </div>

    <NTabs v-model:value="activeTab" type="line" class="data-permission-tabs">
      <NTabPane name="scope" class="data-permission-pane" display-directive="show:lazy">
        <template #tab>
          <span class="data-permission-tab-label">
            <span class="data-permission-tab-icon i-lucide:list-filter" aria-hidden="true" />
            数据范围接入
          </span>
        </template>
        <AiCrudPage
          ref="crudRef"
          class="data-scope-page"
          api="/system/dataScopeConfig"
          :api-config="apiConfig"
          :search-schema="searchSchema"
          :columns="tableColumns"
          :edit-schema="editSchema"
          :before-render-form="beforeRenderForm"
          :before-submit="beforeSubmit"
          row-key="id"
          add-button-text="新增接入"
          :show-render-mode-switch="false"
          :table-props="{ showRefresh: false }"
          :load-detail-on-edit="true"
          :edit-grid-cols="24"
          edit-label-placement="top"
          edit-label-align="left"
          :edit-x-gap="16"
          :edit-y-gap="8"
          edit-form-class="system-edit-form"
          edit-size="small"
          form-open-mode="drawer"
          :modal-width="isNarrow ? '100vw' : '960px'"
          :hide-form-section-nav="true"
          :hide-selection="true"
          :hide-batch-delete="true"
          :scroll-x="isNarrow ? 334 : 920"
          :search-grid-cols="isNarrow ? 1 : 3"
          :search-max-visible-fields="2"
          :search-y-gap="8"
          search-label-width="84"
          @submit-success="handleSaved"
        >
          <template #toolbar-end>
            <NTooltip trigger="hover">
              <template #trigger>
                <NButton size="small" :loading="refreshing" :disabled="refreshing" @click="refreshPermissions">
                  <template #icon>
                    <span class="i-lucide:refresh-cw" aria-hidden="true" />
                  </template>
                  刷新数据权限
                </NButton>
              </template>
              配置保存后自动更新。相关页面仍显示旧的数据范围时，可手动刷新，再重新查询。
            </NTooltip>
          </template>
          <template #toolbar-right-start>
            <span class="permission-update-hint" role="status">{{ refreshHint }}</span>
            <NButton size="small" quaternary @click="crudRef?.refresh()">
              刷新列表
            </NButton>
          </template>

          <template #form-resourceCode="{ value, updateValue, formData }">
            <NSelect
              :value="value"
              filterable
              tag
              clearable
              :options="pageOptions"
              placeholder="选择要设置数据范围的页面"
              @update:value="(next) => handlePageChange(next, updateValue, formData)"
            />
          </template>

          <template #form-technicalConfig="{ formData }">
            <NCollapse v-model:expanded-names="expandedTechnical">
              <NCollapseItem name="technical" title="技术配置">
                <template #header-extra>
                  <span class="technical-summary">{{ formData.mapperMethod ? '已绑定查询方法' : '待完善 · 必填' }}</span>
                </template>
                <div class="technical-fields">
                  <p class="technical-intro">
                    由技术人员绑定查询方法和数据库字段。日常启停无需修改。
                  </p>
                  <label class="technical-field">
                    <span>查询方法 <span class="required-mark">*</span></span>
                    <div class="mapper-field">
                      <NInput
                        :value="formData.mapperMethod"
                        type="textarea"
                        :autosize="{ minRows: 2, maxRows: 4 }"
                        placeholder="完整方法名，必须与 XML 中 namespace.方法名 一致，例如：&#10;com.mdframe.forge.plugin.system.mapper.SysUserMapper.selectUserPage"
                        @update:value="value => patchForm(formData, 'mapperMethod', value)"
                      />
                      <div class="mapper-field__hint">
                        必须与后台查询方法一致，选择适用页面不会自动完成绑定。
                      </div>
                      <div class="mapper-field__examples">
                        <button
                          v-for="item in mapperExamples"
                          :key="item.value"
                          type="button"
                          class="mapper-example"
                          @click="patchForm(formData, 'mapperMethod', item.value)"
                        >
                          <span>{{ item.label }}</span>
                          <code>{{ shortMapper(item.value) }}</code>
                        </button>
                      </div>
                    </div>
                  </label>
                  <label class="technical-field">
                    <span>主表别名</span>
                    <NInput :value="formData.tableAlias" placeholder="如 t，查询无别名可留空" @update:value="value => patchForm(formData, 'tableAlias', value)" />
                  </label>
                  <div class="technical-field-grid">
                    <label class="technical-field">
                      <span>用户区划字段（选填）</span>
                      <NInput :value="formData.userRegionColumn" placeholder="关联用户表时使用" @update:value="value => patchForm(formData, 'userRegionColumn', value)" />
                    </label>
                    <label class="technical-field">
                      <span>用户表别名（选填）</span>
                      <NInput :value="formData.userTableAlias" placeholder="如 u" @update:value="value => patchForm(formData, 'userTableAlias', value)" />
                    </label>
                  </div>
                </div>
              </NCollapseItem>
            </NCollapse>
          </template>

          <template #form-scopeRules="{ formData }">
            <DataScopeRuleEditor :form-data="formData" @update="(field, value) => patchForm(formData, field, value)" />
          </template>
        </AiCrudPage>
      </NTabPane>
      <NTabPane name="field" class="data-permission-pane" display-directive="show:lazy">
        <template #tab>
          <span class="data-permission-tab-label">
            <span class="data-permission-tab-icon i-lucide:eye-off" aria-hidden="true" />
            字段权限
          </span>
        </template>
        <FieldPermissionPanel>
          <template #toolbar-end="{ role, objectCode, dirty }">
            <NButton
              v-if="canOpenRoleManagement"
              size="small"
              :disabled="dirty"
              :title="dirty ? '请先保存或取消当前修改' : '打开此角色的字段权限'"
              @click="openRoleFields(role.id, objectCode)"
            >
              在角色中配置
            </NButton>
          </template>
        </FieldPermissionPanel>
      </NTabPane>
    </NTabs>
  </div>
</template>

<script setup>
import { useMediaQuery } from '@vueuse/core'
import { NButton, NCollapse, NCollapseItem, NDropdown, NInput, NPopover, NSelect, NTabPane, NTabs, NTooltip } from 'naive-ui'
import { computed, h, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { AiCrudPage } from '@/components/ai-form'
import SystemTableCell from '@/components/common/SystemTableCell.vue'
import { useDict } from '@/composables/useDict'
import { usePermissionStore } from '@/store'
import { toNumberDictOptions } from '@/utils/dict-options'
import { request } from '@/utils/request'
import DataScopeRuleEditor from './components/DataScopeRuleEditor.vue'
import DataScopeStatusSwitch from './components/DataScopeStatusSwitch.vue'
import FieldPermissionPanel from './components/FieldPermissionPanel.vue'

defineOptions({ name: 'DataScopeConfig' })

const route = useRoute()
const router = useRouter()
const ROLE_MANAGEMENT_PATH = '/system/role'
const permissionStore = usePermissionStore()
const canOpenRoleManagement = computed(() => permissionStore.accessRoutes.some(item => item.path === ROLE_MANAGEMENT_PATH))
const activeTab = ref(route.query.tab === 'field' ? 'field' : 'scope')
const crudRef = ref(null)

watch(activeTab, (tab) => {
  const nextQuery = { ...route.query }
  if (tab === 'field')
    nextQuery.tab = 'field'
  else
    delete nextQuery.tab
  router.replace({ query: nextQuery })
})

watch(() => route.query.tab, (tab) => {
  activeTab.value = tab === 'field' ? 'field' : 'scope'
})
const isNarrow = useMediaQuery('(max-width: 640px)')
const pageOptions = ref([])
const refreshing = ref(false)
const expandedTechnical = ref([])
const refreshHint = ref('保存后自动更新权限')
const { dict } = useDict('sys_enable_disable')
const statusOptions = computed(() => toNumberDictOptions(dict.value.sys_enable_disable))

const apiConfig = {
  list: 'get@/system/dataScopeConfig/page',
  detail: 'post@/system/dataScopeConfig/getById',
  add: 'post@/system/dataScopeConfig/add',
  update: 'post@/system/dataScopeConfig/edit',
  delete: 'post@/system/dataScopeConfig/removeBatch',
}

const mapperExamples = [
  { label: '用户分页', value: 'com.mdframe.forge.plugin.system.mapper.SysUserMapper.selectUserPage' },
  { label: '组织列表', value: 'com.mdframe.forge.plugin.system.mapper.SysOrgMapper.selectOrgList' },
  { label: '流程监控', value: 'com.mdframe.forge.starter.flow.mapper.FlowBusinessMapper.selectMonitorBusinessPage' },
]

const searchSchema = computed(() => [
  { field: 'resourceName', label: '适用页面', type: 'input', props: { placeholder: '搜索页面名称' } },
  { field: 'enabled', label: '规则状态', type: 'select', props: { placeholder: '全部状态', options: statusOptions.value } },
])

const tableColumns = computed(() => [
  {
    prop: 'resourceName',
    label: '适用页面',
    minWidth: isNarrow.value ? 160 : 240,
    render: row => h(SystemTableCell, {
      title: row.resourceName || '-',
      subtitle: row.resourceCode || '未设置编码',
      interactive: true,
      tooltip: `编辑数据范围：${row.resourceName || row.resourceCode || '-'}`,
      onActivate: () => crudRef.value?.showEdit(row),
    }),
  },
  {
    prop: 'scopeFields',
    label: '支持的限制范围',
    minWidth: 200,
    render: renderScopeTags,
  },
  {
    prop: 'enabled',
    label: '规则状态',
    width: isNarrow.value ? 110 : 148,
    render: row => h(DataScopeStatusSwitch, {
      row,
      options: statusOptions.value,
      onUpdated: handleSaved,
      onRefresh: () => crudRef.value?.refresh(),
    }),
  },
  {
    prop: 'remark',
    label: '备注',
    minWidth: 180,
    ellipsis: { tooltip: true },
  },
  {
    prop: 'action',
    label: '操作',
    width: isNarrow.value ? 64 : 206,
    fixed: isNarrow.value ? undefined : 'right',
    render: isNarrow.value ? renderMobileActions : undefined,
    actions: isNarrow.value
      ? undefined
      : [
          { label: '编辑', key: 'edit', type: 'primary', onClick: row => crudRef.value?.showEdit(row) },
          { label: '配置角色', key: 'authorize', visible: canConfigureRole, onClick: openRoleScope },
          { label: '删除', key: 'delete', type: 'error', onClick: handleDelete },
        ],
  },
].filter(column => !isNarrow.value || !['scopeFields', 'remark'].includes(column.prop)))

function renderMobileActions(row) {
  const actions = {
    edit: () => crudRef.value?.showEdit(row),
    authorize: () => openRoleScope(row),
    delete: () => handleDelete(row),
  }
  return h(NDropdown, {
    trigger: 'click',
    options: [
      { label: '编辑', key: 'edit' },
      ...(canConfigureRole(row) ? [{ label: '配置角色', key: 'authorize' }] : []),
      { label: '删除', key: 'delete' },
    ],
    onSelect: key => actions[key]?.(),
  }, {
    default: () => h(NButton, {
      'text': true,
      'aria-label': `${row.resourceName || '此规则'}的更多操作`,
    }, { default: () => h('span', { 'class': 'i-lucide:ellipsis', 'aria-hidden': true }) }),
  })
}

function canConfigureRole(row) {
  return canOpenRoleManagement.value && Number(row.enabled) === 1 && !!row.resourceCode
}

function openRoleScope(row) {
  router.push({ path: ROLE_MANAGEMENT_PATH, query: { permissionModule: row.resourceCode, permissionPageName: row.resourceName } })
}

function openRoleFields(roleId, objectCode) {
  router.push({ path: ROLE_MANAGEMENT_PATH, query: { authorizeRole: roleId, permissionObject: objectCode } })
}

const editSchema = computed(() => [
  {
    type: 'card',
    nodeType: 'card',
    label: '适用页面',
    props: { icon: 'forge:monitor', bordered: true },
    children: [
      {
        field: 'resourceCode',
        label: '选择页面',
        type: 'slot',
        slotName: 'resourceCode',
        span: 24,
        rules: [{ required: true, message: '请选择适用页面', trigger: 'change' }],
      },
      {
        field: 'resourceName',
        label: '显示名称',
        type: 'input',
        span: 24,
        rules: [{ required: true, message: '请输入显示名称', trigger: 'blur' }],
        props: { placeholder: '如：用户管理' },
      },
    ],
  },
  {
    type: 'card',
    nodeType: 'card',
    label: '支持的限制范围',
    props: { icon: 'forge:actions', bordered: true },
    children: [
      {
        field: 'scopeRules',
        label: '过滤规则',
        type: 'slot',
        slotName: 'scopeRules',
        span: 24,
        showLabel: false,
      },
      {
        field: 'remark',
        label: '备注',
        type: 'textarea',
        span: 24,
        props: { rows: 2, maxlength: 500, placeholder: '说明规则的用途，方便其他管理员理解' },
      },
      {
        field: 'technicalConfig',
        type: 'slot',
        slotName: 'technicalConfig',
        span: 24,
        showLabel: false,
      },
    ],
  },
])

function renderScopeTags(row) {
  const values = []
  if (hasValue(row.userIdColumn))
    values.push('本人')
  if (hasValue(row.orgIdColumn))
    values.push('本组织')
  if (hasValue(row.regionCodeColumn))
    values.push('本区划')
  if (hasValue(row.tenantIdColumn))
    values.push('租户')
  if (Number(row.flowRelatedVisible) === 1)
    values.push('经手可见')

  if (!values.length)
    return h('span', { class: 'empty-text' }, '未配置过滤')

  return h(SystemTableCell, { values })
}

function hasValue(value) {
  return String(value || '').trim() !== ''
}

function shortMapper(mapperMethod) {
  if (!mapperMethod)
    return '未填写'
  const parts = String(mapperMethod).split('.')
  if (parts.length < 2)
    return mapperMethod
  return `${parts[parts.length - 2]}.${parts[parts.length - 1]}`
}

function patchForm(formData, field, value) {
  formData[field] = value
}

function handlePageChange(next, updateValue, formData) {
  updateValue(next)
  const matched = pageOptions.value.find(item => item.value === next)
  if (matched?.resourceName)
    formData.resourceName = matched.resourceName
}

function beforeRenderForm(row) {
  expandedTechnical.value = row?.mapperMethod ? [] : ['technical']
  if (!row) {
    return {
      enabled: 1,
      tableAlias: 't',
      userIdColumn: 'create_by',
      orgIdColumn: 'org_id',
      tenantIdColumn: 'tenant_id',
      flowRelatedVisible: 0,
      recordIdColumn: 'id',
    }
  }
  return {
    ...row,
    enabled: Number(row.enabled) === 0 ? 0 : 1,
    flowRelatedVisible: Number(row.flowRelatedVisible) === 1 ? 1 : 0,
    recordIdColumn: row.recordIdColumn || 'id',
  }
}

function beforeSubmit(formData) {
  if (!hasValue(formData.userIdColumn) && !hasValue(formData.orgIdColumn)) {
    window.$message?.error('至少配置「按本人限制」或「按组织限制」')
    return false
  }
  if (!hasValue(formData.mapperMethod)) {
    expandedTechnical.value = ['technical']
    window.$message?.error('请完善「技术配置」中的查询方法')
    return false
  }
  const payload = { ...formData }
  delete payload.scopeRules
  delete payload.technicalConfig
  delete payload.enabled
  if (Number(payload.flowRelatedVisible) !== 1) {
    payload.flowRelatedVisible = 0
    payload.flowBusinessType = undefined
    payload.recordIdColumn = undefined
  }
  Object.keys(payload).forEach((key) => {
    if (typeof payload[key] === 'string')
      payload[key] = payload[key].trim()
  })
  return payload
}

async function refreshPermissions() {
  if (refreshing.value) {
    return
  }
  refreshing.value = true
  try {
    const response = await request.post('/system/dataScopeConfig/refreshCache', undefined, { needTip: false })
    if (response?.code !== 200) {
      throw new Error(response?.message || '刷新数据权限失败，请重试')
    }
    refreshHint.value = '数据权限已刷新，请重新查询业务页面'
    window.$message.success('数据权限已刷新，请在相关页面重新查询')
  }
  catch (error) {
    refreshHint.value = '权限刷新未完成，请重试'
    window.$message.error(error?.message || '刷新数据权限失败，请重试')
  }
  finally {
    refreshing.value = false
  }
}

function handleSaved() {
  refreshHint.value = '配置已保存，请重新查询业务页面'
}

function handleDelete(row) {
  window.$dialog.warning({
    title: '确认删除',
    content: `删除「${row.resourceName || row.resourceCode || row.id}」后将移除此规则，查询按系统的未配置策略处理。如需暂时停用，请使用列表中的开关。`,
    positiveText: '确认删除',
    negativeText: '取消',
    onPositiveClick: async () => {
      try {
        const res = await request.post('/system/dataScopeConfig/remove', null, {
          params: { id: row.id },
        })
        if (res.code === 200) {
          window.$message.success('已删除')
          crudRef.value?.refresh()
        }
      }
      catch {
        window.$message.error('删除失败')
      }
    },
  })
}

function flattenPages(nodes = [], parentName = '', result = []) {
  nodes.forEach((node) => {
    const type = Number(node.resourceType)
    const name = node.resourceName || node.perms || node.path || ''
    const label = parentName && type !== 2 ? `${parentName} / ${name}` : name
    if ((type === 2 || type === 3 || type === 4) && node.perms) {
      result.push({
        label,
        value: node.perms,
        resourceName: node.resourceName || name,
      })
    }
    if (Array.isArray(node.children) && node.children.length)
      flattenPages(node.children, type === 1 || type === 2 ? name : parentName, result)
  })
  return result
}

async function loadPageOptions() {
  try {
    const res = await request.get('/system/resource/tree')
    const list = Array.isArray(res) ? res : (Array.isArray(res?.data) ? res.data : [])
    const seen = new Set()
    pageOptions.value = flattenPages(list).filter((item) => {
      if (!item.value || seen.has(item.value))
        return false
      seen.add(item.value)
      return true
    })
  }
  catch (error) {
    console.error('加载列表选项失败', error)
  }
}

watch(activeTab, (tab) => {
  if (tab === 'scope' && !pageOptions.value.length)
    loadPageOptions()
}, { immediate: true })
</script>

<style scoped>
.data-permission-workbench {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  gap: 0;
}

.data-permission-workbench__header {
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  min-height: 56px;
  padding: 7px 12px;
  border: 1px solid var(--border-light);
  border-bottom: 0;
  border-radius: 6px 6px 0 0;
  background: color-mix(in srgb, var(--primary-color, #165dff) 4%, var(--bg-primary));
}

.data-permission-workbench__identity {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: 10px;
}

.data-permission-workbench__icon {
  display: grid;
  place-items: center;
  flex: 0 0 auto;
  width: 34px;
  height: 34px;
  border-radius: 7px;
  color: #fff;
  background: var(--primary-color, #165dff);
  font-size: 19px;
}

.data-permission-workbench__title {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--text-primary);
  font-size: 16px;
  font-weight: 600;
  line-height: 20px;
}

.data-permission-help {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: 0;
  color: var(--text-tertiary);
  font-size: 14px;
  line-height: 1;
  background: transparent;
  cursor: help;
}

.data-permission-help:hover {
  color: var(--primary-color);
}

.data-permission-workbench__desc {
  color: var(--text-tertiary);
  font-size: 12px;
}

.data-permission-tabs {
  display: flex;
  flex: 1 1 0;
  flex-direction: column;
  min-height: 0;
  min-width: 0;
  overflow: hidden;
  padding: 0 12px 12px;
  border: 1px solid var(--border-light);
  border-radius: 0 0 6px 6px;
  background: var(--bg-primary);
}

.data-permission-tabs :deep(.n-tabs-nav) {
  flex: none;
}

.data-permission-tabs :deep(.data-permission-pane) {
  display: flex;
  flex: 1 1 0;
  flex-direction: column;
  min-height: 0;
  min-width: 0;
  padding-top: 12px;
  overflow: hidden;
}

.data-permission-guide {
  max-width: 265px;
  margin: 0;
  padding-left: 18px;
  font-size: 13px;
}

.data-scope-page {
  flex: 1 1 0;
  min-height: 0;
}

.data-permission-tabs :deep(.n-tabs-tab-pad) {
  width: 28px;
}

.data-permission-tabs :deep(.n-tabs-tab) {
  padding: 0 6px;
  font-size: 15px;
  line-height: 22px;
}

.data-permission-tabs :deep(.n-tabs-tab__label) {
  font-size: 15px;
  font-weight: 500;
}

.data-permission-tab-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.data-permission-tab-icon {
  font-size: 16px;
}

.empty-text {
  color: var(--text-tertiary);
  font-size: 12px;
}

.permission-update-hint,
.technical-summary {
  color: var(--text-tertiary);
  font-size: 12px;
}

.technical-fields {
  display: grid;
  gap: 14px;
  padding-top: 4px;
}

.technical-intro {
  margin: 0;
  color: var(--text-tertiary);
  font-size: 12px;
  line-height: 18px;
}

.technical-field {
  display: grid;
  gap: 6px;
  min-width: 0;
  color: var(--text-secondary);
  font-size: 13px;
}

.technical-field-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.required-mark {
  color: var(--error-color);
}

:global(.dark) .data-scope-page :deep(.system-table-cell--interactive .system-table-cell__primary) {
  color: color-mix(in srgb, var(--primary-color) 65%, var(--text-primary));
}

@media (max-width: 640px) {
  .data-scope-page :deep(.ai-table-toolbar) {
    flex-wrap: wrap;
    gap: 8px;
  }

  .data-scope-page :deep(.ai-table-toolbar-left) {
    flex: 1 1 100%;
    min-width: 0;
  }

  .data-scope-page :deep(.ai-table-toolbar-right) {
    margin-left: auto;
  }

  .permission-update-hint {
    display: none;
  }

  .technical-field-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

.mapper-field {
  display: grid;
  gap: 8px;
  width: 100%;
  min-width: 0;
}

.mapper-field :deep(textarea) {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12px;
  line-height: 18px;
}

.mapper-field__hint {
  color: var(--text-tertiary);
  font-size: 12px;
  line-height: 18px;
}

.mapper-field__examples {
  display: grid;
  gap: 6px;
}

.mapper-example {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  width: 100%;
  min-width: 0;
  padding: 6px 8px;
  border: 1px solid var(--border-light);
  border-radius: 4px;
  background: var(--bg-primary);
  text-align: left;
  cursor: pointer;
}

.mapper-example:hover {
  border-color: var(--primary-color);
}

.mapper-example span {
  flex-shrink: 0;
  color: var(--text-secondary);
  font-size: 12px;
}

.mapper-example code {
  min-width: 0;
  overflow: hidden;
  color: var(--text-tertiary);
  font-size: 11px;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
