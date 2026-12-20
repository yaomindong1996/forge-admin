export function normalizeRoutePath(path) {
  const value = String(path || '').trim()
  const [pathWithoutHash] = value.split('#')
  const [pathname] = pathWithoutHash.split('?')
  const normalized = String(pathname || '').replace(/\/+/g, '/')
  if (!normalized || normalized === '/')
    return normalized
  return normalized.startsWith('/') ? normalized : `/${normalized}`
}

/** 按路径段匹配，支持菜单里的 :param；不用动态 RegExp。 */
export function isSameRoutePath(menuPath, targetPath) {
  const normalizedMenuPath = normalizeRoutePath(menuPath)
  const normalizedTargetPath = normalizeRoutePath(targetPath)
  if (!normalizedMenuPath || !normalizedTargetPath)
    return false
  if (normalizedMenuPath === normalizedTargetPath)
    return true
  if (!normalizedMenuPath.includes(':'))
    return false
  const menuSegments = normalizedMenuPath.split('/')
  const targetSegments = normalizedTargetPath.split('/')
  if (menuSegments.length !== targetSegments.length)
    return false
  return menuSegments.every((segment, index) => {
    const targetSegment = targetSegments[index]
    if (segment.startsWith(':'))
      return Boolean(targetSegment)
    return segment === targetSegment
  })
}
