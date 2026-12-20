<template>
  <div class="runtime-rules-editor">
    <div class="runtime-rules-head">
      <div>
        <strong>{{ title }}</strong>
        <span>设置在什么条件下显示、隐藏或锁定这个组件。多条件可选「且 / 或」，并可对整组结果取反。</span>
      </div>
      <n-button size="tiny" type="primary" secondary @click="addRule">
        添加规则
      </n-button>
    </div>

    <div v-if="!localRules.length" class="runtime-rules-empty">
      暂无规则。常见用法：两个字段都等于某值时才显示（条件关系选「且」，添加两个条件）；需要「非」时打开结果取反；或状态为“已支付”时金额只读。
    </div>

    <div v-for="(rule, index) in localRules" :key="rule.id || index" class="runtime-rule-card">
      <div class="runtime-rule-card-head">
        <n-switch
          size="small"
          :value="rule.enabled !== false"
          @update:value="patchRule(index, { enabled: $event })"
        />
        <strong>规则 {{ index + 1 }}</strong>
        <n-button size="tiny" quaternary type="error" @click="removeRule(index)">
          删除
        </n-button>
      </div>

      <label>
        <span>这条规则控制什么</span>
        <n-select
          :value="effectKind(rule)"
          :options="effectKindOptions"
          size="small"
          @update:value="patchRuleEffectKind(index, $event)"
        />
      </label>

      <div class="runtime-rule-conditions-head">
        <label>
          <span>条件关系</span>
          <n-select
            :value="rule.mode === 'any' ? 'any' : 'all'"
            :options="conditionModeOptions"
            size="small"
            @update:value="patchRule(index, { mode: $event === 'any' ? 'any' : 'all' })"
          />
        </label>
        <label class="runtime-rule-negate">
          <span>结果取反（非）</span>
          <n-switch
            size="small"
            :value="rule.negate === true"
            @update:value="patchRule(index, { negate: $event || false })"
          />
        </label>
        <n-button size="tiny" secondary @click="addCondition(index)">
          添加条件
        </n-button>
      </div>

      <div
        v-for="(condition, conditionIndex) in ruleConditions(rule)"
        :key="`${rule.id || index}_${conditionIndex}`"
        class="runtime-rule-grid runtime-rule-condition"
      >
        <label>
          <span>看哪里的数据</span>
          <n-select
            :value="condition.source || 'formData'"
            :options="sourceOptions"
            size="small"
            @update:value="patchCondition(index, conditionIndex, { source: $event || 'formData', field: '' })"
          />
        </label>
        <label>
          <span>{{ sourceFieldLabel(condition.source) }}</span>
          <n-select
            v-if="!isFreePathSource(condition.source)"
            :value="condition.field || ''"
            :options="fieldOptions"
            size="small"
            filterable
            clearable
            placeholder="选择字段"
            @update:value="patchCondition(index, conditionIndex, { field: $event || '' })"
          />
          <n-input
            v-else
            :value="condition.field || ''"
            size="small"
            placeholder="例如 id、recordId、status"
            @update:value="patchCondition(index, conditionIndex, { field: $event || '' })"
          />
        </label>
        <label>
          <span>当条件</span>
          <n-select
            :value="condition.operator || 'eq'"
            :options="operatorOptions"
            size="small"
            @update:value="patchCondition(index, conditionIndex, { operator: $event || 'eq' })"
          />
        </label>
        <label v-if="!['empty', 'notEmpty'].includes(condition.operator)" class="runtime-rule-wide">
          <span>值</span>
          <n-input
            :value="condition.value ?? ''"
            size="small"
            placeholder="例如 PAID、1、已完成"
            @update:value="patchCondition(index, conditionIndex, { value: $event })"
          />
        </label>
        <div v-if="ruleConditions(rule).length > 1" class="runtime-rule-condition-actions">
          <n-button size="tiny" quaternary type="error" @click="removeCondition(index, conditionIndex)">
            删除此条件
          </n-button>
        </div>
      </div>

      <div v-if="effectKind(rule) === 'visibility'" class="runtime-rule-grid">
        <label>
          <span>满足时</span>
          <n-select
            size="small"
            :value="effectMode(rule)"
            :options="effectOptions"
            @update:value="patchRuleEffectMode(index, $event)"
          />
        </label>
      </div>
      <div v-else-if="['readonly', 'disabled', 'required'].includes(effectKind(rule))" class="runtime-rule-effect-line">
        <label>
          <span>{{ effectKindLabel(effectKind(rule)) }}</span>
          <n-switch
            size="small"
            :value="rule.effect?.[effectKind(rule)] === true"
            @update:value="patchRuleEffect(index, { [effectKind(rule)]: $event })"
          />
        </label>
        <small>{{ effectKindHint(effectKind(rule)) }}</small>
      </div>
      <div v-else-if="effectKind(rule) === 'textColor'" class="runtime-rule-grid">
        <label>
          <span>满足时文字颜色</span>
          <n-color-picker
            :value="rule.effect?.textColor || ''"
            size="small"
            :show-alpha="false"
            @update:value="patchRuleEffect(index, { textColor: $event || '' })"
          />
        </label>
      </div>

      <details class="runtime-rule-advanced">
        <summary>高级</summary>
        <div class="runtime-rule-grid">
          <label>
            <span>附加类名</span>
            <n-input
              :value="rule.effect?.className || ''"
              size="small"
              placeholder="可选，自定义 CSS 类名"
              @update:value="patchRuleEffect(index, { className: $event || '' })"
            />
          </label>
        </div>
      </details>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  rules: {
    type: Array,
    default: () => [],
  },
  fieldOptions: {
    type: Array,
    default: () => [],
  },
  title: {
    type: String,
    default: '条件规则',
  },
})

