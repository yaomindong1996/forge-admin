<script setup>
import { NButton, NDropdown } from 'naive-ui'
import { computed, h, ref } from 'vue'
import { ROLE_DATA_SCOPE, roleDataScopeBindingHint, roleDataScopeIcon, roleDataScopeLabel, roleDataScopeOptionLabel } from '../role-data-scope'
import RoleCustomOrganizations from './RoleCustomOrganizations.vue'

const props = defineProps({
  value: { type: [Number, String], default: null },
  options: { type: Array, required: true },
  labels: { type: Array, required: true },
  editable: { type: Boolean, default: true },
  loading: { type: Boolean, default: false },
  organizationSettings: { type: Object, default: null },
})
const emit = defineEmits(['select', 'applyOrganizations'])
const organizations = ref(null)
const label = computed(() => roleDataScopeLabel(props.value, props.labels))
const dropdownOptions = computed(() => props.options.map(option => ({
  key: Number(option.value),
  label: roleDataScopeOptionLabel(option.label, option.value),
  icon: () => h('i', { class: roleDataScopeIcon(option.value), 'aria-hidden': 'true' }),
})))

function select(value) {
  if (value === ROLE_DATA_SCOPE.CUSTOM && organizations.value && !props.organizationSettings?.customOrgIds?.length)
    organizations.value.open(true)
  else
    emit('select', value)
}
</script>

<template>
  <NDropdown
    v-if="editable"
    trigger="click"
    placement="bottom-end"
    :options="dropdownOptions"
    :disabled="loading"
    @select="select"
  >
    <NButton
      size="small"
      class="default-scope-button"
      :disabled="loading"
      :title="roleDataScopeBindingHint(value) || '页面覆盖优先于角色默认'"
      aria-label="角色默认数据范围"
    >
      <template #icon>
        <i :class="roleDataScopeIcon(value)" aria-hidden="true" />
      </template>
      角色默认：<strong>{{ label }}</strong>
      <i class="scope-control-icon i-material-symbols:keyboard-arrow-down" aria-hidden="true" />
    </NButton>
  </NDropdown>
  <span v-else class="default-scope-button is-readonly" title="在角色授权中编辑默认数据范围">
    <i :class="roleDataScopeIcon(value)" aria-hidden="true" />
    <span>角色默认：<strong>{{ label }}</strong></span>
    <i class="scope-control-icon i-material-symbols:lock-outline" aria-hidden="true" />
  </span>
  <RoleCustomOrganizations
    v-if="editable && organizationSettings?.organizations"
    ref="organizations"
    :organizations="organizationSettings.organizations"
    :selection="organizationSettings.customOrgIds"
    :legacy="organizationSettings.legacyCustomOrgs"
    :disabled="loading"
    @apply="(ids, asDefault) => emit('applyOrganizations', ids, asDefault)"
  />
</template>

<style scoped>
.default-scope-button.is-readonly {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 8px;
  border: 1px solid var(--border-light);
  border-radius: 6px;
  color: var(--text-secondary);
  font-size: 12px;
}

.default-scope-button strong {
  color: var(--text-primary);
  font-weight: 600;
}

.scope-control-icon {
  margin-inline-start: 4px;
  color: var(--text-tertiary);
  font-size: 14px;
}

@media (max-width: 640px) {
  .default-scope-button.is-readonly {
    width: 100%;
  }
}
</style>
