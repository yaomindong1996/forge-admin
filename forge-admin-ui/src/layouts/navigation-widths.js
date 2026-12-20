const fields = ['sidebar', 'rail', 'direct', 'panel', 'drawer']

export const navigationMobileWidth = 768

export function getNavigationWidthLimits(kind, viewport, rail = 84) {
  const limits = {
    sidebar: [200, Math.min(480, Math.floor(viewport * 0.40))],
    rail: [80, 180],
    direct: [220, 480],
    panel: [530, Math.min(860, Math.floor(viewport - rail - 24))],
    drawer: [260, Math.min(560, Math.floor(viewport * 0.72))],
  }
  return viewport > navigationMobileWidth && Object.hasOwn(limits, kind) ? limits[kind] : null
}

export function clampNavigationWidth(value, [min, max]) {
  return Math.min(max, Math.max(min, Math.round(value)))
}

export function navigationWidthStorageKey(tenantId, userId) {
  if (tenantId == null || tenantId === '' || userId == null || userId === '')
    return ''
  return `forge.navigation.widths.${encodeURIComponent(tenantId)}.${encodeURIComponent(userId)}`
}

export function parseNavigationWidths(serialized) {
  try {
    const preferences = JSON.parse(serialized)
    return Object.fromEntries(fields.flatMap((kind) => {
      const width = preferences?.[kind]
      return Number.isSafeInteger(width) && width > 0 ? [[kind, width]] : []
    }))
  }
  catch {
    return {}
  }
}
