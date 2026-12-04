<script setup>
import { NButton, NDropdown, NEmpty, NInput, NSkeleton, NTree } from 'naive-ui'
import { computed, h, ref, watch } from 'vue'
import { collectExpandableMenuKeys, renderNavigationLabel } from '../menu-tree-presentation'
import MenuDirectoryActions from './MenuDirectoryActions.vue'

const props = defineProps({
  nodes: { type: Array, required: true },
  selectedKeys: { type: Array, required: true },
  expandedKeys: { type: Array, required: true },
  count: { type: Number, required: true },
  loading: { type: Boolean, default: false },
})
const emit = defineEmits(['addRoot', 'action', 'select', 'update:expandedKeys', 'expand', 'collapse'])
const keyword = defineModel('keyword', { type: String, default: '' })
const directoryActions = [{ key: 'expand', label: '展开全部目录' }, { key: 'collapse', label: '收起全部目录' }]
const searching = computed(() => Boolean(keyword.value.trim()))
const searchExpandedKeys = ref([])
const displayedKeys = computed(() => searching.value ? searchExpandedKeys.value : props.expandedKeys)

// 搜索结果展开到命中项，清除后接回用户原先展开的目录。
watch(() => props.nodes, (nodes) => {
  if (searching.value)
    searchExpandedKeys.value = collectExpandableMenuKeys(nodes)
}, { immediate: true })

function updateExpansion(keys) {
  if (searching.value)
    searchExpandedKeys.value = keys
  else
    emit('update:expandedKeys', keys)
}

function changeExpansion(action) {
  if (searching.value) {
    searchExpandedKeys.value = action === 'expand' ? collectExpandableMenuKeys(props.nodes) : [0]
    return
  }
  emit(action)
}

function renderActions({ option, selected }) {
  if (!option.id)
    return null
  return h(MenuDirectoryActions, {
    resource: option,
    active: selected,
    onAction: (action, id) => emit('action', action, id),
  })
}
</script>

<template>
  <section class="menu-directory" aria-label="菜单目录">
    <header class="menu-directory__header">
      <div class="menu-directory__heading">
        <h2>菜单目录 <span v-if="!loading">{{ count }} 项</span></h2>
        <div class="menu-directory__heading-actions">
          <NButton size="small" secondary type="primary" :disabled="loading" @click="emit('addRoot')">
            <template #icon>
              <i class="i-lucide:plus" aria-hidden="true" />
            </template>
            新增顶级
          </NButton>
          <NDropdown :options="directoryActions" trigger="click" placement="bottom-end" @select="changeExpansion">
            <NButton quaternary size="small" title="目录操作" aria-label="目录操作" :disabled="loading || !count">
              <template #icon>
                <i class="i-lucide:ellipsis" aria-hidden="true" />
              </template>
            </NButton>
          </NDropdown>
        </div>
      </div>
      <NInput
        v-model:value="keyword"
        clearable
        size="small"
        placeholder="搜索目录或菜单"
        :input-props="{ 'aria-label': '搜索目录或菜单' }"
      >
        <template #prefix>
          <i class="i-lucide:search" aria-hidden="true" />
        </template>
      </NInput>
    </header>

    <div class="menu-directory__scroll" role="region" aria-label="可滚动的菜单目录" :aria-busy="loading">
      <div v-if="loading" class="menu-directory__skeleton">
        <NSkeleton v-for="index in 8" :key="index" text :width="index % 2 ? '74%' : '56%'" />
      </div>
      <NEmpty v-else-if="searching && !nodes[0]?.children?.length" size="small" description="没有匹配的菜单">
        <template #extra>
          <NButton text type="primary" @click="keyword = ''">
            清除搜索
          </NButton>
        </template>
      </NEmpty>
      <NTree
        v-else
        block-line
        show-line
        selectable
        :cancelable="false"
        :indent="16"
        :data="nodes"
        :expanded-keys="displayedKeys"
        :selected-keys="selectedKeys"
        :render-label="renderNavigationLabel"
        :render-suffix="renderActions"
        @update:selected-keys="keys => emit('select', keys[0] ?? 0)"
        @update:expanded-keys="updateExpansion"
      />
    </div>
  </section>
</template>

<style scoped>
.menu-directory {
  container-type: inline-size;
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
}

.menu-directory__header {
  display: grid;
  gap: 8px;
  padding: 10px 12px 12px;
  border-bottom: 1px solid var(--border-light);
}

.menu-directory__heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 4px;
}

.menu-directory__heading-actions {
  display: flex;
  flex: none;
  align-items: center;
  gap: 4px;
}

.menu-directory__heading h2 {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
}

.menu-directory__heading h2 span {
  margin-inline-start: 5px;
  color: var(--text-tertiary);
  font-size: 12px;
  font-weight: 400;
}

.menu-directory__scroll {
  flex: 1;
  min-height: 0;
  padding: 6px 8px;
  overflow: auto;
  overscroll-behavior-y: contain;
  scrollbar-gutter: stable;
}

.menu-directory__skeleton {
  display: grid;
  gap: 12px;
  padding: 10px;
}

.menu-directory__scroll :deep(.nav-tree-label) {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  padding: 3px 4px;
  font-size: 13px;
}

.menu-directory__scroll :deep(.nav-tree-icon-shell) {
  display: inline-flex;
  flex: none;
  align-items: center;
  color: var(--text-secondary);
}

.menu-directory__scroll :deep(.nav-tree-name) {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.menu-directory__scroll :deep(.n-tree-node-content__text) {
  display: block;
  flex: 1;
  min-width: 0;
}

.menu-directory__scroll :deep(.n-tree-node-content__suffix) {
  flex: none;
  margin-inline-start: 3px;
}

@media (hover: hover) {
  .menu-directory__scroll :deep(.n-tree-node:hover .menu-directory-actions__shortcuts) {
    display: flex;
  }
}

.menu-directory__scroll :deep(.n-tree-node--selected) {
  --n-node-color-active: color-mix(in srgb, var(--primary-color, #165dff) 10%, var(--bg-primary));
  --n-node-text-color: var(--primary-color, #165dff);
}

.menu-directory__scroll :deep(.n-empty) {
  margin-block: 25px;
}
</style>
