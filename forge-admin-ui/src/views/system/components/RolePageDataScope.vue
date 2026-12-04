<script setup>
import { NButton } from 'naive-ui'

defineProps({
  page: { type: Object, required: true },
  options: { type: Array, required: true },
  selected: { type: Function, required: true },
  icon: { type: Function, required: true },
  flowRelated: { type: Boolean, default: false },
})
const emit = defineEmits(['select', 'configure'])
</script>

<template>
  <section class="data-scope-panel" aria-label="数据权限范围">
    <div class="scope-heading">
      <i class="i-lucide:database" aria-hidden="true" />
      <strong>可见记录</strong>
      <small>设置角色在此页面能查看哪些记录</small>
    </div>

    <div v-if="page.dataScopeModule" class="scope-options" aria-label="页面数据范围">
      <button
        v-for="option in options"
        :key="option.value"
        type="button"
        class="scope-option"
        :aria-pressed="selected(page.dataScopeModule, option.value)"
        @click="emit('select', option.value)"
      >
        <i :class="icon(option.value)" aria-hidden="true" />
        {{ option.label }}
      </button>
    </div>
    <p v-if="flowRelated" class="scope-note">
      还可查看本人发起、审批或被抄送的单据。经手记录可见，待办在流程工作台处理。
    </p>
    <p v-else-if="page.dataScopeModule && Number(page.dataScopeModule.effectiveDataScope) === 7" class="scope-note">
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
