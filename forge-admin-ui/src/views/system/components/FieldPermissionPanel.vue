<script setup>
import { NAlert, NButton, NCheckbox, NEmpty, NInput, NSelect, NSkeleton, NTooltip } from 'naive-ui'
import MasterDetailWorkspace from '@/components/common/MasterDetailWorkspace.vue'
import { fieldAccessOptions, useRoleFieldPermissions } from './useRoleFieldPermissions'

defineOptions({ name: 'FieldPermissionPanel' })

const {
  canEdit,
  catalogLoading,
  catalogErrors,
  configuredOnly,
  changes,
  fields,
  fieldAccess,
  fieldsLoading,
  fieldsError,
  fieldQuery,
  filteredFields,
  filteredRoles,
  loadCatalog,
  loadFields,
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
  setLevel,
} = useRoleFieldPermissions()

const unavailableFieldOptions = fieldAccessOptions.map(option => ({
  ...option,
  disabled: option.value !== 'INHERIT',
}))
</script>

<template>
  <section class="field-permission-panel" aria-label="字段权限">
    <NAlert v-if="catalogErrors.length" type="warning" class="field-permission-panel__notice">
      {{ catalogErrors.join('、') }}加载失败。
      <NButton text type="primary" :loading="catalogLoading" @click="loadCatalog">
        重试
      </NButton>
    </NAlert>
    <MasterDetailWorkspace class="field-permission-workspace" persist-key="system-field-permission" :aside-width="260">
      <template #aside>
        <section class="field-role-list" aria-label="角色列表">
          <div class="field-role-list__header">
            <h3>选择角色</h3>
            <NInput v-model:value="roleQuery" size="small" clearable placeholder="搜索角色" aria-label="搜索角色">
              <template #prefix>
                <span class="i-lucide:search" aria-hidden="true" />
              </template>
            </NInput>
          </div>
          <div class="field-role-list__scroll">
            <template v-if="catalogLoading && !filteredRoles.length">
              <NSkeleton v-for="index in 5" :key="index" text :height="34" />
            </template>
            <NEmpty v-else-if="!filteredRoles.length" size="small" :description="roleQuery ? '没有匹配的角色' : '暂无可配置角色'" />
            <button
              v-for="role in filteredRoles"
              :key="role.id"
              type="button"
              class="field-role-list__item"
              :class="{ 'is-selected': selectedRoleId === role.id }"
              :aria-pressed="selectedRoleId === role.id"
              :disabled="saving"
              @click="selectRole(role.id)"
            >
              <span class="field-role-list__icon i-lucide:users-round" aria-hidden="true" />
              <span class="field-role-list__name">
                <span>{{ role.roleName || role.roleKey }}</span>
                <small v-if="role.roleKey && role.roleKey !== role.roleName">{{ role.roleKey }}</small>
              </span>
              <span class="field-role-list__check i-lucide:check" aria-hidden="true" />
            </button>
          </div>
        </section>
      </template>

      <section class="field-editor" aria-label="角色字段设置">
        <header class="field-editor__header">
          <div class="field-editor__heading">
            <h3>{{ selectedRole?.roleName || selectedRole?.roleKey || '角色字段权限' }}</h3>
            <span v-if="selectedRole">按页面设置此角色可查看或修改的字段</span>
          </div>
          <div v-if="selectedPage && canEdit" class="field-editor__actions">
            <span v-if="changes.size" class="field-editor__pending" role="status">{{ changes.size }} 项未保存</span>
            <NButton
              type="primary"
              size="small"
              :disabled="!changes.size || fieldsLoading || !!fieldsError"
              :loading="saving"
              @click="save"
            >
              保存权限
            </NButton>
          </div>
          <span v-else-if="selectedPage && fields.length" class="field-editor__pending">只读模式</span>
        </header>

        <div v-if="selectedRole" class="field-editor__toolbar">
          <label class="field-editor__page">
            <span>适用页面</span>
            <NSelect
              :value="pageCode"
              :options="pageOptions"
              :loading="catalogLoading"
              :disabled="saving"
              filterable
              size="small"
              placeholder="选择已接入的页面"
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
              placeholder="搜索字段"
              aria-label="搜索字段"
            />
            <NCheckbox v-model:checked="configuredOnly">
              只看已设置
            </NCheckbox>
          </template>
        </div>

        <div class="field-editor__body" :aria-busy="fieldsLoading">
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
            <NEmpty
              :description="!selectedRole ? '先选择一个角色' : !selectedPage ? '选择要设置字段权限的页面' : fields.length ? '没有匹配的字段' : '此页面暂无可配置字段'"
            />
          </div>
          <table v-else class="field-editor__table">
            <thead>
              <tr>
                <th scope="col">
                  字段
                </th>
                <th scope="col">
                  <span class="field-editor__column-label">
                    当前角色权限
                    <NTooltip>
                      <template #trigger>
                        <button type="button" class="field-editor__help" aria-label="权限合并规则">
                          <span class="i-lucide:circle-help" aria-hidden="true" />
                        </button>
                      </template>
                      多个角色明确设置同一字段时，按最严格的一项生效。
                    </NTooltip>
                  </span>
                </th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="field in filteredFields" :key="field.code">
                <th scope="row">
                  <span class="field-editor__field-name">{{ field.label }}</span>
                  <small v-if="field.code !== field.label">{{ field.code }}</small>
                </th>
                <td>
                  <div class="field-editor__level">
                    <NSelect
                      size="small"
                      :value="fieldAccess(field)"
                      :options="field.unavailable ? unavailableFieldOptions : fieldAccessOptions"
                      :disabled="saving || !canEdit"
                      :aria-label="`${field.label}的权限`"
                      @update:value="level => setLevel(field, level)"
                    />
                    <small v-if="field.unavailable">字段已下线，可清除原规则</small>
                    <small v-else-if="fieldAccess(field) === 'INHERIT'">{{ field.inherited }}</small>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <footer v-if="selectedPage && fields.length" class="field-editor__footer">
          脱敏只显示掩码。隐藏字段不返回值。权限在保存后生效。
        </footer>
      </section>
    </MasterDetailWorkspace>
  </section>
