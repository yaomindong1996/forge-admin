<script setup>
import { NButton, NDropdown, NFormItem, NModal, NSpace, NTreeSelect } from 'naive-ui'
import { computed } from 'vue'
import MasterDetailWorkspace from '@/components/common/MasterDetailWorkspace.vue'
import IconSelector from '@/components/IconSelector.vue'
import MenuDirectoryPanel from './components/MenuDirectoryPanel.vue'
import MenuResourceDetail from './components/MenuResourceDetail.vue'
import MenuResourceEditor from './components/MenuResourceEditor.vue'
import MenuResourceTable from './components/MenuResourceTable.vue'
import MenuResourceToolbar from './components/MenuResourceToolbar.vue'
import { useMenuPage } from './composables/useMenuPage'

defineOptions({ name: 'MenuPage' })
const api = useMenuPage()
const {
  activeChildSummary,
  activeFilterCount,
  activeResource,
  allDisplayRowsChecked,
  batchActionLoading,
  batchMigrateParentId,
  batchMigrateParentOptions,
  batchMigrateRootRows,
  batchMigrateVisible,
  checkedResourceIdSet,
  checkedResourceIds,
  clearCheckedResources,
  clientFilterTabs,
  collapseNavigationTree,
  contextBreadcrumbs,
  currentClientCode,
  currentNode,
  displayRows,
  displayRowsCheckIndeterminate,
  drawerTitle,
  drawerVisible,
  drawerWidth,
  editResourceFromDetail,
  editSchema,
  enterResource,
  expandNavigationTree,
  flatResources,
  formData,
  formRef,
  getAvailableComponentOptions,
  getAvailableRouteOptions,
  getClientDisplayName,
  getMoreActionOptions,
  getPrimaryRouteText,
  getRenderableIcon,
  getResourceSubtitle,
  getResourceTypeText,
  handleAdd,
  handleAddRoot,
  handleBatchDelete,
  handleBatchMigrateSubmit,
  handleClientTabChange,
  handleComponentPathChange,
  handleDirectoryAction,
  handleDisplayRowsCheckedChange,
  handleDrawerSubmit,
  handleNavigationExpandedKeys,
  handleResourceAction,
  handleResourceCheckedChange,
  handleResourceName,
  handleRoutePathChange,
  handleSortCommit,
  handleTableIconSelected,
  hasSearch,
  loadResourceTree,
  loading,
  migrationRows,
  navigationExpandedKeys,
  navigationSelectedKeys,
  navigationTreeData,
  normalizeComponentValue,
  openBatchMigrate,
  openResourceDetail,
  pageRef,
  renderComponentOptionLabel,
  renderRouteOptionLabel,
  resetResourceFilters,
  resourceKeyword,
  resourceTypeFilter,
  resourceTypeFilterOptions,
  singleMoveResource,
  submitLoading,
  tableIconSelectorRef,
  tableIconValue,
  treeKeyword,
  visibleFilter,
  visibleFilterOptions,
  visibleOptions,
} = api

const directoryCount = computed(() => flatResources.value.filter(row => [1, 2].includes(Number(row.resourceType))).length)
const ancestors = computed(() => contextBreadcrumbs.value.slice(0, -1))
const currentLabel = computed(() => currentNode.value?.resourceName || '全部资源')
const listSummary = computed(() => {
  if (loading.value)
    return '加载中…'
  if (hasSearch.value)
    return `${displayRows.value.length} 项结果 · 含下级`
  return `${displayRows.value.length} 个${currentNode.value ? '直属子项' : '顶级资源'}`
})
const tableFormat = {
  icon: getRenderableIcon,
  client: getClientDisplayName,
  parent: getResourceSubtitle,
  type: getResourceTypeText,
  address: getPrimaryRouteText,
}
const routeEditor = {
  availableRoutes: getAvailableRouteOptions,
  availableComponents: getAvailableComponentOptions,
  normalizeComponent: normalizeComponentValue,
  renderRoute: renderRouteOptionLabel,
  renderComponent: renderComponentOptionLabel,
  changeRoute: handleRoutePathChange,
  changeComponent: handleComponentPathChange,
}

function handleBatchAction(action) {
  if (action === 'move')
    openBatchMigrate()
  else if (action === 'delete')
    handleBatchDelete()
  else
    clearCheckedResources()
}

defineExpose(api)
</script>

