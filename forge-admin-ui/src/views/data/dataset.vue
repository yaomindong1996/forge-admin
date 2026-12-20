<template>
  <div class="dataset-page">
    <!-- 分类树 + 列表：统一 MasterDetail 工作台，对齐系统页连体布局 -->
    <MasterDetailWorkspace
      persist-key="data-dataset"
      :aside-width="260"
      :min-aside-width="220"
      class="dataset-workspace"
    >
      <template #aside>
        <aside class="dataset-aside" aria-label="数据集分类">
          <header class="dataset-aside__header">
            <h2>数据集分类</h2>
            <NButton quaternary size="small" @click="goToCategoryManage">
              分类管理
            </NButton>
          </header>

          <div class="dataset-aside__scopes" role="group" aria-label="分类范围">
            <NButton
              size="tiny"
              :type="activeCategoryScope === 'all' ? 'primary' : 'default'"
              :secondary="activeCategoryScope === 'all'"
              @click="selectAllCategories"
            >
              全部数据集
            </NButton>
            <NButton
              size="tiny"
              :type="activeCategoryScope === 'uncategorized' ? 'primary' : 'default'"
              :secondary="activeCategoryScope === 'uncategorized'"
              @click="selectUncategorized"
            >
              未分类
            </NButton>
          </div>

          <NInput
            v-model:value="categoryKeyword"
            size="small"
            clearable
            placeholder="搜索分类名称或编码"
            :input-props="{ 'aria-label': '搜索分类名称或编码' }"
            class="dataset-aside__search"
          >
            <template #prefix>
              <i class="i-lucide:search" aria-hidden="true" />
            </template>
          </NInput>

          <div class="dataset-aside__tree" role="region" aria-label="可滚动的分类树">
            <NEmpty v-if="categoryTreeNodes.length === 0" description="暂无分类，请前往分类管理页配置" size="small" />
            <NTree
              v-else
              block-line
              :data="categoryTreeNodes"
              :default-expanded-keys="categoryTreeNodes.map(node => node.key)"
              :selected-keys="selectedTreeKeys"
              @update:selected-keys="handleCategoryTreeSelect"
            />
          </div>
        </aside>
      </template>

      <section class="dataset-main" aria-label="数据集列表">
        <!-- 工具栏：查询主色 / 重置次要，与流程模型等页一致 -->
        <div class="dataset-toolbar">
          <div class="dataset-toolbar__filters" role="search" aria-label="数据集查询">
            <NInput
              v-model:value="queryForm.datasetName"
              size="small"
              clearable
              class="dataset-toolbar__search"
              placeholder="搜索数据集名称"
              :input-props="{ 'aria-label': '搜索数据集名称' }"
              @keydown.enter="applySearch"
            >
              <template #prefix>
                <i class="i-lucide:search" aria-hidden="true" />
              </template>
            </NInput>
            <NButton size="small" type="primary" @click="applySearch">
              查询
            </NButton>
            <NButton size="small" secondary @click="handleResetFilters">
              重置
            </NButton>
            <NPopover v-model:show="filtersVisible" trigger="click" placement="bottom-start" :show-arrow="false">
              <template #trigger>
                <NButton size="small" :type="filterCount ? 'primary' : 'default'" :secondary="!!filterCount">
                  <template #icon>
                    <i class="i-lucide:list-filter" aria-hidden="true" />
                  </template>
                  筛选{{ filterCount ? ` (${filterCount})` : '' }}
                </NButton>
              </template>
              <div class="dataset-filters-panel">
                <label>
                  数据连接
                  <NSelect
                    v-model:value="queryForm.connectionId"
                    clearable
                    filterable
                    size="small"
                    placeholder="全部数据连接"
                    :options="connectionOptions"
                  />
                </label>
                <label>
                  数据集类型
                  <NSelect
                    v-model:value="queryForm.datasetType"
                    clearable
                    size="small"
                    placeholder="全部类型"
                    :options="datasetTypeOptions"
                  />
                </label>
                <label>
                  发布状态
                  <NSelect
                    v-model:value="queryForm.publishStatus"
                    clearable
                    size="small"
                    placeholder="全部发布状态"
                    :options="publishStatusOptions"
                  />
                </label>
                <div class="dataset-filters-panel__actions">
                  <NButton size="small" secondary @click="handleResetFilters(); filtersVisible = false">
                    重置
                  </NButton>
                  <NButton size="small" type="primary" @click="applySearch(); filtersVisible = false">
                    应用
                  </NButton>
                </div>
              </div>
            </NPopover>
          </div>

          <div class="dataset-toolbar__actions">
            <span class="dataset-toolbar__scope">{{ activeCategoryScopeLabel }}</span>
            <NButton quaternary size="small" title="刷新" aria-label="刷新" @click="applySearch">
              <template #icon>
                <i class="i-lucide:refresh-cw" aria-hidden="true" />
              </template>
            </NButton>
            <NButton size="small" type="primary" @click="handleAddDataset">
              <template #icon>
                <i class="i-lucide:plus" aria-hidden="true" />
              </template>
              新增数据集
            </NButton>
          </div>
        </div>

        <!-- crudRef 仍由查询 composable / Pinia 配置面板使用 -->
        <AiCrudPage
          :ref="value => crudRef = value"
          class="dataset-crud"
          :api-config="{
            list: 'get@/data/dataset/page',
            detail: 'get@/data/dataset/:id',
            add: 'post@/data/dataset',
            update: 'put@/data/dataset',
            delete: 'delete@/data/dataset/:id',
          }"
          :show-search="false"
          :hide-toolbar="true"
          :columns="tableColumns"
          :edit-schema="editSchema"
          :before-render-form="beforeRenderForm"
          :before-render-detail="beforeRenderDetail"
          :before-submit="beforeSubmit"
          :hide-modal-footer="true"
          row-key="id"
          :load-detail-on-edit="true"
          :striped="false"
          :bordered="false"
          :scroll-x="tableScrollX"
          :edit-grid-cols="12"
          edit-label-placement="top"
          edit-form-class="data-dataset-edit-form"
          modal-type="modal"
          modal-width="min(1120px, calc(100vw - 32px))"
          add-button-text="新增数据集"
          @modal-close="handleDatasetModalClose"
        >
          <template #form-datasetEditor="{ formData, updateValue }">
            <DatasetDefinitionEditor :form-data="formData" :update-value="updateValue" />
          </template>
        </AiCrudPage>
      </section>
    </MasterDetailWorkspace>

    <!-- 字段配置弹窗 -->
    <NModal
      v-model:show="fieldModalVisible"
      preset="card"
      :title="fieldModalTitle"
      :style="{ width: 'min(1320px, calc(100vw - 32px))' }"
      :segmented="{ content: 'soft' }"
      :mask-closable="false"
    >
      <div class="field-config-modal">
        <div class="field-config-head">
          <div>
            <div class="field-config-title">
              字段配置台
            </div>
            <div class="field-config-desc">
              维护显示名称、标准类型、字段角色和扩展属性。筛选/展示开关不再外露，保持运行时默认可用。
            </div>
          </div>
          <div class="field-config-stats">
            <div v-for="item in fieldConfigStats" :key="item.label" class="field-config-stat">
              <span>{{ item.label }}</span>
              <strong>{{ item.value }}</strong>
            </div>
          </div>
        </div>

        <NAlert v-if="fieldConfigReadonly" type="warning" :show-icon="false" class="field-config-alert">
          当前数据集已发布，字段配置处于只读状态。如需调整，请先下架数据集。
        </NAlert>

        <NDataTable
          class="field-config-table"
          :columns="fieldColumns"
          :data="fieldRows"
          :loading="fieldLoading"
          :pagination="{ pageSize: 10 }"
          :scroll-x="fieldTableScrollX"
          max-height="calc(100vh - 390px)"
          size="small"
          striped
        />
      </div>

      <template #footer>
        <div class="field-config-footer">
          <NButton @click="fieldModalVisible = false">
            关闭
          </NButton>
          <NButton
            v-if="currentFieldDataset?.publishStatus !== 1"
            secondary
            :loading="fieldLoading"
            @click="handleSyncCurrentFields"
          >
            同步字段
          </NButton>
          <NButton
            v-if="currentFieldDataset?.publishStatus !== 1"
            type="primary"
            :loading="fieldSaving"
            @click="handleSaveFieldConfig"
          >
            保存字段配置
          </NButton>
        </div>
      </template>
    </NModal>

    <NModal
      v-model:show="sqlPreviewVisible"
      preset="card"
      title="SQL预览结果"
      :style="{ width: 'min(1000px, calc(100vw - 32px))' }"
      :segmented="{ content: 'soft' }"
    >
      <NDataTable
        :columns="sqlPreviewColumns"
        :data="sqlPreviewRows"
        :loading="sqlPreviewLoading"
        :pagination="{ pageSize: 10 }"
        :scroll-x="sqlPreviewScrollX"
        size="small"
      />
    </NModal>
  </div>