const emit = defineEmits(['update:rules'])

const localRules = computed(() => Array.isArray(props.rules) ? props.rules : [])
const sourceOptions = [
  { label: '当前记录/详情', value: 'record' },
  { label: '当前行数据', value: 'row' },
  { label: '当前表单数据', value: 'formData' },
  { label: 'URL 查询参数', value: 'query' },
  { label: 'URL 路由参数', value: 'params' },
  { label: '当前用户', value: 'user' },
]
const operatorOptions = [
  { label: '等于', value: 'eq' },
  { label: '不等于', value: 'ne' },
  { label: '大于', value: 'gt' },
  { label: '大于等于', value: 'gte' },
  { label: '小于', value: 'lt' },
  { label: '小于等于', value: 'lte' },
  { label: '包含', value: 'contains' },
  { label: '属于列表', value: 'in' },
  { label: '为空', value: 'empty' },
  { label: '不为空', value: 'notEmpty' },
]
const effectOptions = [
  { label: '显示字段', value: 'visible' },
  { label: '隐藏字段', value: 'hidden' },
]
const effectKindOptions = [
  { label: '显示 / 隐藏', value: 'visibility' },
  { label: '只读', value: 'readonly' },
  { label: '禁用', value: 'disabled' },
  { label: '必填', value: 'required' },
  { label: '文字颜色', value: 'textColor' },
]
const conditionModeOptions = [
  { label: '全部满足（且）', value: 'all' },
  { label: '任一满足（或）', value: 'any' },
]

function createEmptyCondition(source = 'formData') {
  return { source, field: '', operator: 'eq', value: '' }
}

function isFreePathSource(source = 'formData') {
  return ['query', 'params', 'route', 'user'].includes(source || 'formData')
}

function sourceFieldLabel(source = 'formData') {
  const map = {
    record: '字段',
    row: '行字段',
    formData: '表单字段',
    query: 'URL 参数名',
    params: '路由参数名',
    route: '路由路径',
    user: '用户字段',
  }
  return map[source || 'formData'] || '字段'
}

function ruleConditions(rule = {}) {
  return Array.isArray(rule.conditions) && rule.conditions.length
    ? rule.conditions
    : [createEmptyCondition()]
}

function addRule() {
  emitRules([
    ...localRules.value,
    {
      id: `rule_${Date.now()}`,
      enabled: true,
      mode: 'all',
      negate: false,
      conditions: [createEmptyCondition()],
      effect: { visible: true, whenUnmatched: 'hidden' },
    },
  ])
}

function removeRule(index) {
  emitRules(localRules.value.filter((_, idx) => idx !== index))
}

function patchRule(index, patch = {}) {
  emitRules(localRules.value.map((rule, idx) => idx === index ? { ...rule, ...patch } : rule))
}

function addCondition(ruleIndex) {
  emitRules(localRules.value.map((rule, idx) => {
    if (idx !== ruleIndex)
      return rule
    const conditions = [...ruleConditions(rule), createEmptyCondition(ruleConditions(rule)[0]?.source || 'formData')]
    return { ...rule, mode: rule.mode === 'any' ? 'any' : 'all', conditions }
  }))
}

function removeCondition(ruleIndex, conditionIndex) {
  emitRules(localRules.value.map((rule, idx) => {
    if (idx !== ruleIndex)
      return rule
    const conditions = ruleConditions(rule).filter((_, cIdx) => cIdx !== conditionIndex)
    return { ...rule, conditions: conditions.length ? conditions : [createEmptyCondition()] }
  }))
}

function patchCondition(ruleIndex, conditionIndex, patch = {}) {
  emitRules(localRules.value.map((rule, idx) => {
    if (idx !== ruleIndex)
      return rule
    const conditions = ruleConditions(rule).map((condition, cIdx) => {
      if (cIdx !== conditionIndex)
        return condition
      return { source: 'formData', ...condition, ...patch }
    })
    return { ...rule, conditions }
  }))
}

function patchRuleEffect(index, patch = {}) {
  emitRules(localRules.value.map((rule, idx) => {
    if (idx !== index)
      return rule
    const effect = Object.fromEntries(Object.entries({ ...(rule.effect || {}), ...patch })
      .filter(([, value]) => value !== undefined && value !== ''))
    return { ...rule, effect }
  }))
}

