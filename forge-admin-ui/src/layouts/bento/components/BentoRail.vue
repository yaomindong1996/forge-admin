<template>
  <div class="bento-rail">
    <!-- Logo -->
    <div class="bento-logo" title="首页">
      <TheLogo surface="sidebar" />
    </div>

    <!-- 菜单触发按钮 -->
    <button
      class="bento-menu-trigger"
      type="button"
      aria-label="打开菜单"
      title="打开菜单"
      :aria-expanded="menuDrawerVisible && !groupKey"
      @click="openDrawer()"
    >
      <i class="i-ion-menu" />
    </button>

    <!-- 顶部菜单快捷入口 -->
    <div ref="shortcutList" class="bento-quick-links">
      <button
        v-for="item in topMenus"
        :key="item.key"
        class="quick-link"
        :class="{ active: item.key === activeKey }"
        :title="item.label"
        type="button"
        :aria-label="item.label"
        :aria-expanded="item.children?.length ? menuDrawerVisible && groupKey === item.key : undefined"
        :aria-current="item.key === activeKey ? (item.children?.length ? 'true' : 'page') : undefined"
        @click="handleMenuSelect(item)"
      >
        <component :is="item.icon" v-if="item.icon" />
        <i v-else :class="item.children?.length ? 'i-lucide:folder' : 'i-lucide:file-text'" aria-hidden="true" />
        <span v-if="item.badgeText" class="forge-side-menu-badge is-corner" :class="`tone-${item.badgeTone}`">
          {{ item.badgeText }}
        </span>
      </button>
    </div>

    <!-- 底部工具栏 -->
    <div class="bento-tools">
      <RecentDownloads docked compact />
      <MessageNotification />
      <CompactLayoutTools />
    </div>

    <!-- 导航菜单抽屉 -->
    <DrawerMenu v-model:show="menuDrawerVisible" v-model:group-key="groupKey" />
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, useTemplateRef } from 'vue'
import TheLogo from '@/components/common/TheLogo.vue'
import { useMenu } from '@/composables'
import { MessageNotification } from '@/layouts/components'
import CompactLayoutTools from '@/layouts/components/CompactLayoutTools.vue'
import { useNavigationListReveal } from '@/layouts/components/composables/useSideMenuPosition'
import RecentDownloads from '@/layouts/components/RecentDownloads.vue'
import { useWorkspaceBadgeStore } from '@/stores/flow/workspaceBadgeStore'
import DrawerMenu from '../../immersive/components/DrawerMenu.vue'

const { processedMenus, activeTrail, handleMenuSelect: navigate } = useMenu()
const badges = useWorkspaceBadgeStore()
const menuDrawerVisible = ref(false)
const groupKey = ref('')
const activeKey = computed(() => activeTrail.value[0]?.key)
const shortcutList = useTemplateRef('shortcutList')
useNavigationListReveal(shortcutList, activeKey)
const topMenus = computed(() => {
  const roots = badges.attachBadges(processedMenus.value)
  const shortcuts = roots.slice(0, 8)
  const activeRoot = roots.find(item => item.key === activeKey.value)
  if (activeRoot && !shortcuts.includes(activeRoot))
    shortcuts.push(activeRoot)
  return shortcuts
})

let unsubscribe
onMounted(() => {
  unsubscribe = badges.subscribe()
})
onBeforeUnmount(() => unsubscribe?.())

function openDrawer(key = '') {
  groupKey.value = key
  menuDrawerVisible.value = true
}

function handleMenuSelect(item) {
  if (item.children?.length)
    openDrawer(item.key)
  else
    navigate(item.key, item.path)
}
</script>

<style scoped>
.bento-rail {
  width: 56px;
  height: 100dvh;
  display: flex;
  flex-direction: column;
  background: var(--side-menu-bg-color);
  border-right: 1px solid var(--side-menu-border-color);
  flex-shrink: 0;
  padding: 6px 0;
}

.bento-logo {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  margin: 2px auto 8px;
  border-radius: var(--radius-md);
  text-decoration: none;
  transition: background var(--transition-fast);
}

.bento-logo:hover {
  background: var(--bg-secondary);
}

.bento-menu-trigger {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  margin: 0 auto 8px;
  border-radius: var(--radius-md);
  cursor: pointer;
  font-size: 20px;
  color: var(--side-menu-text-color);
  padding: 0;
  border: 0;
  background: transparent;
  transition: all var(--transition-fast);
}

.bento-menu-trigger:hover {
  background: var(--side-menu-bg-color-hover);
  color: var(--side-menu-text-color-hover);
}

/* 快捷菜单 */
.bento-quick-links {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 0 9px;
  overflow-y: auto;
}

.quick-link {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  flex-shrink: 0;
  margin: 0 auto;
  border-radius: var(--radius-md);
  cursor: pointer;
  font-size: 17px;
  color: var(--side-menu-text-color);
  padding: 0;
  border: 0;
  background: transparent;
  transition: all var(--transition-fast);
}

.quick-link:hover {
  background: var(--side-menu-bg-color-hover);
  color: var(--side-menu-text-color-hover);
}

.quick-link :deep(.icon-renderer) {
  width: 20px;
  height: 20px;
}
.quick-link .is-corner {
  top: 0;
  right: 0;
}
.quick-link:focus-visible,
.bento-menu-trigger:focus-visible {
  outline: 2px solid var(--side-menu-focus-color, var(--primary-color));
  outline-offset: -2px;
}

.quick-link.active {
  background: var(--side-menu-bg-color-active);
  color: var(--side-menu-text-color-active);
}

/* 底部工具 */
.bento-tools {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  padding: 6px 0;
  flex-shrink: 0;
}

/* 通知带角标、账户带浮层；固定同一热区，不能让包装层外边距偏移中心线。 */
.bento-tools :deep(.message-notification-wrapper) {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  margin: 0;
}
.bento-tools :deep(.notification-trigger),
.bento-tools :deep(.compact-tools-trigger) {
  width: 36px;
  height: 36px;
  padding: 0;
  font-size: 20px;
  border-radius: 6px;
}
.bento-tools :deep(.notification-trigger i),
.bento-tools :deep(.compact-tools-trigger i) {
  font-size: 20px;
}
.bento-tools :deep(.notification-trigger:hover) {
  background: var(--side-menu-bg-color-hover);
}

/* 滚动条 */
.bento-quick-links::-webkit-scrollbar {
  width: 2px;
}

.bento-quick-links::-webkit-scrollbar-track {
  background: transparent;
}

.bento-quick-links::-webkit-scrollbar-thumb {
  background: var(--border-light);
  border-radius: 2px;
}
</style>
