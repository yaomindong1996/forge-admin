<script setup>
import { NButton, NFormItem, NInput, NModal, NSelect } from 'naive-ui'
import { computed, ref } from 'vue'
import { DEFAULT_MASK_RULE, maskRuleOptions } from './role-field-access-options'

const props = defineProps({
  targets: { type: Array, required: true },
  access: { type: Object, default: null },
})
const emit = defineEmits(['confirm', 'close'])
const rule = ref(props.access?.maskRule || DEFAULT_MASK_RULE)
const pattern = ref(props.access?.maskPattern || '')
const description = computed(() => maskRuleOptions.find(option => option.value === rule.value)?.description)
const custom = computed(() => rule.value === 'CUSTOM')

function confirm() {
  emit('confirm', rule.value, custom.value ? pattern.value.trim() : null)
}
</script>

<template>
  <NModal
    :show="true"
    preset="card"
    title="设置脱敏规则"
    :mask-closable="false"
    style="width: min(440px, calc(100vw - 32px))"
    @update:show="visible => !visible && emit('close')"
  >
    <p class="field-mask-editor__target">
      {{ targets.length === 1 ? targets[0].label : `已选择 ${targets.length} 个字段` }}
    </p>
    <NFormItem label="脱敏规则">
      <NSelect v-model:value="rule" :options="maskRuleOptions" aria-label="脱敏规则" />
    </NFormItem>
    <p class="field-mask-editor__description">
      {{ description }}
    </p>
    <NFormItem v-if="custom" label="替代文字" required>
      <NInput v-model:value="pattern" :maxlength="64" show-count placeholder="例如 号码已隐藏" aria-label="替代文字" />
    </NFormItem>
    <template #footer>
      <div class="field-mask-editor__actions">
        <NButton @click="emit('close')">
          取消
        </NButton>
        <NButton type="primary" :disabled="custom && !pattern.trim()" @click="confirm">
          确定
        </NButton>
      </div>
    </template>
  </NModal>
</template>

<style scoped>
.field-mask-editor__target {
  margin: 0 0 10px;
  font-weight: 600;
  color: var(--text-primary);
}

.field-mask-editor__description {
  margin: -10px 0 12px;
  font-size: 12px;
  color: var(--text-secondary);
}

.field-mask-editor__actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
</style>
