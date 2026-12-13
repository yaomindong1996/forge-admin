<template>
  <div class="navigation-sidebar-shell wh-full flex flex-col" :style="widths.sidebarStyle">
    <!-- 演示环境提示条 -->
    <DemoBanner />

    <!-- 顶部一级菜单 -->
    <header
      class="layout-header layout-chrome-header top-layout-header flex flex-shrink-0 items-center"
      :class="{ 'has-aligned-brand': showSidebar && !appStore.collapsed && !isNarrow }"
    >
      <!-- 小窗口通过同一抽屉访问全部层级，不同时展示两层桌面导航 -->
      <ResponsiveMenuToggle v-if="isNarrow" />
      <div class="brand-section">
        <TheLogo class="brand-logo" />
        <TheTitle class="brand-title" />
      </div>
      <PageRefresh class="header-refresh-action" />
      <TopMenu v-if="!isNarrow" class="top-menu-wrapper main-top-menu flex-1" />

      <HeaderTools class="header-actions" />
    </header>

    <div class="w-full flex flex-1 overflow-hidden">
      <!-- 左侧二级及以下菜单 - 只在有子菜单时显示 -->
      <SidebarNavigation
        v-if="showSidebar && !isNarrow" :options="sideMenuOptions" :brand="false" collapsible
      />

      <!-- 主内容区域 -->
      <article class="min-w-0 flex flex-col flex-1">
        <AppCard :bordered="false" :padding="false" class="top-layout-tab-bar px-8 py-0" shadow="none" radius="none">
          <AppTab class="w-0 flex-1" />
        </AppCard>
        <div class="layout-page-content flex-1" :class="{ 'flow-task-layout-content': isFlowTaskListPage }">
          <slot />
        </div>
      </article>
    </div>
  </div>
</template>

<script setup>
import { useMediaQuery } from '@vueuse/core'
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { AppCard } from '@/components/common'
import TheLogo from '@/components/common/TheLogo.vue'
import TheTitle from '@/components/common/TheTitle.vue'
import DemoBanner from '@/components/DemoBanner.vue'
import { useMenu } from '@/composables'
import {
  AppTab,
  PageRefresh,
} from '@/layouts/components'
import HeaderTools from '@/layouts/components/HeaderTools.vue'
import ResponsiveMenuToggle from '@/layouts/components/ResponsiveMenuToggle.vue'
import SidebarNavigation from '@/layouts/components/SidebarNavigation.vue'
import { useAppStore } from '@/store'
import { useNavigationWidthsStore } from '@/stores/layout/navigationWidths'
import { isFlowTaskListPath } from '@/utils/flow-task-layout'
import TopMenu from './components/TopMenu.vue'

const appStore = useAppStore()
const isNarrow = useMediaQuery('(max-width: 768px)')
const route = useRoute()
const isFlowTaskListPage = computed(() => isFlowTaskListPath(route.path))
const widths = useNavigationWidthsStore()
const { activeTrail } = useMenu()
const sideMenuOptions = computed(() => activeTrail.value[0]?.children || [])
const showSidebar = computed(() => sideMenuOptions.value.length > 0)
</script>

<style scoped src="../components/top-navigation-layout.css"></style>

<style scoped>
.brand-section {
  --top-navigation-brand-gap: 6px;
}

.has-aligned-brand .brand-section {
  flex: 0 0 calc(var(--nav-width) - 16px);
  max-width: none;
}
</style>
