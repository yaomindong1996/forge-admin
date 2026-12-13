import { describe, expect, it } from 'vitest'
import { findMenuItem, processMenuData } from '@/utils/menu-utils'
import { sideFlyoutPanelKind } from '../business-workbench/menu-model'
import { getSelectionOffset } from '../components/composables/useSideMenuPosition'
import { resolveActiveMenuTrail } from '../navigation-menu'

const list = { key: '2051000100753936384', path: '/sales/orders', routeName: 'Orders' }
const plan = { key: '2051000100753936385', path: '/sales/plans' }
const menus = processMenuData([
  { key: 'sales', type: 'module', children: [list, plan, { key: 'hidden', path: '/hidden', visible: 0 }] },
  { key: 'template', path: '/sales/:page' },
  { key: 'app', path: '/app-center/app/sales-test' },
])
const keys = trail => trail.map(item => item.key)

describe('后台各布局的授权路由归属', () => {
  it('有效显式键优先，未知键和无权键继续查精确路径', () => {
    expect(keys(resolveActiveMenuTrail(menus, { path: list.path, query: { menuKey: plan.key } })))
      .toEqual(['sales', plan.key])
    expect(keys(resolveActiveMenuTrail(menus, { path: list.path, query: { menuKey: 'hidden' } })))
      .toEqual(['sales', list.key])
    expect(keys(resolveActiveMenuTrail(menus, { path: '/unknown', query: { menuKey: '2051000100753936386' } })))
      .toEqual([])
    expect(findMenuItem(menus, '2051000100753936386')).toBeNull()
  })

  it('详情父键优先，其后回退动态路径、逐级路径或可见路由名', () => {
    expect(keys(resolveActiveMenuTrail(menus, { path: '/sales/custom', meta: { parentKey: plan.key } })))
      .toEqual(['sales', plan.key])
    expect(keys(resolveActiveMenuTrail(menus, { path: '/sales/custom' }))).toEqual(['template'])
    expect(keys(resolveActiveMenuTrail(menus, { path: '/sales/orders/detail/72/' }))).toEqual(['sales', list.key])
    expect(keys(resolveActiveMenuTrail(menus, { path: '/elsewhere', name: 'Orders' }))).toEqual(['sales', list.key])
    expect(keys(resolveActiveMenuTrail(menus, { path: '/elsewhere', query: { appId: 'sales-test' } }))).toEqual(['app'])
  })

  it('通过隐藏资源的父链寻找最近的可见入口', () => {
    const index = [
      { key: 'detail', path: '/private/detail', parentId: 'hidden' },
      { key: 'hidden', parentId: list.key },
    ]
    expect(keys(resolveActiveMenuTrail(menus, { path: '/private/detail', name: 'detail' }, index)))
      .toEqual(['sales', list.key])
    expect(keys(resolveActiveMenuTrail(menus, { path: '/private/detail', name: '/private/detail' }, index)))
      .toEqual(['sales', list.key])
    expect(keys(resolveActiveMenuTrail(menus, { path: '/private/detail', name: 'detail' }, [
      { key: 'detail', parentId: 'hidden' },
      { key: 'hidden', parentId: 'detail' },
    ]))).toEqual([])
  })
})

describe('导航面板形态和选中反馈', () => {
  it('只有一级直达项时为单列，任一下级目录使用双列', () => {
    expect(sideFlyoutPanelKind([{ hasChildren: false }])).toBe('direct')
    expect(sideFlyoutPanelKind([{ hasChildren: false }, { hasChildren: true }])).toBe('panel')
  })

  it('只在同宽、可见且距离不超过六行时移动选中底色', () => {
    const row = { top: 80, width: 235 }
    expect(getSelectionOffset(row, { ...row, top: 120 })).toBe(-40)
    expect(getSelectionOffset(row, { ...row, top: 320 })).toBe(-240)
    expect(getSelectionOffset(row, { ...row, top: 321 })).toBe(0)
    expect(getSelectionOffset(row, { ...row, top: 120, width: 238 })).toBe(0)
    expect(getSelectionOffset(row, { ...row, top: 120, clipped: true })).toBe(0)
    expect(getSelectionOffset(null, row)).toBe(0)
  })
})
