import { computed, toValue } from 'vue'
import { useRoute } from 'vue-router'
import { useMenu } from '@/composables/useMenu'
import { usePermissionStore } from '@/store'
import { resolveSidebarMenuContext } from '../sidebar-menu-context'

export function useSidebarVisibility(layout = 'full') {
  const route = useRoute()
  const permissionStore = usePermissionStore()
  const { activeTrail } = useMenu()

  const sidebarMenuContext = computed(() => {
    if (!permissionStore.menuDataLoaded)
      return null
    return resolveSidebarMenuContext(permissionStore.menus, route, activeTrail.value)
  })

  const sideMenuOptions = computed(() => activeTrail.value[0]?.children || [])
  const showSidebar = computed(() => {
    // 顶侧布局的首页也能通过 menuKey 定位模块，下载入口与侧栏都要按该模块的可见子菜单判断。
    if (toValue(layout) === 'top-side-menu')
      return sideMenuOptions.value.length > 0
    return Boolean(sidebarMenuContext.value?.hasParent)
  })

  return {
    showSidebar,
    sideMenuOptions,
    sidebarMenuContext,
  }
}
