import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { useMenu } from '@/composables/useMenu'
import { usePermissionStore } from '@/store'
import { resolveSidebarMenuContext } from '../sidebar-menu-context'

export function useSidebarVisibility() {
  const route = useRoute()
  const permissionStore = usePermissionStore()
  const { activeTrail } = useMenu()

  const sidebarMenuContext = computed(() => {
    if (!permissionStore.menuDataLoaded)
      return null
    return resolveSidebarMenuContext(permissionStore.menus, route, activeTrail.value)
  })

  const showSidebar = computed(() => Boolean(sidebarMenuContext.value?.hasParent))

  return {
    showSidebar,
    sidebarMenuContext,
  }
}
