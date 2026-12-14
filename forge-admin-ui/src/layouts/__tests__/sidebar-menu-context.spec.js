import { describe, expect, it, vi } from 'vitest'
import { reactive, ref } from 'vue'
import { hasDownloadDock } from '@/stores/system/recentDownloadsUtils'
import { useSidebarVisibility } from '../composables/useSidebarVisibility'
import { resolveSidebarMenuContext } from '../sidebar-menu-context'

const menus = [
  { key: 'home', path: '/home', type: 'menu' },
  {
    key: 'system',
    path: '/system',
    type: 'module',
    children: [
      { key: 'user', path: '/system/user', type: 'menu' },
      { key: 'client', path: '/system/client', type: 'menu' },
    ],
  },
  { key: 'profile', path: '/profile', type: 'menu' },
]

const homeRoute = reactive({ path: '/home', query: {} })
vi.mock('vue-router', () => ({ useRoute: () => homeRoute, useRouter: () => ({}) }))
vi.mock('@/store', () => ({ usePermissionStore: () => ({ menus, allMenus: [], menuDataLoaded: true }) }))
vi.mock('@/utils', () => import('@/utils/is'))

describe('resolveSidebarMenuContext', () => {
  it('hides the sidebar for home and top-level direct menus', () => {
    expect(resolveSidebarMenuContext(menus, { path: '/' })).toBeNull()
    expect(resolveSidebarMenuContext(menus, { path: '/home' })).toBeNull()
    expect(resolveSidebarMenuContext(menus, { path: '/profile' })).toMatchObject({
      menu: menus[2],
      parent: null,
      hasParent: false,
    })
  })

  it('shows the sidebar for a nested menu', () => {
    expect(resolveSidebarMenuContext(menus, { path: '/system/user' })).toMatchObject({
      menu: menus[1].children[0],
      parent: menus[1],
      hasParent: true,
    })
  })

  it('resolves a parent from a flattened resource index', () => {
    const flattenedMenus = [
      { key: 'app-center', path: '', parentId: 0 },
      { key: 'app-overview', path: '/app-center', parentId: 'app-center' },
    ]

    expect(resolveSidebarMenuContext(flattenedMenus, { path: '/app-center' })).toMatchObject({
      menu: flattenedMenus[1],
      parent: flattenedMenus[0],
      hasParent: true,
    })
  })

  it('prefers the nested menu when a directory and child share a path', () => {
    const duplicatePathMenus = [
      { key: 'app-center-module', path: '/app-center', parentId: 0 },
      { key: 'app-center-overview', path: '/app-center', parentId: 'app-center-module' },
    ]

    expect(resolveSidebarMenuContext(duplicatePathMenus, { path: '/app-center' })).toMatchObject({
      menu: duplicatePathMenus[1],
      parent: duplicatePathMenus[0],
      hasParent: true,
    })
  })

  it('keeps the sidebar for a hidden child page with a logical parent', () => {
    expect(resolveSidebarMenuContext(menus, {
      path: '/system/user/42',
      meta: { parentKey: 'user' },
    })).toMatchObject({
      menu: menus[1].children[0],
      parent: menus[1],
      hasParent: true,
    })
  })

  it('accepts a numeric logical parent key', () => {
    const numericMenus = [{
      key: 0,
      children: [{ key: 1, path: '/system/user' }],
    }]

    expect(resolveSidebarMenuContext(numericMenus, {
      path: '/system/user/create',
      meta: { parentKey: 0 },
    })).toMatchObject({
      menu: numericMenus[0],
      hasParent: true,
    })
  })

  it('does not retain a previous menu when the current route is unknown', () => {
    expect(resolveSidebarMenuContext(menus, { path: '/unknown' })).toBeNull()
  })
})

it('顶部加侧面布局的首页定位到子菜单时，最近下载跟随侧栏，避免遮挡折叠按钮', () => {
  const layout = ref('top-side-menu')
  const { showSidebar, sideMenuOptions } = useSidebarVisibility(layout)
  const hasDock = (options = {}) => hasDownloadDock(layout.value, {
    showSidebar: showSidebar.value,
    ...options,
  })

  expect(hasDock()).toBe(false)
  homeRoute.query.menuKey = 'user'
  expect(hasDock()).toBe(true)
  expect(sideMenuOptions.value.map(item => item.key)).toEqual(['user', 'client'])
  expect(hasDock({ collapsed: true })).toBe(true)
  expect(hasDock({ narrow: true })).toBe(false)

  layout.value = 'full'
  expect(hasDock()).toBe(false)
  layout.value = 'top-side-menu'
  expect(hasDock()).toBe(true)
  homeRoute.query = {}
  expect(hasDock()).toBe(false)
})
