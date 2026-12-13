<template>
  <div class="side-flyout-direct">
    <!-- 模块和筛选固定，入口区域独立滚动 -->
    <header class="side-flyout-direct-header">
      <div class="side-flyout-direct-title">
        <strong :title="label">{{ label }}</strong>
        <button class="mega-close" type="button" aria-label="关闭菜单" @click="$emit('close')">
          <i class="i-lucide:x" aria-hidden="true" />
        </button>
      </div>
      <label class="mega-menu-search">
        <i class="i-lucide:search" aria-hidden="true" />
        <input
          v-model.trim="search" type="search" :placeholder="`搜索${label}`" :aria-label="`搜索${label}菜单`"
          autocomplete="off"
        >
        <button v-if="search" type="button" aria-label="清空菜单搜索" @click="search = ''">
          <i class="i-lucide:x" aria-hidden="true" />
        </button>
      </label>
    </header>
    <div ref="menuScroll" class="side-flyout-direct-scroll">
      <WorkbenchMenuBranch v-if="items.length" :items="items" />
      <p v-else class="side-flyout-direct-empty" role="status">
        {{ search ? '没有匹配的菜单' : '暂无可访问菜单' }}
      </p>
    </div>
  </div>
</template>

<script setup>
import { useTemplateRef } from 'vue'
import WorkbenchMenuBranch from '@/layouts/business-workbench/components/WorkbenchMenuBranch.vue'
import { useNavigationListReveal } from '@/layouts/components/composables/useSideMenuPosition'

const props = defineProps({
  label: { type: String, required: true },
  items: { type: Array, required: true },
})
defineEmits(['close'])
const search = defineModel('search', { type: String, default: '' })
const menuScroll = useTemplateRef('menuScroll')
useNavigationListReveal(menuScroll, () => props.label, '[aria-current="page"]')
</script>

<style scoped>
.side-flyout-direct {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
}
.side-flyout-direct-header {
  flex: 0 0 auto;
  padding: 12px 12px 10px;
  border-bottom: 1px solid var(--side-menu-border-color);
}
.side-flyout-direct-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  min-width: 0;
  margin-bottom: 8px;
}
.side-flyout-direct-title strong {
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.side-flyout-direct-scroll {
  flex: 1;
  min-height: 0;
  padding: 8px 12px;
  overflow: auto;
  scrollbar-gutter: stable;
}
.side-flyout-direct-scroll :deep(.workbench-menu-branch) {
  grid-template-columns: minmax(0, 1fr);
}
.side-flyout-direct-empty {
  padding: 8px 0;
  text-align: center;
}
</style>
