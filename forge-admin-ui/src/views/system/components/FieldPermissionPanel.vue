<script setup>
import { NAlert, NButton, NCheckbox, NDropdown, NEmpty, NInput, NSelect, NSkeleton, useDialog } from 'naive-ui'
import { computed, ref, watch } from 'vue'
import MasterDetailWorkspace from '@/components/common/MasterDetailWorkspace.vue'
import FieldMaskRuleEditor from './FieldMaskRuleEditor.vue'
import { fieldAccessOptions, INHERIT_LEVEL, MASKED_LEVEL } from './role-field-access-options'
import RoleFieldPermissionTable from './RoleFieldPermissionTable.vue'
import { useRoleFieldPermissions } from './useRoleFieldPermissions'

defineOptions({ name: 'FieldPermissionPanel' })

const props = defineProps({
  role: { type: Object, default: null },
  target: { type: Object, default: null },
})
const context = props.role && props.target ? computed(() => ({ role: props.role, target: props.target })) : null

const {
  canEdit,
  catalogLoading,
  catalogErrors,
  configuredCount,
  configuredOnly,
  changes,
  discardChanges,
  fields,
  fieldAccess,
  fieldsLoading,
  fieldsError,
  fieldQuery,
  filteredFields,
  filteredRoles,
  loadCatalog,
  loadFields,
  lastSavedAt,
  pageCode,
  pageOptions,
  roleQuery,
  save,
  saving,
  selectPage,
  selectRole,
  selectedPage,
  selectedRole,
  selectedRoleId,
  setAccess,
} = useRoleFieldPermissions(context)
const dialog = useDialog()
const selectedCodes = ref(new Set())
const maskFields = ref([])
const timeFormat = new Intl.DateTimeFormat('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false })
const batchOptions = fieldAccessOptions.map(({ value, label }) => ({ key: value, label }))
const selectable = computed(() => filteredFields.value.filter(field => !field.unavailable))
const selectedFields = computed(() => selectable.value.filter(field => selectedCodes.value.has(field.code)))
const canBatch = computed(() => canEdit.value && !saving.value && !fieldsLoading.value && selectedFields.value.length > 0)
const maskAccess = computed(() => maskFields.value.length === 1 ? fieldAccess(maskFields.value[0]) : null)
const savedMessage = computed(() => lastSavedAt.value ? `已保存于 ${timeFormat.format(lastSavedAt.value)}` : '')
const permissionStatus = computed(() => changes.value.size ? `${changes.value.size} 项修改待保存` : savedMessage.value || '设置仅应用于当前角色和页面')

watch([selectedRoleId, pageCode, fieldQuery, configuredOnly], clearSelection)

function clearSelection() {
  selectedCodes.value = new Set()
}

function selectField(code, checked) {
  const next = new Set(selectedCodes.value)
  if (checked)
    next.add(code)
  else
    next.delete(code)
  selectedCodes.value = next
}

function selectAll(checked) {
  selectedCodes.value = new Set(checked ? selectable.value.map(field => field.code) : [])
}

function setLevel(targets, level) {
  if (level === MASKED_LEVEL) {
    maskFields.value = targets
    return
  }
  setAccess(targets, level)
}

function applyMask(rule, pattern) {
  setAccess(maskFields.value, MASKED_LEVEL, rule, pattern)
  maskFields.value = []
}

function restoreDefaults() {
  dialog.warning({
    title: '恢复页面默认权限？',
    content: '将当前角色在此页面的字段设为沿用默认。保存后生效。',
    positiveText: '恢复默认',
    negativeText: '取消',
    onPositiveClick: () => setAccess(fields.value, INHERIT_LEVEL),
  })
}

function cancelDraft() {
  discardChanges()
  clearSelection()
}

async function saveDraft() {
  await save()
  if (!changes.value.size)
    clearSelection()
}

defineExpose({
  changeCount: computed(() => changes.value.size),
  save: () => save({ quiet: true }),
})
</script>

<template>
  <section class="field-permission-panel" aria-label="字段权限">
    <NAlert v-if="catalogErrors.length" type="warning">
      {{ catalogErrors.join('、') }}加载失败。
      <NButton text type="primary" :loading="catalogLoading" @click="loadCatalog">
        重试
      </NButton>
    </NAlert>
    <component
      :is="context ? 'div' : MasterDetailWorkspace"
      v-bind="context ? { class: 'field-permission-embedded' } : { class: 'field-permission-workspace', persistKey: 'system-field-permission', asideWidth: 260, minAsideWidth: 236 }"
    >
      <template v-if="!context" #aside>
        <section class="field-role-list" aria-label="角色列表">
          <header class="field-role-list__header">
            <h3>
              <span class="i-lucide:users-round" aria-hidden="true" />
              选择角色
              <small v-if="!catalogLoading" class="field-role-list__count">{{ filteredRoles.length }}</small>
            </h3>
            <NInput v-model:value="roleQuery" size="small" clearable placeholder="搜索角色名称或编码" aria-label="搜索角色">
              <template #prefix>
                <span class="i-lucide:search" aria-hidden="true" />
              </template>
            </NInput>
          </header>
          <div class="field-role-list__scroll" role="region" aria-label="可滚动的角色列表" tabindex="0">
            <template v-if="catalogLoading && !filteredRoles.length">
              <NSkeleton v-for="index in 5" :key="index" text :height="38" />
            </template>
            <NEmpty v-else-if="!filteredRoles.length" size="small" :description="roleQuery ? '没有匹配的角色' : '暂无可配置角色'" />
            <button
              v-for="availableRole in filteredRoles"
              :key="availableRole.id"
              type="button"
              class="field-role-list__item"
              :class="{ 'is-selected': selectedRoleId === availableRole.id }"
              :aria-pressed="selectedRoleId === availableRole.id"
              :disabled="saving"
              @click="selectRole(availableRole.id)"
            >
              <span class="field-role-list__icon i-lucide:users-round" aria-hidden="true" />
              <span class="field-role-list__name">
                <span>{{ availableRole.roleName || availableRole.roleKey }}</span>
                <small v-if="availableRole.roleKey && availableRole.roleKey !== availableRole.roleName">{{ availableRole.roleKey }}</small>
              </span>
              <span class="field-role-list__check i-lucide:check" aria-hidden="true" />
            </button>
          </div>
        </section>
      </template>

      <section class="field-editor" aria-label="角色字段设置">
        <header v-if="!context" class="field-editor__header">
          <span class="field-editor__role-icon" aria-hidden="true"><span class="i-lucide:users-round" /></span>
          <div class="field-editor__identity">
            <div class="field-editor__title">
              <h3>{{ selectedRole?.roleName || selectedRole?.roleKey || '角色字段权限' }}</h3>
              <span v-if="selectedRole" class="field-editor__role-code" :title="selectedRole.id">{{ selectedRole.roleKey || selectedRole.id }}</span>
            </div>
            <span class="field-editor__caption">按页面设置角色可查看或修改的字段</span>
          </div>
          <span v-if="selectedPage && fields.length && !canEdit" class="field-editor__readonly">只读模式</span>
        </header>

        <div v-if="selectedRole" class="field-editor__toolbar">
          <label v-if="!context" class="field-editor__page">
            <span>适用页面</span>
            <NSelect
              :value="pageCode"
              :options="pageOptions"
              :loading="catalogLoading"
              :disabled="saving"
              filterable
              size="small"
              placeholder="选择页面"
              aria-label="适用页面"
              @update:value="selectPage"
            />
          </label>
          <template v-if="selectedPage && fields.length">
            <NInput
              v-model:value="fieldQuery"
              class="field-editor__search"
              size="small"
              clearable
              placeholder="搜索字段名称或编码"
              aria-label="搜索字段"
            >
              <template #prefix>
                <span class="i-lucide:search" aria-hidden="true" />
              </template>
            </NInput>
            <NCheckbox v-model:checked="configuredOnly">
              只看已设置（{{ configuredCount }}）
            </NCheckbox>
            <NDropdown v-if="canEdit" trigger="click" :options="batchOptions" @select="level => setLevel(selectedFields, level)">
              <NButton size="small" :disabled="!canBatch">
                <template #icon>
                  <span class="i-lucide:layers-3" aria-hidden="true" />
                </template>
                批量设置
                <span class="field-editor__chevron i-lucide:chevron-down" aria-hidden="true" />
              </NButton>
            </NDropdown>
          </template>
          <slot v-if="!context && selectedPage" name="toolbar-end" :role="selectedRole" :object-code="pageCode" :dirty="changes.size > 0" />
        </div>

        <div class="field-editor__body" role="region" aria-label="可滚动的字段列表" :aria-busy="fieldsLoading" tabindex="0">
          <div v-if="fieldsLoading" class="field-editor__loading">
            <NSkeleton v-for="index in 5" :key="index" text :height="40" />
          </div>
          <div v-else-if="fieldsError" class="field-editor__empty">
            <NEmpty :description="fieldsError">
              <template #extra>
                <NButton size="small" @click="loadFields">
                  重新加载
                </NButton>
              </template>
            </NEmpty>
          </div>
          <div v-else-if="!filteredFields.length" class="field-editor__empty">
            <NEmpty :description="!selectedRole ? '先选择一个角色' : !selectedPage ? '选择要配置的页面' : fields.length ? '没有匹配的字段' : '此页面暂无可配置字段'" />
          </div>
          <RoleFieldPermissionTable
            v-else
            :fields="filteredFields"
            :field-access="fieldAccess"
            :selected-codes="selectedCodes"
            :can-edit="canEdit"
            :saving="saving"
            @select="selectField"
            @select-all="selectAll"
            @change-level="(field, level) => setLevel([field], level)"
            @edit-mask="field => setLevel([field], MASKED_LEVEL)"
          />
        </div>

        <div v-if="canEdit && fields.length" class="field-editor__batch">
          <span class="field-editor__selection" aria-live="polite">已选择 {{ selectedFields.length }} 项</span>
          <div class="field-editor__batch-actions" aria-label="批量设置权限">
            <NButton size="small" :disabled="!canBatch" @click="setLevel(selectedFields, 'READ_ONLY')">
              <template #icon>
                <span class="i-lucide:eye" aria-hidden="true" />
              </template>
              仅查看
            </NButton>
            <NButton size="small" :disabled="!canBatch" @click="setLevel(selectedFields, 'EDITABLE')">
              <template #icon>
                <span class="i-lucide:pencil" aria-hidden="true" />
              </template>
              可编辑
            </NButton>
            <NButton size="small" :disabled="!canBatch" @click="setLevel(selectedFields, 'HIDDEN')">
              <template #icon>
                <span class="i-lucide:eye-off" aria-hidden="true" />
              </template>
              隐藏
            </NButton>
          </div>
          <NButton text size="small" class="field-editor__restore" :disabled="saving || !configuredCount" @click="restoreDefaults">
            <template #icon>
              <span class="i-lucide:rotate-ccw" aria-hidden="true" />
            </template>
            恢复页面默认
          </NButton>
        </div>
      </section>
    </component>

    <footer v-if="!context && selectedPage && canEdit" class="field-permission-panel__footer">
      <span class="field-permission-panel__status" role="status">
        <span v-if="savedMessage && !changes.size" class="field-permission-panel__saved i-lucide:circle-check" aria-hidden="true" />
        {{ permissionStatus }}
      </span>
      <div class="field-permission-panel__actions">
        <NButton :disabled="saving || !changes.size" @click="cancelDraft">
          取消
        </NButton>
        <NButton type="primary" :disabled="!changes.size || fieldsLoading || !!fieldsError" :loading="saving" @click="saveDraft">
          <template #icon>
            <span class="i-lucide:check" aria-hidden="true" />
          </template>
          保存配置
        </NButton>
      </div>
    </footer>

    <FieldMaskRuleEditor
      v-if="maskFields.length"
      :targets="maskFields"
      :access="maskAccess"
      @close="maskFields = []"
      @confirm="applyMask"
    />
  </section>
</template>

<style scoped src="./field-permission-panel.css" />
