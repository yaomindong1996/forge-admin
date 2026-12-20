function normalizeComponent(component) {
  return String(component || '').trim().replace(/^\/?(?:src\/)?views\//, '').replace(/^\//, '').replace(/\.vue$/, '')
}

export function resolveRoleFieldTarget(page, targets) {
  const component = normalizeComponent(page?.pageComponent)
  const [routePath, query] = String(page?.routePath || '').trim().split('#', 1)[0].split('?', 2)
  const configKey = /^\/?pages\/lowcode-runtime\/?$/.test(routePath)
    ? new URLSearchParams(query).get('configKey')
    : /^\/?ai\/crud-page\/([\w-]+)\/?$/.exec(routePath)?.[1]
  if (configKey)
    return targets.find(target => target.source === 'LOWCODE' && target.objectCode === configKey)
  if (!component)
    return undefined

  const matches = targets.filter(target => target.source === 'CODE' && normalizeComponent(target.pageComponent) === component)
  return matches.length === 1 ? matches[0] : undefined
}
