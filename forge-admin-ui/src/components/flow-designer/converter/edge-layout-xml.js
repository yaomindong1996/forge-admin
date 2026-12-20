import { normalizeDock } from '../canvas/edge-dock.js'
import { escapeXmlAttr } from './xml-escape.js'
import { getFlowableAttr } from './xml-utils.js'

const ATTRIBUTE = 'uiEdgeLayout'

function sanitizeLayout(layout) {
  const result = {}
  const source = normalizeDock(layout?.uiSourceDock)
  const target = normalizeDock(layout?.uiTargetDock)
  if (source)
    result.uiSourceDock = source
  if (target)
    result.uiTargetDock = target
  const points = layout?.uiWaypoints
  if (Array.isArray(points)) {
    const valid = points.filter(p => Number.isFinite(p?.x) && Number.isFinite(p?.y)).slice(0, 12)
    if (valid.length)
      result.uiWaypoints = valid.map(({ x, y }) => ({ x, y }))
  }
  return result
}

// 只记录用户编辑过的布局，存量 BPMN 的自动折点仍由画布重新计算。
export function readEdgeLayout(element) {
  const value = getFlowableAttr(element, ATTRIBUTE)
  if (!value)
    return {}
  try {
    return sanitizeLayout(JSON.parse(value))
  }
  catch {
    return {}
  }
}

export function writeEdgeLayout(edge) {
  const layout = sanitizeLayout(edge)
  if (!Object.keys(layout).length)
    return ''
  return `flowable:${ATTRIBUTE}="${escapeXmlAttr(JSON.stringify(layout))}"`
}