</template>

<style scoped>
.field-permission-panel {
  display: flex;
  flex: 1 1 auto;
  flex-direction: column;
  min-height: 0;
  min-width: 0;
}

.field-permission-panel__notice {
  margin-bottom: 8px;
}

.field-permission-workspace {
  flex: 1 1 auto;
  min-height: 0;
}

.field-role-list,
.field-editor {
  display: flex;
  flex: 1 1 auto;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  min-width: 0;
}

.field-role-list__header,
.field-editor__header {
  padding: 12px 14px;
  border-bottom: 1px solid var(--border-light);
}

.field-role-list h3,
.field-editor h3 {
  margin: 0;
  color: var(--text-primary);
  font-size: 14px;
  font-weight: 600;
}

.field-role-list__header h3 {
  margin-bottom: 8px;
}

.field-role-list__scroll,
.field-editor__body {
  flex: 1 1 auto;
  min-height: 0;
  overflow: auto;
  scrollbar-gutter: stable;
}

.field-role-list__scroll {
  padding: 6px;
}

.field-role-list__scroll :deep(.n-empty) {
  padding: 16px 4px;
}

.field-role-list__item {
  display: grid;
  grid-template-columns: 16px minmax(0, 1fr) 14px;
  gap: 8px;
  align-items: center;
  width: 100%;
  padding: 8px;
  border: 1px solid transparent;
  border-radius: 6px;
  background: transparent;
  color: var(--text-primary);
  text-align: left;
  cursor: pointer;
}

.field-role-list__item:hover {
  background: var(--bg-secondary);
}

.field-role-list__item:focus-visible,
.field-editor__help:focus-visible {
  outline: 2px solid var(--primary-color);
  outline-offset: -2px;
}

.field-role-list__item.is-selected {
  color: var(--primary-color);
  border-color: color-mix(in srgb, var(--primary-color), transparent 80%);
  background: color-mix(in srgb, var(--primary-color), transparent 94%);
}

.field-role-list__item:disabled {
  cursor: wait;
}

.field-role-list__name {
  display: grid;
  min-width: 0;
  font-size: 13px;
  font-weight: 500;
}

.field-role-list__name span,
.field-role-list__name small {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.field-role-list__name small,
.field-editor small,
.field-editor__heading > span,
.field-editor__footer {
  color: var(--text-tertiary);
  font-size: 12px;
  font-weight: 400;
}

.field-role-list__check {
  visibility: hidden;
}

.is-selected .field-role-list__check {
  visibility: visible;
}

.field-editor__header,
.field-editor__actions,
.field-editor__toolbar,
.field-editor__page,
.field-editor__column-label {
  display: flex;
  align-items: center;
  gap: 8px;
}

.field-editor__header {
  min-height: 56px;
  justify-content: space-between;
}

.field-editor__heading {
  display: grid;
  gap: 2px;
}

.field-editor__pending {
  font-size: 12px;
  color: var(--text-secondary);
  white-space: nowrap;
}

.field-editor__toolbar {
  flex-wrap: wrap;
  padding: 8px 14px;
  border-bottom: 1px solid var(--border-light);
}

.field-editor__page {
  flex: 1 1 300px;
  max-width: 420px;
  min-width: 0;
}

.field-editor__page > span {
  flex: none;
  color: var(--text-secondary);
  font-size: 13px;
}

.field-editor__search {
  width: 140px;
}

.field-editor__loading,
.field-editor__empty {
  padding: 24px 14px;
}

.field-editor__empty {
  display: grid;
  place-items: center;
  min-height: 160px;
}

.field-editor__table {
  width: 100%;
  table-layout: fixed;
  border-spacing: 0;
  text-align: left;
  color: var(--text-primary);
  font-size: 13px;
}

.field-editor__table th,
.field-editor__table td {
  padding: 8px 14px;
  border-bottom: 1px solid var(--border-light);
}

.field-editor__table thead th {
  position: sticky;
  top: 0;
  z-index: 1;
  color: var(--text-secondary);
  background: var(--bg-secondary);
  font-weight: 500;
}

.field-editor__table tbody th {
  font-weight: 500;
  overflow-wrap: anywhere;
}

.field-editor__table tbody th small,
.field-editor__level small {
  display: block;
  margin-top: 2px;
}

.field-editor__field-name {
  display: block;
}

.field-editor__help {
  display: grid;
  place-items: center;
  padding: 2px;
  border: 0;
  border-radius: 4px;
  background: transparent;
  color: var(--text-tertiary);
  cursor: help;
}

.field-editor__level {
  width: min(100%, 154px);
  min-width: 0;
}

.field-editor__footer {
  padding: 8px 14px;
  border-top: 1px solid var(--border-light);
}
</style>
