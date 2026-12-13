<template>
  <div class="modern-layout navigation-sidebar-shell" :style="widths.sidebarStyle">
    <!-- 演示环境提示条 -->
    <DemoBanner />

    <!-- 侧边栏 -->
    <SidebarNavigation v-if="!isNarrow" collapsible />

    <!-- 主内容区 -->
    <article class="main-content">
      <AppHeader class="header-glass" />
      <div class="content-area cus-scroll" :class="{ 'content-area-flush': isFlowTaskListPage }">
        <slot />
      </div>
    </article>
  </div>
</template>

<script setup>
import { useMediaQuery } from '@vueuse/core'
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import DemoBanner from '@/components/DemoBanner.vue'
import SidebarNavigation from '@/layouts/components/SidebarNavigation.vue'
import { useNavigationWidthsStore } from '@/stores/layout/navigationWidths'
import { isFlowTaskListPath } from '@/utils/flow-task-layout'
import AppHeader from './header/index.vue'

const widths = useNavigationWidthsStore()
const isNarrow = useMediaQuery('(max-width: 768px)')
const route = useRoute()
const isFlowTaskListPage = computed(() => isFlowTaskListPath(route.path))
</script>

<style scoped>
.modern-layout {
  width: 100%;
  height: 100dvh;
  display: flex;
  position: relative;
  overflow: hidden;
  background: var(--bg-primary);
}

/* 主内容区 */
.main-content {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
  background: var(--bg-secondary);
}

/* 头部包裹 - 不设置大小，由内部 header 自己控制 */
.header-glass {
  flex-shrink: 0;
}

/* 内容区域 */
.content-area {
  flex: 1;
  background: var(--bg-secondary);
  overflow-x: hidden;
  overflow-y: auto;
  box-sizing: border-box;
  padding: 8px;
  min-height: 0;
}

.content-area-flush {
  overflow: hidden;
  padding: 0;
}

/* 响应式 */
@media (max-width: 768px) {
  .header-glass {
    height: 48px;
    min-height: 48px;
    padding: 0 8px 0 0;
  }
}
</style>
