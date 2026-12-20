import { computed, onBeforeUnmount, watch } from 'vue'
import { useMenuWorkspaceStore } from '@/stores/system/menuWorkspaceStore'
import { getResourceBreadcrumbs } from '../menu-interaction-utils'

export function useMenuWorkspace(api) {
  const workspace = useMenuWorkspaceStore()
  const updatingVisibility = new Set()
  const contextBreadcrumbs = computed(() => getResourceBreadcrumbs(api.flatResources.value, api.currentNode.value))
  const activeFilterCount = computed(() => [api.resourceTypeFilter.value, api.visibleFilter.value]
    .filter(value => value !== null && value !== undefined)
    .length)
  const hasSearch = computed(() => !!api.resourceKeyword.value.trim() || activeFilterCount.value > 0)

  function openResourceDetail(row) {
    api.selectedRow.value = row
    workspace.detailVisible = true
  }
  function enterResource(row) {
    api.handleNavigationSelect([row?.id ?? 0])
    const current = api.currentNode.value
    api.expandResourcePath(current)
    if (current?.children?.some(child => [1, 2].includes(Number(child.resourceType))))
      api.handleNavigationExpandedKeys([...new Set([...api.navigationExpandedKeys.value, current.id])])
    workspace.closePanels()
  }
  function handleResourceName(row) {
    if ([1, 2].includes(Number(row.resourceType))) {
      enterResource(row)
      return
    }
    openResourceDetail(row)
  }
  function resetResourceFilters() {
    api.resourceTypeFilter.value = null
    api.visibleFilter.value = null
    api.resourceKeyword.value = ''
  }
  function editResourceFromDetail(row) {
    workspace.detailVisible = false
    api.handleEdit(row)
  }

  async function toggleVisibility(row) {
    if (updatingVisibility.has(row.id))
      return
    updatingVisibility.add(row.id)
    try {
      await api.handleInlineUpdate(row, 'visible', Number(row.visible) === 1 ? 0 : 1)
    }
    finally {
      updatingVisibility.delete(row.id)
    }
  }

  function handleResourceAction(key, row) {
    switch (key) {
      case 'detail':
        return openResourceDetail(row)
      case 'edit':
        return api.handleEdit(row)
      case 'visibility':
        return toggleVisibility(row)
      case 'move':
        return api.openBatchMigrate(row)
      default:
        return api.handleMoreAction(key, row)
    }
  }

  function handleDirectoryAction(key, id) {
    // 左树筛选会裁掉部分子项，写操作要使用完整资源树中的节点。
    const row = api.flatResources.value.find(resource => resource.id === id)
    if (!row || api.loading.value)
      return
    if (key === 'addSibling')
      return api.handleAdd({ id: row.parentId ?? 0, clientCode: row.clientCode })
    if (key === 'edit')
      return api.handleEdit(row, { keepContext: true })
    return handleResourceAction(key, row)
  }

  // 客户端和选中资源变化后不能留下指向旧资源的浮层。
  watch(api.currentClientCode, workspace.closePanels)
  watch(api.activeResource, (row) => {
    if (!row) {
      workspace.detailVisible = false
    }
  })
  onBeforeUnmount(workspace.closePanels)
  return {
    workspace,
    contextBreadcrumbs,
    activeFilterCount,
    hasSearch,
    openResourceDetail,
    enterResource,
    handleResourceName,
    resetResourceFilters,
    editResourceFromDetail,
    handleDirectoryAction,
    handleResourceAction,
  }
}
