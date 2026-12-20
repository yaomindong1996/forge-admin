<script setup>
import { NButton, NCheckbox, NDropdown, NEmpty, NSkeleton, NTag } from 'naive-ui'
import DictTag from '@/components/DictTag.vue'
import IconRenderer from '@/components/IconRenderer.vue'
import { getMoreActionOptions, getResourceTypeConfig } from '../menu-tree-presentation'
import MenuResourceSort from './MenuResourceSort.vue'

defineProps({
  rows: { type: Array, required: true },
  loading: { type: Boolean, default: false },
  hasSearch: { type: Boolean, default: false },
  currentName: { type: String, default: '' },
  allClients: { type: Boolean, default: false },
  checkedIds: { type: Set, required: true },
  allChecked: { type: Boolean, default: false },
  indeterminate: { type: Boolean, default: false },
  activeId: { type: [Number, String], default: null },
  visibleOptions: { type: Array, required: true },
  format: { type: Object, required: true },
})
const emit = defineEmits(['open', 'detail', 'action', 'check', 'checkAll', 'sort', 'reset'])

function opensChildren(row) {
  return [1, 2].includes(Number(row.resourceType))
}
</script>

<template>
  <div class="resource-list-scroll" role="region" aria-label="可滚动的资源列表" :aria-busy="loading">
    <table class="menu-resource-table" aria-label="当前目录的资源">
      <colgroup>
        <col class="select-col">
        <col class="name-col">
        <col class="type-col">
        <col class="address-col">
        <col class="sort-col">
        <col class="status-col">
        <col class="actions-col">
      </colgroup>
      <thead>
        <tr>
          <th scope="col" class="check-cell">
            <NCheckbox
              size="small"
              aria-label="全选当前结果"
              :checked="allChecked"
              :indeterminate="indeterminate"
              :disabled="loading || !rows.length"
              @update:checked="value => emit('checkAll', value)"
            />
          </th>
          <th scope="col">
            名称
          </th>
          <th scope="col" class="type-cell">
            类型
          </th>
          <th scope="col" class="address-cell">
            路由 / API
          </th>
          <th scope="col" class="sort-cell">
            排序
          </th>
          <th scope="col">
            状态
          </th>
          <th scope="col">
            操作
          </th>
        </tr>
      </thead>
      <tbody v-if="loading" aria-hidden="true">
        <tr v-for="index in 8" :key="index" class="resource-skeleton-row">
          <td /><td><NSkeleton text :width="index % 2 ? '75%' : '58%'" /></td><td class="type-cell">
            <NSkeleton text width="42px" />
          </td>
          <td class="address-cell">
            <NSkeleton text width="78%" />
          </td><td class="sort-cell">
            <NSkeleton text width="20px" />
          </td>
          <td><NSkeleton text width="36px" /></td><td />
        </tr>
      </tbody>
      <tbody v-else>
        <tr
          v-for="row in rows"
          :key="row.id"
          class="resource-list-row"
          :class="{ 'is-active': row.id === activeId, 'is-checked': checkedIds.has(row.id) }"
          @click="emit('detail', row)"
        >
          <td class="check-cell" @click.stop>
            <NCheckbox
              size="small"
              :aria-label="`选择资源 ${row.resourceName}`"
              :checked="checkedIds.has(row.id)"
              @update:checked="value => emit('check', row, value)"
            />
          </td>
          <th scope="row">
            <button
              type="button"
              class="resource-name"
              :title="row.resourceName"
              :aria-label="opensChildren(row) ? `进入 ${row.resourceName} 的子项` : `查看 ${row.resourceName} 详情`"
              @click.stop="emit('open', row)"
            >
              <span class="resource-icon" aria-hidden="true">
                <IconRenderer :icon="format.icon(row) || getResourceTypeConfig(row.resourceType).icon" :font-size="16" />
              </span>
              <span class="resource-name-text">{{ row.resourceName || '未命名资源' }}</span>
              <i v-if="opensChildren(row)" class="i-lucide:chevron-right" aria-hidden="true" />
            </button>
            <small v-if="hasSearch || allClients" class="resource-meta">
              {{ [allClients && format.client(row.clientCode), hasSearch && format.parent(row)].filter(Boolean).join(' · ') }}
            </small>
          </th>
          <td class="type-cell">
            <NTag size="small" :bordered="false" :type="Number(row.resourceType) === 1 ? 'info' : 'default'">
              {{ format.type(row.resourceType) }}
            </NTag>
          </td>
          <td class="address-cell">
            <div class="resource-address" :title="format.address(row)">
              <span v-if="Number(row.resourceType) === 4 && row.apiMethod" class="resource-method">{{ row.apiMethod }}</span>
              <span>{{ format.address(row) }}</span>
            </div>
          </td>
          <td class="sort-cell" @click.stop>
            <MenuResourceSort :value="Number(row.sort) || 0" :name="row.resourceName" @commit="value => emit('sort', row, value)" />
          </td>
          <td>
            <DictTag
              :options="visibleOptions"
              :value="row.visible"
              :type="Number(row.visible) === 1 ? 'success' : 'default'"
              size="small"
              :bordered="false"
              force-tag
            />
          </td>
          <td @click.stop>
            <div class="resource-row-actions">
              <button
                type="button"
                class="resource-edit"
                data-assistant-guide="edit"
                :aria-label="`编辑 ${row.resourceName}`" @click="emit('action', 'edit', row)"
              >
                编辑
              </button>
              <NDropdown trigger="click" placement="bottom-end" :options="getMoreActionOptions(row)" @select="key => emit('action', key, row)">
                <NButton quaternary size="tiny" :aria-label="`${row.resourceName}的更多操作`" title="更多操作">
                  <template #icon>
                    <i class="i-lucide:ellipsis" aria-hidden="true" />
                  </template>
                </NButton>
              </NDropdown>
            </div>
          </td>
        </tr>
      </tbody>
    </table>
    <NEmpty
      v-if="!loading && !rows.length"
      class="resource-list-empty"
      :description="hasSearch ? '没有匹配的资源' : currentName ? `「${currentName}」下暂无子资源` : '暂无顶级资源'"
    >
      <template #icon>
        <i :class="hasSearch ? 'i-lucide:search' : 'i-lucide:folder-open'" aria-hidden="true" />
      </template>
      <template v-if="hasSearch" #extra>
        <NButton text type="primary" @click="emit('reset')">
          清除查询条件
        </NButton>
      </template>
    </NEmpty>
  </div>
