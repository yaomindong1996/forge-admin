<script setup>
import { NButton, NCheckbox, NSelect, NTooltip } from 'naive-ui'
import { computed, h } from 'vue'
import { fieldAccessOptions, INHERIT_LEVEL, MASKED_LEVEL, maskRuleOptions } from './role-field-access-options'

const props = defineProps({
  fields: { type: Array, required: true },
  fieldAccess: { type: Function, required: true },
  selectedCodes: { type: Set, required: true },
  canEdit: { type: Boolean, default: false },
  saving: { type: Boolean, default: false },
})
const emit = defineEmits(['select', 'selectAll', 'changeLevel', 'editMask'])

const fieldTypes = Object.fromEntries([
  [['input', 'textarea', 'text', 'varchar', 'string'], ['文本', 'i-lucide:type']],
  [['number', 'money', 'integer', 'bigint', 'decimal'], ['数值', 'i-lucide:hash']],
  [['date', 'datetime', 'time'], ['日期', 'i-lucide:calendar-days']],
  [['phone'], ['电话', 'i-lucide:phone']],
  [['email'], ['邮箱', 'i-lucide:mail']],
  [['reference', 'userSelect', 'deptSelect'], ['关联字段', 'i-lucide:link-2']],
  [['select', 'radio', 'checkbox', 'switch', 'treeSelect'], ['选择项', 'i-lucide:list-checks']],
  [['file', 'upload', 'image'], ['附件', 'i-lucide:paperclip']],
].flatMap(([types, display]) => types.map(type => [type, display])))

const selectable = computed(() => props.fields.filter(field => !field.unavailable))
const selectedCount = computed(() => selectable.value.filter(field => props.selectedCodes.has(field.code)).length)
const allSelected = computed(() => !!selectable.value.length && selectedCount.value === selectable.value.length)

function optionsFor(field) {
  return fieldAccessOptions.map(option => ({
    ...option,
    label: option.value === INHERIT_LEVEL ? `沿用默认（${field.inherited}）` : option.label,
    disabled: field.unavailable && option.value !== INHERIT_LEVEL,
  }))
}

function renderOption(option) {
  return h('span', { class: 'inline-flex items-center gap-1.5' }, [
    h('span', { 'class': [option.icon, 'text-[var(--primary-color)]', 'shrink-0'], 'aria-hidden': 'true' }),
    h('span', option.label),
  ])
}

function maskLabel(field) {
  const rule = props.fieldAccess(field).maskRule
  return rule ? maskRuleOptions.find(option => option.value === rule)?.label : '沿用默认规则'
}
</script>

<template>
  <table class="field-permission-table" aria-label="字段权限设置">
    <colgroup>
      <col v-if="canEdit" class="field-permission-table__select-col">
      <col class="field-permission-table__name-col">
      <col class="field-permission-table__code-col">
      <col>
    </colgroup>
    <thead>
      <tr>
        <th v-if="canEdit" scope="col" class="field-permission-table__check">
          <NCheckbox
            :checked="allSelected"
            :indeterminate="selectedCount > 0 && !allSelected"
            :disabled="saving || !selectable.length"
            aria-label="选择当前筛选的所有字段"
            @update:checked="value => emit('selectAll', value)"
          />
        </th>
        <th scope="col">
          字段
        </th>
        <th scope="col" class="field-permission-table__code">
          字段编码
        </th>
        <th scope="col">
          <span class="field-permission-table__heading">
            当前角色权限
            <NTooltip>
              <template #trigger>
                <button type="button" class="field-permission-table__help" aria-label="多角色合并规则">
                  <span class="i-lucide:circle-help" aria-hidden="true" />
                </button>
              </template>
              多个角色明确设置同一字段时，按最严格的一项生效。脱敏规则不同时显示整段星号。
            </NTooltip>
          </span>
        </th>
      </tr>
    </thead>
    <tbody>
      <tr v-for="field in fields" :key="field.code" :class="{ 'is-selected': selectedCodes.has(field.code) }">
        <td v-if="canEdit" class="field-permission-table__check">
          <NCheckbox
            :checked="selectedCodes.has(field.code)"
            :disabled="saving || !!field.unavailable"
            :aria-label="`选择${field.label}`"
            @update:checked="value => emit('select', field.code, value)"
          />
        </td>
        <th scope="row">
          <span class="field-permission-table__name">
            <span class="field-permission-table__field-icon" :class="[fieldTypes[field.type]?.[1] || 'i-lucide:align-left']" aria-hidden="true" />
            <span>{{ field.label }}</span>
            <small v-if="field.required" class="field-permission-table__badge is-required">必填</small>
            <small v-if="fieldTypes[field.type]" class="field-permission-table__badge">{{ fieldTypes[field.type][0] }}</small>
          </span>
          <small class="field-permission-table__mobile-code">{{ field.code }}</small>
        </th>
        <td class="field-permission-table__code">
          <code>{{ field.code }}</code>
        </td>
        <td>
          <div class="field-permission-table__control">
            <NSelect
              size="small"
              :value="fieldAccess(field).level"
              :options="optionsFor(field)"
              :render-label="renderOption"
              :disabled="saving || !canEdit"
              :aria-label="`${field.label}的权限`"
              @update:value="level => emit('changeLevel', field, level)"
            />
            <NButton
              v-if="fieldAccess(field).level === MASKED_LEVEL && !field.unavailable"
              class="field-permission-table__mask-button"
              text
              size="small"
              :disabled="saving || !canEdit"
              :aria-label="`${field.label}的脱敏规则`"
              @click="emit('editMask', field)"
            >
              {{ maskLabel(field) }}
            </NButton>
            <small v-if="field.unavailable" class="field-permission-table__stale">字段已下线</small>
          </div>
        </td>
      </tr>
    </tbody>
  </table>
</template>

<style scoped src="./role-field-permission-table.css" />
