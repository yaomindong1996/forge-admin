<script setup>
import { NButton } from 'naive-ui'
import { computed } from 'vue'
import { isLegacyTenantScope, resolvePageDataScopeOptions, ROLE_DATA_SCOPE, roleDataScopeIcon, roleDataScopeLabel } from '../role-data-scope'

const props = defineProps({
  page: { type: Object, required: true },
  options: { type: Array, required: true },
  labels: { type: Array, required: true },
  defaultScope: { type: [Number, String], default: null },
  customOrganizationsConfigured: { type: Boolean, default: false },
})
const emit = defineEmits(['select', 'configure'])
const configuredScope = computed(() => props.page.dataScopeModule?.dataScope ?? null)
const effectiveScope = computed(() => configuredScope.value ?? props.defaultScope)
const currentLabel = computed(() => roleDataScopeLabel(effectiveScope.value, props.labels))
const pageOptions = computed(() => resolvePageDataScopeOptions(props.options, props.page.dataScopeModule, props.labels))
const scopeOptions = computed(() => {
  const options = [
    { value: null, label: `继承角色默认（${roleDataScopeLabel(props.defaultScope, props.labels)}）` },
    ...pageOptions.value
      .filter(option => Number(option.value) !== ROLE_DATA_SCOPE.CUSTOM || props.customOrganizationsConfigured)
      .map(option => ({ value: Number(option.value), label: `覆盖为${option.label}` })),
  ]
  const configured = configuredScope.value
  if (configured != null && !options.some(option => Number(option.value) === Number(configured))) {
    options.push({
      value: Number(configured),
      label: `覆盖为${roleDataScopeLabel(configured, props.labels)}（当前配置未接入）`,
    })
  }
  return options
})
const flowRelated = computed(() => props.page.dataScopeModule?.flowRelatedVisible
  && ![ROLE_DATA_SCOPE.ALL, ROLE_DATA_SCOPE.TENANT, ROLE_DATA_SCOPE.LEGACY_TENANT].includes(Number(effectiveScope.value)))

function isSelected(value) {
  return value == null ? configuredScope.value == null : Number(configuredScope.value) === value
}
</script>

<template>
  <section class="data-scope-panel" aria-label="数据权限范围">
    <div class="scope-heading">
      <i class="i-lucide:database" aria-hidden="true" />
      <strong>可见记录</strong>
      <small v-if="page.dataScopeModule">页面覆盖优先于角色默认</small>
    </div>

    <div v-if="page.dataScopeModule" class="scope-current" aria-live="polite">
      <span>{{ configuredScope == null ? '继承角色默认' : '页面覆盖' }}</span>
      <strong>{{ currentLabel }}</strong>
    </div>
    <div v-if="page.dataScopeModule" class="scope-options" aria-label="页面数据范围">
      <button
        v-for="option in scopeOptions"
        :key="option.value ?? 'inherit'"
        type="button"
        class="scope-option"
        :aria-pressed="isSelected(option.value)"
        @click="emit('select', option.value)"
      >
        <i :class="roleDataScopeIcon(option.value)" aria-hidden="true" />
        {{ option.label }}
      </button>
    </div>
    <p v-if="isLegacyTenantScope(configuredScope)" class="scope-note">
      换用标准本租户范围后，多角色成员的可见记录可能变化。
    </p>
    <p v-if="flowRelated" class="scope-note">
      还可查看本人发起、审批或被抄送的单据。经手记录可见，待办在流程工作台处理。
    </p>
    <p v-else-if="page.dataScopeModule && Number(effectiveScope) === ROLE_DATA_SCOPE.REGION" class="scope-note">
      优先使用账号当前工作组织的区划，组织未设置时使用账号区划。具体匹配范围由此页面的接入规则决定。
    </p>

    <div v-if="!page.dataScopeModule" class="scope-unavailable">
      <span>{{ page.dataScopeUnavailableText || '当前页面待接入数据范围' }}</span>
      <NButton v-if="page.auxActionLabel" text type="primary" size="small" @click="emit('configure')">
        {{ page.auxActionLabel }}
      </NButton>
    </div>
  </section>
</template>

<style scoped>
.data-scope-panel {
  min-width: 0;
  padding: 16px;
}

.scope-heading {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}

.scope-heading > i {
  color: var(--primary-color);
  font-size: 16px;
}

.scope-heading > small,
.scope-note {
  color: var(--text-secondary);
  font-size: 12px;
}

.scope-current {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 4px 8px;
  margin-bottom: 10px;
  color: var(--text-secondary);
  font-size: 12px;
}

.scope-current strong {
  color: var(--text-primary);
  font-weight: 600;
}

.scope-options {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 180px), 1fr));
  gap: 8px;
}

.scope-option {
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 38px;
  padding: 8px 10px;
  border: 1px solid var(--border-light);
  border-radius: 6px;
  background: var(--bg-primary);
  color: var(--text-secondary);
  cursor: pointer;
  text-align: left;
}

.scope-option:hover,
.scope-option[aria-pressed='true'] {
  border-color: var(--primary-color);
  color: var(--primary-color);
}

.scope-option[aria-pressed='true'] {
  background: color-mix(in srgb, var(--primary-color) 8%, var(--bg-primary));
  font-weight: 600;
}

.scope-note {
  margin: 12px 0 0;
  line-height: 1.5;
}

.scope-unavailable {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px;
  border: 1px dashed var(--border-light);
  border-radius: 6px;
  color: var(--text-secondary);
}
</style>
