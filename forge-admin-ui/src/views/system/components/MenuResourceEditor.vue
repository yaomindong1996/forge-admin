<script setup>
import { NAutoComplete, NButton, NDrawer, NDrawerContent, NSpace } from 'naive-ui'
import { AiForm } from '@/components/ai-form'
import IconSelector from '@/components/IconSelector.vue'

defineProps({
  title: { type: String, required: true },
  width: { type: [String, Number], required: true },
  schema: { type: Array, required: true },
  saving: { type: Boolean, default: false },
  routeEditor: { type: Object, required: true },
})
const emit = defineEmits(['save'])
const visible = defineModel('show', { type: Boolean, default: false })
const value = defineModel('value', { type: Object, required: true })
const form = defineModel('form', { type: Object, default: null })
</script>

<template>
  <NDrawer v-model:show="visible" :width="width" placement="right" :trap-focus="false" :mask-closable="!saving">
    <NDrawerContent :title="title" :closable="!saving">
      <AiForm
        :ref="instance => form = instance"
        v-model:value="value"
        class="menu-resource-form system-edit-form"
        :schema="schema"
        :grid-cols="24"
        :x-gap="16"
        :y-gap="8"
        :show-actions="false"
        label-placement="top"
        label-align="left"
        size="small"
      >
        <template #icon="{ value: icon, updateValue }">
          <IconSelector :model-value="icon || ''" @update:model-value="updateValue" />
        </template>

        <template #path="{ value: path, updateValue, formData }">
          <div class="route-select-field">
            <NAutoComplete
              :value="path"
              :options="Number(formData?.isExternal) === 1 ? [] : routeEditor.availableRoutes(formData, path)"
              clearable
              :placeholder="Number(formData?.isExternal) === 1 ? 'https://example.com' : '输入或选择页面路由'"
              :render-label="routeEditor.renderRoute"
              @update:value="routePath => routeEditor.changeRoute(routePath, updateValue, formData)"
            />
            <small v-if="Number(formData?.isExternal) !== 1 && formData?.component" class="route-select-hint">
              组件路径 {{ formData.component }}
            </small>
          </div>
        </template>

        <template #component="{ value: component, updateValue, formData }">
          <NAutoComplete
            :value="routeEditor.normalizeComponent(component)"
            :options="routeEditor.availableComponents(formData, component)"
            clearable
            placeholder="输入或选择组件路径"
            :render-label="routeEditor.renderComponent"
            @update:value="path => routeEditor.changeComponent(path, updateValue, formData)"
          />
        </template>
      </AiForm>

      <template #footer>
        <NSpace justify="end">
          <NButton :disabled="saving" @click="visible = false">
            取消
          </NButton>
          <NButton type="primary" :loading="saving" data-assistant-guide="save" @click="emit('save')">
            保存
          </NButton>
        </NSpace>
      </template>
    </NDrawerContent>
  </NDrawer>
</template>

<style scoped>
.route-select-field {
  width: 100%;
}

.route-select-hint {
  display: block;
  margin-top: 6px;
  color: var(--text-tertiary);
  overflow-wrap: anywhere;
}

:global(.route-option-label) {
  display: flex;
  flex-direction: column;
  padding-block: 3px;
  line-height: 1.3;
}

:global(.route-option-component) {
  font-size: 12px;
  color: var(--text-tertiary);
}

@media (max-width: 639px) {
  .menu-resource-form :deep(.af-layout-grid) {
    grid-template-columns: minmax(0, 1fr) !important;
  }

  .menu-resource-form :deep(.af-layout-grid > *) {
    grid-column: 1 / -1 !important;
  }
}
</style>