// 从存量 effect 推导当前规则展示的效果类型（兼容旧数据：visible/hidden 优先，其次 readonly/disabled/required/textColor）
function effectKind(rule = {}) {
  const effect = rule.effect || {}
  if (effect.visible === true || effect.hidden === true || effect.whenUnmatched)
    return 'visibility'
  for (const key of ['readonly', 'disabled', 'required']) {
    if (Object.prototype.hasOwnProperty.call(effect, key))
      return key
  }
  if (effect.textColor)
    return 'textColor'
  return 'visibility'
}

function effectKindLabel(kind = 'visibility') {
  return effectKindOptions.find(item => item.value === kind)?.label || kind
}

function effectKindHint(kind = 'visibility') {
  const map = {
    readonly: '开启后，条件满足时这个组件会变为只读；关闭则表示条件满足时取消只读。',
    disabled: '开启后，条件满足时这个组件不可点击；关闭则表示条件满足时恢复可点击。',
    required: '开启后，条件满足时这个组件必填；关闭则表示条件满足时取消必填。',
  }
  return map[kind] || ''
}

// 切换效果类型：完整替换 effect，只保留新类型需要的字段
function patchRuleEffectKind(index, kind) {
  const clearBase = {
    visible: undefined,
    hidden: undefined,
    whenUnmatched: undefined,
    readonly: undefined,
    disabled: undefined,
    required: undefined,
    textColor: undefined,
  }
  if (kind === 'visibility')
    patchRuleEffect(index, { ...clearBase, visible: true, whenUnmatched: 'hidden' })
  else if (kind === 'textColor')
    patchRuleEffect(index, { ...clearBase, textColor: '#dc2626' })
  else if (['readonly', 'disabled', 'required'].includes(kind))
    patchRuleEffect(index, { ...clearBase, [kind]: true })
}

function effectMode(rule = {}) {
  if (rule.effect?.visible === true)
    return 'visible'
  return 'hidden'
}

function patchRuleEffectMode(index, mode) {
  patchRuleEffect(index, mode === 'visible'
    ? { visible: true, hidden: undefined, whenUnmatched: 'hidden' }
    : { hidden: true, visible: undefined, whenUnmatched: 'visible' })
}

function emitRules(rules = []) {
  emit('update:rules', rules)
}
</script>

<style scoped>
.runtime-rules-editor {
  display: grid;
  gap: 10px;
}

.runtime-rules-head {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 8px;
  align-items: start;
}

.runtime-rules-head strong,
.runtime-rules-head span {
  display: block;
}

.runtime-rules-head span,
.runtime-rules-empty {
  color: var(--text-tertiary);
  font-size: 12px;
  line-height: 1.5;
}

.runtime-rules-empty {
  border: 1px dashed #d4d4d8;
  border-radius: 8px;
  background: var(--bg-secondary);
  padding: 10px;
}

.runtime-rule-card {
  display: grid;
  gap: 10px;
  border: 1px solid #e4e4e7;
  border-radius: 8px;
  background: var(--bg-primary);
  padding: 10px;
}

.runtime-rule-card-head {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 8px;
}

.runtime-rule-card > label {
  display: grid;
  gap: 5px;
  min-width: 0;
}

.runtime-rule-conditions-head {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto auto;
  gap: 8px;
  align-items: end;
}

.runtime-rule-conditions-head label,
.runtime-rule-negate {
  display: grid;
  gap: 5px;
  min-width: 0;
}

.runtime-rule-negate {
  align-content: end;
}

.runtime-rule-conditions-head span {
  color: var(--text-secondary);
  font-size: 12px;
  font-weight: 600;
}

.runtime-rule-grid {
  display: grid;
  gap: 8px;
}

.runtime-rule-condition {
  border: 1px dashed #e4e4e7;
  border-radius: 8px;
  padding: 8px;
  background: var(--bg-secondary);
}

.runtime-rule-condition-actions {
  display: flex;
  justify-content: flex-end;
}

.runtime-rule-grid label,
.runtime-rule-effect-line label {
  display: grid;
  gap: 5px;
  min-width: 0;
}

.runtime-rule-grid span,
.runtime-rule-card > label > span,
.runtime-rule-effect-line label > span {
  color: var(--text-secondary);
  font-size: 12px;
  font-weight: 600;
}

.runtime-rule-effect-line {
  display: grid;
  gap: 6px;
}

.runtime-rule-effect-line label {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 8px;
}

.runtime-rule-effect-line small {
  color: var(--text-tertiary);
  font-size: 11px;
  line-height: 1.5;
}

.runtime-rule-advanced {
  border-top: 1px dashed #e4e4e7;
  padding-top: 8px;
}

.runtime-rule-advanced summary {
  color: var(--text-tertiary);
  font-size: 12px;
  cursor: pointer;
  user-select: none;
}

.runtime-rule-advanced[open] summary {
  margin-bottom: 8px;
}
</style>
