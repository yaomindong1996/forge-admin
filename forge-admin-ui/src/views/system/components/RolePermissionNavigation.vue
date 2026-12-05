<script setup>
import { NButton, NDropdown, NInput, NSkeleton, NTree } from 'naive-ui'
import { computed, h, ref, watch } from 'vue'
import {
  collectPermissionNavigationExpandableKeys,
  filterPermissionNavigationTree,
  findPermissionNavigationMatch,
  findPermissionNavigationNode,
  findPermissionNavigationPath,
  navigationNodeStatus,
} from './role-permission-model'
import RoleAuthorizationEmpty from './RoleAuthorizationEmpty.vue'
import RolePermissionTreeItem from './RolePermissionTreeItem.vue'

defineOptions({ name: 'RolePermissionNavigation' })

const props = defineProps({
  navigationTree: { type: Array, default: () => [] },
  selectedKey: { type: String, default: '' },
  checkedKeys: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
  globalBatchOptions: { type: Array, default: () => [] },
})

const emit = defineEmits(['update:selected-key', 'update:checked-keys', 'globalAction'])
const keyword = ref('')
const expandedKeys = ref([])
const grantMode = ref(false)
const filteredTree = computed(() => filterPermissionNavigationTree(props.navigationTree, keyword.value))
const expandableKeys = computed(() => collectPermissionNavigationExpandableKeys(filteredTree.value))

watch([() => props.navigationTree, keyword], () => {
  if (keyword.value.trim()) {
    expandedKeys.value = expandableKeys.value
    return
  }
  expandCurrentPath(props.selectedKey)
}, { immediate: true })

watch(() => props.selectedKey, expandCurrentPath)

function expandCurrentPath(key) {
  const ancestors = findPermissionNavigationPath(filteredTree.value, key).slice(0, -1)
  if (ancestors.length)
    expandedKeys.value = [...new Set([...expandedKeys.value, ...ancestors])]
}

function handleSelect(keys) {
  const key = keys?.[0]
  const node = findPermissionNavigationNode(filteredTree.value, key)
  if (!node)
    return
  if (node.children?.length && !expandedKeys.value.includes(node.key))
    expandedKeys.value = [...expandedKeys.value, node.key]
  emit('update:selected-key', node.key)
}

function selectSearchMatch() {
  const match = findPermissionNavigationMatch(filteredTree.value, keyword.value)
  if (match)
    handleSelect([match.key])
}

function handleCheck(option, checked) {
  const next = new Map(props.checkedKeys.map(id => [String(id), id]))
  for (const id of option.resourceIds) {
    if (checked)
      next.set(String(id), id)
    else
      next.delete(String(id))
  }
  emit('update:checked-keys', [...next.values()])
}

function renderLabel({ option }) {
  return h(RolePermissionTreeItem, {
    node: option,
    status: navigationNodeStatus(option, props.checkedKeys),
    grantMode: grantMode.value,
    onCheck: checked => handleCheck(option, checked),
  })
}
</script>

