<script setup>
import { NCheckbox } from 'naive-ui'
import { computed } from 'vue'

const props = defineProps({
  node: { type: Object, required: true },
  status: { type: String, required: true },
  grantMode: { type: Boolean, default: false },
})
const emit = defineEmits(['check'])

const statusLabels = { all: '全部授权', partial: '部分授权', none: '未授权' }
const icon = computed(() => {
  if (props.node.hiddenGroup)
    return 'i-lucide:eye-off'
  return props.node.nodeType === 'page' ? 'i-lucide:file-text' : 'i-lucide:folder'
})
</script>

<template>
  <div class="permission-tree-item" :class="{ 'is-directory': node.nodeType === 'directory' }">
    <span class="permission-tree-item__icon" :class="icon" aria-hidden="true" />
    <span class="permission-tree-item__identity">
      <span class="permission-tree-item__name" :title="node.label">{{ node.label }}</span>
      <span v-if="node.navigationHidden" class="permission-tree-item__hint" title="不显示在用户导航中，可在此授权">隐藏</span>
      <span v-else-if="node.hiddenGroup" class="permission-tree-item__hint">{{ node.children.length }} 项</span>
    </span>
    <NCheckbox
      v-if="grantMode && node.resourceIds.length"
      size="small"
      class="permission-tree-item__check"
      :checked="status === 'all'"
      :indeterminate="status === 'partial'"
      :aria-label="`设置${node.label}的授权`"
      @click.stop
      @update:checked="checked => emit('check', checked)"
    />
    <span
      v-else
      class="permission-tree-item__status"
      :class="`is-${status}`"
      role="img"
      :aria-label="statusLabels[status]"
      :title="statusLabels[status]"
    />
  </div>
</template>

<style scoped>
.permission-tree-item {
  display: grid;
  grid-template-columns: 16px minmax(0, 1fr) auto;
  align-items: center;
  gap: 7px;
  min-width: 0;
  width: 100%;
  padding-inline-end: 4px;
}

.permission-tree-item__identity {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.permission-tree-item__name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.is-directory .permission-tree-item__name {
  font-weight: 600;
}

.permission-tree-item__icon {
  color: var(--text-tertiary);
  font-size: 15px;
}

.is-directory .permission-tree-item__icon {
  color: var(--primary-color);
}

.permission-tree-item__hint {
  flex: none;
  padding: 0 4px;
  border: 1px solid var(--border-light);
  border-radius: 4px;
  color: var(--text-tertiary);
  font-size: 10px;
  line-height: 16px;
}

.permission-tree-item__status {
  width: 8px;
  height: 8px;
  border: 1px solid var(--text-disabled, #cbd5e1);
  border-radius: 50%;
}

.permission-tree-item__status.is-all {
  border-color: var(--success-color, #10b981);
  background: var(--success-color, #10b981);
}

.permission-tree-item__status.is-partial {
  border-color: var(--warning-color, #f59e0b);
  background: var(--warning-color, #f59e0b);
}
</style>
