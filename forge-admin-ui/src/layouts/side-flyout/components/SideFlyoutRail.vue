<template>
  <div
    ref="rail"
    class="side-flyout-rail"
    @keydown.esc="closeAndFocus"
  >
    <nav ref="railMenu" class="side-flyout-nav" aria-label="平台一级菜单">
      <button
        v-for="item in menus" :key="item.key" type="button" :data-menu-key="item.key"
        class="side-flyout-item"
        :class="{
          'is-active': activeRootKey === item.key,
          'is-open': store.activeMenu === item.key,
        }"
        :aria-expanded="item.children.length ? store.activeMenu === item.key : undefined"
        :aria-controls="item.children.length ? 'side-flyout-panel' : undefined"
        :aria-current="activeRootKey === item.key ? (item.children.length ? 'true' : 'page') : undefined"
        :title="item.label"
        @click="activateMenu(item)"
        @keydown.down.prevent="moveFocus($event, 1)"
        @keydown.up.prevent="moveFocus($event, -1)"
        @keydown.right.prevent="enterPanel(item)"
      >
        <span class="side-flyout-icon">
          <IconRenderer v-if="typeof item.icon === 'string' && item.icon" :icon="item.icon" :size="20" />
          <component :is="item.icon" v-else-if="item.icon" />
          <i v-else class="i-lucide:layout-grid" />
          <em v-if="item.badgeText" class="menu-count is-corner" :class="`tone-${item.badgeTone || 'muted'}`">{{ item.badgeText }}</em>
        </span>
        <span>{{ item.label }}</span>
      </button>
      <span v-if="!menus.length" class="side-flyout-empty">
        {{ permissionStore.menuDataLoaded ? '暂无可访问菜单' : '加载中' }}
      </span>
    </nav>
    <div class="side-flyout-dock">
      <RecentDownloads v-if="!appStore.collapsed" docked compact />
      <MenuCollapse />
    </div>
    <NavigationResize v-if="!store.activeMenu && !widths.isNarrow" kind="rail" label="一级栏" />
    <WorkbenchMegaPanel variant="rail" />
  </div>
</template>

<script setup>
import { onClickOutside } from '@vueuse/core'
import { nextTick, ref, useTemplateRef } from 'vue'
import IconRenderer from '@/components/IconRenderer.vue'
import WorkbenchMegaPanel from '@/layouts/business-workbench/components/WorkbenchMegaPanel.vue'
import { useWorkbenchNavigation } from '@/layouts/business-workbench/useWorkbenchNavigation'
import { MenuCollapse } from '@/layouts/components'
import { useNavigationListReveal } from '@/layouts/components/composables/useSideMenuPosition'
import NavigationResize from '@/layouts/components/NavigationResize.vue'
import RecentDownloads from '@/layouts/components/RecentDownloads.vue'
import { usePermissionStore } from '@/store'
import { useAppStore } from '@/store/modules/app'
import { useBusinessWorkbenchStore } from '@/stores/layout/businessWorkbenchStore'
import { useNavigationWidthsStore } from '@/stores/layout/navigationWidths'

const store = useBusinessWorkbenchStore()
const appStore = useAppStore()
const permissionStore = usePermissionStore()
const widths = useNavigationWidthsStore()
const { menus, activeRootKey, activateMenu } = useWorkbenchNavigation()
const rail = ref(null)
const railMenu = useTemplateRef('railMenu')

useNavigationListReveal(railMenu, activeRootKey)

onClickOutside(rail, () => store.closeMenus())

function moveFocus(event, direction) {
  const buttons = [...(rail.value?.querySelectorAll('.side-flyout-item') || [])]
  const index = buttons.indexOf(event.target)
  if (index >= 0)
    buttons[(index + direction + buttons.length) % buttons.length]?.focus()
}

async function enterPanel(item) {
  if (!item.children.length)
    return
  if (store.activeMenu !== item.key)
    store.openMenu(item.key)
  await nextTick()
  rail.value?.querySelector('#side-flyout-panel input')?.focus()
}

async function closeAndFocus(event) {
  const key = store.activeMenu
  if (!key)
    return
  event.preventDefault()
  event.stopPropagation()
  store.closeMenus()
  await nextTick()
  const button = [...(rail.value?.querySelectorAll('.side-flyout-item') || [])]
    .find(node => node.dataset.menuKey === key)
  button?.focus()
}
</script>