<template>
  <aside class="permission-sidebar" aria-label="业务页面导航">
    <header class="permission-sidebar__header">
      <div class="permission-sidebar__heading">
        <strong>业务页面</strong>
        <NDropdown trigger="click" placement="bottom-start" :options="globalBatchOptions" @select="key => emit('globalAction', key)">
          <NButton size="tiny" quaternary :disabled="loading || !navigationTree.length" class="permission-sidebar__batch">
            批量授权
            <template #icon>
              <i class="i-lucide:layers" aria-hidden="true" />
            </template>
          </NButton>
        </NDropdown>
      </div>

      <NInput
        v-model:value="keyword"
        clearable
        placeholder="搜索目录或页面"
        :input-props="{ 'aria-label': '搜索目录或页面' }"
        size="small"
        @keyup.enter="selectSearchMatch"
      >
        <template #prefix>
          <i class="i-lucide:search" aria-hidden="true" />
        </template>
      </NInput>

      <div class="permission-sidebar__controls">
        <NButton
          size="tiny"
          :type="grantMode ? 'primary' : 'default'"
          :secondary="grantMode"
          :quaternary="!grantMode"
          aria-label="勾选授权"
          :aria-pressed="grantMode"
          :disabled="loading || !navigationTree.length"
          @click="grantMode = !grantMode"
        >
          <template #icon>
            <i class="i-lucide:square-check" aria-hidden="true" />
          </template>
          勾选授权
        </NButton>
        <div class="permission-sidebar__tree-actions" role="group" aria-label="目录展开控制">
          <NButton
            quaternary
            size="tiny"
            tag="button"
            title="展开全部目录"
            aria-label="展开全部目录"
            :disabled="loading || !expandableKeys.length"
            @click="expandedKeys = [...expandableKeys]"
          >
            <template #icon>
              <i class="i-lucide:chevrons-up-down" aria-hidden="true" />
            </template>
            展开
          </NButton>
          <NButton
            quaternary
            size="tiny"
            tag="button"
            title="收起全部目录"
            aria-label="收起全部目录"
            :disabled="loading || !expandedKeys.length"
            @click="expandedKeys = []"
          >
            <template #icon>
              <i class="i-lucide:chevrons-down-up" aria-hidden="true" />
            </template>
            收起
          </NButton>
        </div>
      </div>
      <p v-if="grantMode" class="permission-sidebar__hint">
        勾选目录可授权其下的所有页面和功能。
      </p>
    </header>

    <div class="permission-sidebar__scroll" aria-label="可滚动的业务页面列表">
      <div v-if="loading" class="permission-sidebar__loading" aria-label="业务页面加载中">
        <NSkeleton v-for="index in 7" :key="index" :width="index % 3 === 0 ? '58%' : '78%'" text />
      </div>
      <NTree
        v-else-if="filteredTree.length"
        block-line
        show-line
        selectable
        :indent="16"
        :data="filteredTree"
        :expanded-keys="expandedKeys"
        :selected-keys="selectedKey ? [selectedKey] : []"
        :render-label="renderLabel"
        @update:selected-keys="handleSelect"
        @update:expanded-keys="keys => expandedKeys = keys"
      />
      <RoleAuthorizationEmpty
        v-else-if="keyword.trim()"
        scene="navigation"
        title="没有匹配的页面"
        compact
      >
        <template #extra>
          <NButton text type="primary" size="tiny" @click="keyword = ''">
            清除搜索
          </NButton>
        </template>
      </RoleAuthorizationEmpty>
      <p v-else class="permission-sidebar__empty">
        当前客户端暂无页面
      </p>
    </div>

    <footer v-if="navigationTree.length" class="permission-sidebar__legend" aria-label="授权状态图例">
      <span><i class="is-allowed" aria-hidden="true" />全部授权</span>
      <span><i class="is-partial" aria-hidden="true" />部分授权</span>
      <span><i aria-hidden="true" />未授权</span>
    </footer>
  </aside>
</template>

<style scoped>
.permission-sidebar {
  display: flex;
  flex-direction: column;
  min-height: 0;
  min-width: 0;
  border-inline-end: 1px solid var(--border-light);
  background: var(--bg-primary);
}

.permission-sidebar__header {
  display: grid;
  flex: none;
  gap: 8px;
  padding: 12px;
  border-bottom: 1px solid var(--border-light);
}

.permission-sidebar__heading,
.permission-sidebar__controls,
.permission-sidebar__tree-actions {
  display: flex;
  align-items: center;
  gap: 4px;
}

.permission-sidebar__heading,
.permission-sidebar__controls {
  justify-content: space-between;
}

.permission-sidebar__heading strong {
  font-size: 14px;
}

.permission-sidebar__batch {
  color: var(--text-secondary);
}

.permission-sidebar__hint {
  margin: 0;
  color: var(--text-tertiary);
  font-size: 11px;
  line-height: 1.45;
}

.permission-sidebar__scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 7px 8px;
  scrollbar-gutter: stable;
}

.permission-sidebar__loading {
  display: grid;
  gap: 12px;
  padding: 10px;
}

.permission-sidebar__empty {
  margin: 20px 0;
  color: var(--text-tertiary);
  text-align: center;
}

.permission-sidebar__scroll :deep(.n-tree-node-content) {
  min-width: 0;
  padding: 5px 4px;
}

.permission-sidebar__scroll :deep(.n-tree-node-content__text) {
  display: block;
  min-width: 0;
  width: 100%;
}

.permission-sidebar__scroll :deep(.n-tree-node--selected) {
  --n-node-color-active: color-mix(in srgb, var(--primary-color) 10%, var(--bg-primary));
  --n-node-text-color-active: var(--primary-color);
}

.permission-sidebar__legend {
  display: flex;
  flex: none;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 7px;
  padding: 8px 12px;
  border-top: 1px solid var(--border-light);
  color: var(--text-tertiary);
  font-size: 11px;
}

.permission-sidebar__legend > span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  white-space: nowrap;
}

.permission-sidebar__legend i {
  width: 8px;
  height: 8px;
  border: 1px solid var(--text-disabled, #cbd5e1);
  border-radius: 50%;
}

.permission-sidebar__legend .is-allowed {
  border-color: var(--success-color, #10b981);
  background: var(--success-color, #10b981);
}

.permission-sidebar__legend .is-partial {
  border-color: var(--warning-color, #f59e0b);
  background: var(--warning-color, #f59e0b);
}

@media (max-width: 900px) {
  .permission-sidebar {
    max-height: min(280px, 42vh);
    border-inline-end: 0;
    border-bottom: 1px solid var(--border-light);
  }
}
</style>
