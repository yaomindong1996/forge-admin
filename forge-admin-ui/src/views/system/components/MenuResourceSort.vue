<script setup>
import { NButton, NInput } from 'naive-ui'
import { nextTick, ref } from 'vue'

const props = defineProps({
  value: { type: Number, required: true },
  name: { type: String, required: true },
})
const emit = defineEmits(['commit'])
const input = ref(null)
const editing = ref(false)
const draft = ref('')

async function edit() {
  draft.value = String(props.value)
  editing.value = true
  await nextTick()
  input.value?.focus()
}

function commit() {
  if (!editing.value)
    return
  editing.value = false
  if (!draft.value)
    return
  const value = Number(draft.value)
  if (!Number.isInteger(value) || value < 0 || value > 2147483647) {
    window.$message?.warning('请输入有效的非负整数排序值')
    return
  }
  if (value !== props.value)
    emit('commit', value)
}

function handleKeydown(event) {
  if (event.key !== 'Enter' && event.key !== 'Escape')
    return
  event.preventDefault()
  event.stopPropagation()
  if (event.key === 'Escape')
    editing.value = false
  else
    commit()
}
</script>

<template>
  <NInput
    v-if="editing"
    ref="input"
    v-model:value="draft"
    :allow-input="value => /^\d{0,10}$/.test(value)"
    :input-props="{ 'aria-label': `${name}的排序值`, 'inputmode': 'numeric' }"
    size="small"
    @blur="commit"
    @keydown="handleKeydown"
  />
  <NButton
    v-else
    size="tiny"
    quaternary
    :aria-label="`调整 ${name} 排序`"
    title="点击调整排序"
    @click="edit"
  >
    {{ value }}
  </NButton>
</template>
