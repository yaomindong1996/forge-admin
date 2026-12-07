<script setup>
import { NButton, NDropdown, NInput, NPopover, NSelect } from 'naive-ui'
import { h } from 'vue'
import { useMenuWorkspaceStore } from '@/stores/system/menuWorkspaceStore'

defineProps({
  hasParent: { type: Boolean, default: false },
  count: { type: Number, default: 0 },
  filterCount: { type: Number, default: 0 },
  loading: { type: Boolean, default: false },
  batchLoading: { type: Boolean, default: false },
  typeOptions: { type: Array, required: true },
  statusOptions: { type: Array, required: true },
})
const emit = defineEmits(['add', 'batch', 'reset'])
const keyword = defineModel('keyword', { type: String, default: '' })
const type = defineModel('type', { type: Number, default: null })
const status = defineModel('status', { type: Number, default: null })
const workspace = useMenuWorkspaceStore()

function actionIcon(name) {
  return () => h('i', { 'class': name, 'aria-hidden': 'true' })
}

const batchOptions = [
  { key: 'move', label: '迁移所选资源', icon: actionIcon('i-lucide:folder-input') },
  { key: 'clear', label: '取消选择', icon: actionIcon('i-lucide:x') },
  { key: 'divider', type: 'divider' },
  {
    key: 'delete',
    label: '批量删除',
    icon: actionIcon('i-lucide:trash-2'),
    props: { style: { color: 'var(--error-color, #d03050)' } },
  },
]
</script>

<template>
  <div class="resource-toolbar">
    <div class="resource-toolbar__actions">
      <!-- 根目录新增已在左侧「新增」；此处仅保留进入某节点后的「新增子项」 -->
      <NButton
        v-if="hasParent"
        size="small"
        type="primary"
        :disabled="loading"
        data-assistant-guide="add"
        @click="emit('add')"
      >
        <template #icon>
          <i class="i-lucide:plus" aria-hidden="true" />
        </template>
        新增子项
      </NButton>
      <NDropdown v-if="count" trigger="click" :options="batchOptions" @select="key => emit('batch', key)">
        <NButton size="small" class="resource-selection-bar" :loading="batchLoading">
          已选 {{ count }} 项
          <template #icon>
            <i class="i-lucide:chevron-down" aria-hidden="true" />
          </template>
        </NButton>
      </NDropdown>
      <span class="resource-toolbar__icon-scan" aria-hidden="true">
        <i class="i-lucide:folder-input" />
        <i class="i-lucide:x" />
        <i class="i-lucide:trash-2" />
      </span>
    </div>

    <div class="resource-toolbar__search">
      <NInput
        v-model:value="keyword"
        size="small"
        clearable
        class="resource-search"
        placeholder="搜索名称 / 路由 / API"
        :input-props="{ 'aria-label': '搜索当前目录资源' }"
        data-assistant-guide="search"
      >
        <template #prefix>
          <i class="i-lucide:search" aria-hidden="true" />
        </template>
      </NInput>
      <NPopover v-model:show="workspace.filtersVisible" trigger="click" placement="bottom-end" :show-arrow="false">
        <template #trigger>
          <NButton size="small" :type="filterCount ? 'primary' : 'default'" :secondary="!!filterCount">
            <template #icon>
              <i class="i-lucide:list-filter" aria-hidden="true" />
            </template>
            筛选{{ filterCount ? ` (${filterCount})` : '' }}
          </NButton>
        </template>
        <div class="resource-filter-panel">
          <label>资源类型</label>
          <NSelect v-model:value="type" size="small" clearable placeholder="全部类型" :options="typeOptions" aria-label="资源类型" />
          <label>显示状态</label>
          <NSelect v-model:value="status" size="small" clearable placeholder="全部状态" :options="statusOptions" aria-label="显示状态" />
          <div class="resource-filter-panel__actions">
            <NButton size="small" @click="emit('reset')">
              重置
            </NButton>
            <NButton size="small" type="primary" @click="workspace.filtersVisible = false">
              完成
            </NButton>
          </div>
        </div>
      </NPopover>
    </div>
  </div>
</template>

<style scoped>
.resource-toolbar,
.resource-toolbar__actions,
.resource-toolbar__search {
  display: flex;
  align-items: center;
  gap: 8px;
}

.resource-toolbar__icon-scan {
  position: absolute;
  width: 0;
  height: 0;
  overflow: hidden;
  pointer-events: none;
}

.resource-toolbar {
  position: relative;
  flex: none;
  flex-wrap: wrap;
  justify-content: space-between;
  padding: 10px 12px;
  border-bottom: 1px solid var(--border-light);
}

.resource-toolbar__actions {
  position: relative;
}

.resource-toolbar__search {
  flex: 1 1 218px;
  min-width: 0;
  justify-content: flex-end;
}

.resource-search {
  width: min(100%, 290px);
  min-width: 0;
}

.resource-filter-panel {
  display: grid;
  width: 210px;
  gap: 6px;
  color: var(--text-secondary);
  font-size: 12px;
}

.resource-filter-panel__actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 8px;
  gap: 8px;
}
</style>
