<template>
  <aside
    class="sidebar-navigation navigation-resize-frame"
    :class="{ 'is-collapsed': appStore.collapsed, 'is-floating': floating }"
  >
    <!-- 品牌和菜单使用同一条图标及文字基准线 -->
    <SideLogo v-if="brand" />
    <SideMenu :options="options" />

    <!-- 仅菜单区滚动，下载和工具固定在底部 -->
    <RecentDownloads v-if="!appStore.collapsed || !hasTools" :compact="appStore.collapsed" docked />
    <div v-if="hasTools" class="sidebar-navigation-tools">
      <RecentDownloads v-if="appStore.collapsed" docked compact />
      <slot name="tools" />
      <MenuCollapse v-if="collapsible" />
    </div>
    <NavigationResize v-if="!appStore.collapsed && !widths.isNarrow" kind="sidebar" label="侧栏" />
  </aside>
</template>

<script setup>
import { computed, useSlots } from 'vue'
import { useAppStore } from '@/store'
import { useNavigationWidthsStore } from '@/stores/layout/navigationWidths'
import MenuCollapse from './MenuCollapse.vue'
import NavigationResize from './NavigationResize.vue'
import RecentDownloads from './RecentDownloads.vue'
import SideLogo from './SideLogo.vue'
import SideMenu from './SideMenu.vue'

const props = defineProps({
  options: Array,
  brand: { type: Boolean, default: true },
  floating: Boolean,
  collapsible: Boolean,
})
const appStore = useAppStore()
const widths = useNavigationWidthsStore()
const slots = useSlots()
const hasTools = computed(() => props.collapsible || Boolean(slots.tools))
</script>

<style scoped>
.sidebar-navigation {
  position: relative;
  z-index: 20;
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
  flex: 0 0 var(--nav-width);
  min-width: 0;
  min-height: 0;
  border-inline-end: 1px solid var(--side-menu-border-color);
  background: var(--side-menu-bg-color);
  color: var(--side-menu-text-color);
}
.sidebar-navigation.is-collapsed {
  flex-basis: var(--nav-collapsed-width);
}
.sidebar-navigation.is-floating {
  margin: 8px 0 8px 8px;
  border: 1px solid var(--side-menu-border-color);
  border-radius: 6px;
}
.sidebar-navigation-tools {
  --chrome-text: var(--side-menu-text-color);
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: space-between;
  gap: 4px;
  padding: 4px 8px;
  border-top: 1px solid var(--side-menu-border-color);
}
.sidebar-navigation-tools :deep(.menu-collapse-button) {
  width: 44px;
  height: 44px;
}
.sidebar-navigation.is-collapsed .sidebar-navigation-tools {
  flex-direction: column;
  padding-inline: 0;
}
</style>
