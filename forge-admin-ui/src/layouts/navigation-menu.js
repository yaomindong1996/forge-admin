import { findMenuIdByPath } from '@/utils/menu-utils'

export const sideMenuContext = Symbol('side-menu')

export function menuKeyText(key) {
  return key == null || Array.isArray(key) ? '' : String(key)
}

export function findMenuTrail(items, key) {
  const target = menuKeyText(key)
  if (!target)
    return []
  for (const item of items || []) {
    if ([item.key, item.id, item.routeName].some(value => menuKeyText(value) === target))
      return [item]
    const children = findMenuTrail(item.children, target)
    if (children.length)
      return [item, ...children]
  }
  return []
}

function findApplicationTrail(menus, appId) {
  if (!menuKeyText(appId))
    return []
  for (const item of menus) {
    const [path, query] = String(item.path || '').split('#')[0].split('?')
    if (path === `/app-center/app/${appId}` || new URLSearchParams(query).get('appId') === String(appId))
      return [item]
    const trail = findApplicationTrail(item.children || [], appId)
    if (trail.length)
      return [item, ...trail]
  }
  return []
}

function findParentTrail(menus, route, resourceIndex, pathKey) {
  const resources = new Map(resourceIndex.map(item => [menuKeyText(item.key ?? item.id), item]))
  const nameKey = menuKeyText(route.name)
  // 自动路由名与资源 ID 可以不同。仅路径没有匹配到可见项时，才通过隐藏资源找父级。
  const resourceKey = pathKey || resources.has(nameKey)
    ? nameKey
    : menuKeyText(findMenuIdByPath(resourceIndex, route.path))
  const currentResource = resources.get(resourceKey)
  // 隐藏详情只贡献父级线索，最终选中的入口仍须出现在授权可见树中。
  let parentKey = menuKeyText(route.meta?.parentKey ?? currentResource?.parentId)
  const visited = new Set()
  while (parentKey && !visited.has(parentKey)) {
    const trail = findMenuTrail(menus, parentKey)
    if (trail.length)
      return trail
    visited.add(parentKey)
    parentKey = menuKeyText(resources.get(parentKey)?.parentId)
  }
  return []
}

export function resolveActiveMenuTrail(menus, route, resourceIndex = []) {
  const explicitKeys = [
    route.query?.menuKey,
    route.query?.menuResourceId,
    route.meta?.menuKey,
    route.meta?.menuResourceId,
  ]
  for (const key of explicitKeys) {
    const trail = findMenuTrail(menus, key)
    if (trail.length)
      return trail
  }
  const applicationTrail = findApplicationTrail(menus, route.query?.appId)
  if (applicationTrail.length)
    return applicationTrail
  // 可见路由本身也出现在资源索引里，只有隐藏页才从索引推导父菜单。
  const indexedTree = route.meta?.parentKey != null || !findMenuTrail(menus, route.name).length ? resourceIndex : []
  const pathKey = findMenuIdByPath(menus, route.path)
  const parentTrail = findParentTrail(menus, route, indexedTree, pathKey)
  if (parentTrail.length)
    return parentTrail
  if (pathKey != null)
    return findMenuTrail(menus, pathKey)

  let pathname = route.path?.replace(/\/+$/, '') || '/'
  while (pathname.includes('/', 1)) {
    pathname = pathname.slice(0, pathname.lastIndexOf('/'))
    const trail = findMenuTrail(menus, findMenuIdByPath(menus, pathname))
    if (trail.length)
      return trail
  }
  return findMenuTrail(menus, route.name)
}