<template>
  <div ref="pageRef" class="system-menu-page">
    <!-- 客户端和页面刷新 -->
    <header class="menu-workbench-header">
      <h1 data-assistant-guide="page">
        菜单管理
      </h1>
      <div class="menu-client-picker">
        <div class="client-segment" role="group" aria-label="按客户端筛选菜单">
          <button type="button" :aria-pressed="!currentClientCode" @click="handleClientTabChange('')">
            全部
          </button>
          <button
            v-for="client in clientFilterTabs"
            :key="client.clientCode"
            type="button"
            :aria-pressed="currentClientCode === client.clientCode"
            @click="handleClientTabChange(client.clientCode)"
          >
            {{ client.clientName }}
          </button>
        </div>
      </div>
      <NButton size="small" class="menu-refresh" :loading="loading" @click="loadResourceTree()">
        <template #icon>
          <i class="i-lucide:refresh-cw" aria-hidden="true" />
        </template>
        刷新
      </NButton>
    </header>

    <MasterDetailWorkspace class="menu-workbench-body" persist-key="system-menu-255" :aside-width="316" :min-aside-width="240">
      <!-- 目录导航 -->
      <template #aside>
        <MenuDirectoryPanel
          v-model:keyword="treeKeyword"
          :nodes="navigationTreeData"
          :selected-keys="navigationSelectedKeys"
          :expanded-keys="navigationExpandedKeys"
          :count="directoryCount"
          :loading="loading"
          @add-root="handleAddRoot"
          @action="handleDirectoryAction"
          @select="id => enterResource({ id })"
          @update:expanded-keys="handleNavigationExpandedKeys"
          @expand="expandNavigationTree"
          @collapse="collapseNavigationTree"
        />
      </template>

      <!-- 当前目录、筛选和直属子项 -->
      <section class="menu-resource-pane" aria-label="资源工作区">
        <header class="resource-context">
          <nav class="context-breadcrumbs" aria-label="资源层级">
            <i :class="currentNode ? 'i-lucide:folder' : 'i-lucide:layers'" aria-hidden="true" class="context-icon" />
            <template v-for="ancestor in ancestors" :key="ancestor.id">
              <button type="button" :title="ancestor.label" @click="enterResource(ancestor)">
                {{ ancestor.label }}
              </button>
              <i class="i-lucide:chevron-right" aria-hidden="true" />
            </template>
            <h2 :title="currentLabel" aria-current="page">
              {{ currentLabel }}
            </h2>
          </nav>
          <div class="resource-context__actions">
            <span aria-live="polite">{{ listSummary }}</span>
            <NDropdown
              v-if="currentNode"
              trigger="click"
              placement="bottom-end"
              :options="getMoreActionOptions(currentNode, true)"
              @select="key => handleResourceAction(key, currentNode)"
            >
              <NButton size="small" quaternary :disabled="loading" title="操作当前目录本身">
                本级操作
                <template #icon>
                  <i class="i-lucide:ellipsis" aria-hidden="true" />
                </template>
              </NButton>
            </NDropdown>
          </div>
        </header>

        <MenuResourceToolbar
          v-model:keyword="resourceKeyword"
          v-model:type="resourceTypeFilter"
          v-model:status="visibleFilter"
          :has-parent="!!currentNode"
          :count="checkedResourceIds.length"
          :filter-count="activeFilterCount"
          :loading="loading"
          :batch-loading="batchActionLoading"
          :type-options="resourceTypeFilterOptions"
          :status-options="visibleFilterOptions"
          @add="currentNode ? handleAdd(currentNode) : handleAddRoot()"
          @batch="handleBatchAction"
          @reset="resetResourceFilters"
        />

        <MenuResourceTable
          :rows="displayRows"
          :current-name="currentNode?.resourceName"
          :loading="loading"
          :has-search="hasSearch"
          :all-clients="!currentClientCode"
          :checked-ids="checkedResourceIdSet"
          :all-checked="allDisplayRowsChecked"
          :indeterminate="displayRowsCheckIndeterminate"
          :active-id="activeResource?.id"
          :visible-options="visibleOptions"
          :format="tableFormat"
          @open="handleResourceName"
          @detail="openResourceDetail"
          @action="handleResourceAction"
          @check="handleResourceCheckedChange"
          @check-all="handleDisplayRowsCheckedChange"
          @sort="handleSortCommit"
          @reset="resetResourceFilters"
        />
      </section>
    </MasterDetailWorkspace>

    <!-- 在当前工作台查看、编辑和迁移 -->
    <MenuResourceDetail
      :resource="activeResource"
      :icon="getRenderableIcon(activeResource)"
      :type-label="getResourceTypeText(activeResource?.resourceType)"
      :client-label="getClientDisplayName(activeResource?.clientCode)"
      :visible-options="visibleOptions"
      :child-summary="activeChildSummary"
      @enter="enterResource"
      @edit="editResourceFromDetail"
    />
    <MenuResourceEditor
      v-model:show="drawerVisible"
      v-model:value="formData"
      v-model:form="formRef"
      :title="drawerTitle"
      :width="drawerWidth"
      :schema="editSchema"
      :saving="submitLoading"
      :route-editor="routeEditor"
      @save="handleDrawerSubmit"
    />

    <NModal
      v-model:show="batchMigrateVisible"
      preset="card"
      :title="singleMoveResource ? `移动「${singleMoveResource.resourceName}」` : '迁移所选资源'"
      :bordered="false"
      :mask-closable="!batchActionLoading"
      :style="{ width: 'min(480px, calc(100vw - 32px))' }"
    >
      <p v-if="!singleMoveResource" class="migration-summary">
        已选 {{ migrationRows.length }} 项
        <span v-if="batchMigrateRootRows.length < migrationRows.length">，子项随上级一起迁移</span>
      </p>
      <NFormItem label="目标上级" label-placement="top">
        <NTreeSelect
          v-model:value="batchMigrateParentId"
          :options="batchMigrateParentOptions"
          filterable
          key-field="value"
          placeholder="选择移动目标"
        />
      </NFormItem>
      <template #footer>
        <NSpace justify="end">
          <NButton :disabled="batchActionLoading" @click="batchMigrateVisible = false">
            取消
          </NButton>
          <NButton type="primary" :loading="batchActionLoading" @click="handleBatchMigrateSubmit">
            确认移动
          </NButton>
        </NSpace>
      </template>
    </NModal>

    <IconSelector
      ref="tableIconSelectorRef"
      :trigger="false"
      :model-value="tableIconValue"
      @update:model-value="handleTableIconSelected"
    />
  </div>
</template>

<style scoped src="./menuPage.css"></style>
