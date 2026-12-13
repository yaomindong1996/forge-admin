<template>
  <div class="wh-full flex flex-col">
    <!-- 演示环境提示条 -->
    <DemoBanner />

    <!-- 顶部一级菜单 -->
    <header
      class="layout-header layout-chrome-header top-layout-header flex flex-shrink-0 items-center"
    >
      <!-- 窄屏只挂载授权菜单抽屉，不压缩桌面横向菜单 -->
      <ResponsiveMenuToggle v-if="isNarrow" />
      <div class="brand-section">
        <TheLogo class="brand-logo" />
        <TheTitle class="brand-title" />
      </div>
      <PageRefresh class="header-refresh-action" />
      <TopMenu v-if="!isNarrow" class="top-menu-wrapper main-top-menu flex-1" />
      <HeaderTools class="header-actions" />
    </header>

    <!-- 主内容区域 -->
    <article class="w-full flex flex-col flex-1 overflow-hidden">
      <AppCard :bordered="false" :padding="false" class="top-layout-tab-bar px-8 py-0" shadow="none" radius="none">
        <AppTab class="w-0 flex-1" />
      </AppCard>
      <div class="layout-page-content flex-1" :class="{ 'flow-task-layout-content': isFlowTaskListPage }">
        <slot />
      </div>
    </article>
  </div>
</template>

<script setup>
import { useMediaQuery } from '@vueuse/core'
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { AppCard } from '@/components/common'
import DemoBanner from '@/components/DemoBanner.vue'
import { TheTitle } from '@/components/index.js'
import {
  AppTab,
  PageRefresh,
} from '@/layouts/components'
import HeaderTools from '@/layouts/components/HeaderTools.vue'
import ResponsiveMenuToggle from '@/layouts/components/ResponsiveMenuToggle.vue'
import { isFlowTaskListPath } from '@/utils/flow-task-layout'
import TopMenu from './components/TopMenu.vue'

const route = useRoute()
const isNarrow = useMediaQuery('(max-width: 768px)')
const isFlowTaskListPage = computed(() => isFlowTaskListPath(route.path))
</script>

<style scoped src="../components/top-navigation-layout.css"></style>