</template>

<script>
import { computed, onBeforeUnmount, ref } from 'vue'
import MasterDetailWorkspace from '@/components/common/MasterDetailWorkspace.vue'
import { useDatasetWorkspaceStore } from '@/stores/data/datasetWorkspaceStore'
import DatasetDefinitionEditor from './components/DatasetDefinitionEditor.vue'
import { useDatasetPage } from './composables/useDatasetPage'
import { datasetLocalComponents } from './datasetLocalComponents'

export default {
  name: 'DataDataset',
  components: {
    ...datasetLocalComponents,
    MasterDetailWorkspace,
    DatasetDefinitionEditor,
  },
  setup(_props, { expose }) {
    const api = useDatasetPage(expose)
    const workspace = useDatasetWorkspaceStore()
    workspace.bind(api)
    onBeforeUnmount(() => workspace.release(api))
    const filterCount = computed(() => [
      api.queryForm.connectionId,
      api.queryForm.datasetType,
      api.queryForm.publishStatus,
    ].filter(value => value !== null && value !== undefined && value !== '').length)
    const tableScrollX = computed(() => api.tableColumns.value.reduce((total, column) => total + column.width, 0))
    return { ...api, filtersVisible: ref(false), filterCount, tableScrollX }
  },
}
</script>

<style scoped src="./dataset-shell.css"></style>