</template>

<style scoped>
.resource-list-scroll {
  container-type: inline-size;
  flex: 1 1 0;
  min-height: 0;
  min-width: 0;
  overflow: auto;
  overscroll-behavior: contain;
  scrollbar-gutter: stable;
  background: var(--bg-primary);
}

.menu-resource-table {
  width: 100%;
  min-width: 640px;
  table-layout: fixed;
  border-collapse: separate;
  border-spacing: 0;
  text-align: start;
  font-size: 13px;
}

.menu-resource-table .select-col {
  width: 40px;
}
.menu-resource-table .name-col {
  width: 30%;
}
.menu-resource-table .type-col {
  width: 72px;
}
.menu-resource-table .sort-col {
  width: 70px;
}
.menu-resource-table .status-col {
  width: 66px;
}
.menu-resource-table .actions-col {
  width: 93px;
}

.menu-resource-table th,
.menu-resource-table td {
  padding: 10px;
  border-bottom: 1px solid var(--border-light);
  text-align: start;
  vertical-align: middle;
}

.menu-resource-table thead th {
  position: sticky;
  top: 0;
  z-index: 1;
  background: var(--bg-secondary);
  color: var(--text-secondary);
  font-weight: 600;
  white-space: nowrap;
}

.menu-resource-table tbody th {
  font-weight: 400;
}

.menu-resource-table .check-cell,
.menu-resource-table .sort-cell {
  text-align: center;
}

.resource-list-row:hover {
  background: var(--bg-secondary);
}

.resource-list-row.is-active,
.resource-list-row.is-checked {
  background: color-mix(in srgb, var(--primary-color, #165dff) 6%, var(--bg-primary));
}

.resource-name,
.resource-address,
.resource-row-actions {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: 8px;
}

.resource-name {
  max-width: 100%;
  padding: 0;
  border: 0;
  background: none;
  color: var(--text-primary);
  text-align: start;
  cursor: pointer;
}

.resource-name:hover {
  color: var(--primary-color, #165dff);
}

.resource-name-text,
.resource-address > span:last-child,
.resource-meta {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.resource-name > i,
.resource-icon {
  flex: none;
  color: var(--text-tertiary);
}

.resource-icon {
  display: inline-grid;
  width: 26px;
  height: 26px;
  place-items: center;
  border-radius: 4px;
  background: var(--bg-secondary);
  color: var(--primary-color, #165dff);
}

.resource-meta {
  display: block;
  margin: 3px 0 0 34px;
  font-size: 11px;
  color: var(--text-tertiary);
}

.resource-address {
  color: var(--text-secondary);
}

.resource-method {
  flex: none;
  color: var(--primary-color, #165dff);
  font-size: 11px;
}

.resource-row-actions {
  gap: 9px;
}

.resource-edit {
  padding: 3px 0;
  border: 0;
  background: none;
  color: var(--primary-color, #165dff);
  font-size: 13px;
  white-space: nowrap;
  cursor: pointer;
}

.resource-edit:hover {
  text-decoration: underline;
}

.resource-list-empty {
  padding: 42px 12px;
}

@container (max-width: 639px) {
  .menu-resource-table {
    min-width: 320px;
  }
  .menu-resource-table .name-col {
    width: auto;
  }
  .menu-resource-table th,
  .menu-resource-table td {
    padding-inline: 7px;
  }
  .menu-resource-table .address-col,
  .menu-resource-table .sort-col,
  .menu-resource-table .address-cell,
  .menu-resource-table .sort-cell {
    display: none;
  }
}

@container (max-width: 419px) {
  .menu-resource-table .type-col,
  .menu-resource-table .type-cell {
    display: none;
  }
}
</style>
