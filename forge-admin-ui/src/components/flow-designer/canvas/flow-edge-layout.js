import { autoPickDocks, END_INCOMING_DOCK, normalizeDock, pickFreeTOnSide, sideCenterDock } from './edge-dock.js'
import { crossesBox, edgeLane, pathSegments, returnDockSide } from './edge-route.js'
import { toStoredWaypoints } from './edge-segment-edit.js'
import { buildPathWithWaypoints } from './orthogonal-path.js'

const GATEWAYS = new Set(['condition', 'parallel', 'inclusive'])
const RETURN_SPACING = 24
const COLUMN_ALIGNMENT = 32

function sanitizeWaypoints(raw) {
  if (!Array.isArray(raw))
    return []
  const list = raw.filter(point => Number.isFinite(point?.x) && Number.isFinite(point?.y))
  if (list.length <= 12)
    return list
  return toStoredWaypoints([list[0], ...list, list.at(-1)])
}

function reserveDock(occupied, node, preferred, preserve, approach) {
  if (GATEWAYS.has(node.nodeType) || node.nodeType === 'end')
    return preferred
  const key = `${node.id}:${preferred.side}`
  const slots = occupied.get(key) || []
  const horizontal = preferred.side === 'top' || preferred.side === 'bottom'
  const minGap = horizontal ? 0.12 : 0.24
  const taken = slots.some(slot => Math.abs(slot - preferred.t) < minGap)
  // 入口冲突时朝这条边来向偏移，避免在卡片前横越主线。
  const bias = horizontal ? approach : 0
  const hint = taken ? preferred.t + bias * minGap : preferred.t
  const t = preserve ? preferred.t : pickFreeTOnSide(slots, hint, minGap)
  occupied.set(key, [...slots, t])
  return { side: preferred.side, t }
}

function returnLaneFor(side, source, target, boxes, index) {
  if (side === 'bottom')
    return undefined
  const startY = Math.min(source.y, target.y)
  const endY = Math.max(source.y + source.height, target.y + target.height)
  const span = boxes.filter(box => box.y <= endY && box.y + box.height >= startY)
  const inset = RETURN_SPACING * (index + 1)
  return side === 'left'
    ? Math.min(...span.map(box => box.x)) - inset
    : Math.max(...span.map(box => box.x + box.width)) + inset
}

function centerX(box) {
  return box.x + box.width / 2
}

/** 先保留直行主线，再布置支线和回退。不同语义的边尽量分开占用端口和走线。 */
export function layoutEdgePaths(flow, positions, feedback, hasManual) {
  const paths = new Map()
  const nodes = new Map(flow.nodes.map(node => [node.id, node]))
  const occupied = new Map()
  const outgoing = new Map()
  const segments = []
  const obstacles = Array.from(positions.values())
  const routes = collectEdgeRoutes(flow.edges, positions, feedback, outgoing)

  let returns = 0
  for (const { edge, source, target, back, startIndex } of routes) {
    const bends = sanitizeWaypoints(edge.uiWaypoints)
    const sourceNode = nodes.get(edge.source)
    const targetNode = nodes.get(edge.target)
    const endTarget = targetNode.nodeType === 'end'
    const auto = automaticDocks({ source, target, back, hasManual, obstacles })
    const sourceDock = normalizeDock(edge.uiSourceDock) || auto.source
    const targetDock = endTarget ? END_INCOMING_DOCK : (normalizeDock(edge.uiTargetDock) || auto.target)
    const side = auto.source.side
    const outside = back && side !== 'bottom' ? (side === 'right' ? 1 : -1) : 0
    const targetDirection = Math.sign(centerX(target) - centerX(source))
    const opts = {
      sourceDock: reserveDock(occupied, sourceNode, sourceDock, bends.length > 0, outside || targetDirection),
      targetDock: reserveDock(occupied, targetNode, targetDock, bends.length > 0, outside || -targetDirection),
      endTarget,
      reverse: back,
      obstacles,
      lane: edgeLane(startIndex, outgoing.get(edge.source).length),
      usedSegments: segments,
      returnLane: back ? returnLaneFor(side, source, target, obstacles, returns++) : undefined,
    }
    const path = buildPathWithWaypoints(source, target, bends, opts)
    paths.set(edge.id, back ? { ...path, feedback: true } : path)
    segments.push(...pathSegments(path.points))
  }
  return paths
}

function collectEdgeRoutes(edges, positions, feedback, outgoing) {
  const routes = []

  for (const edge of edges) {
    const source = positions.get(edge.source)
    const target = positions.get(edge.target)
    if (!source || !target)
      continue
    const list = outgoing.get(edge.source) || []
    const back = feedback.has(edge.id)
    // 同列的正向边优先占用居中端口，向上接入的斜侧边再朝来向错开。
    const aligned = source.y + source.height <= target.y && Math.abs(centerX(source) - centerX(target)) <= COLUMN_ALIGNMENT
    const route = { edge, source, target, back, startIndex: list.length, aligned }
    list.push(route)
    outgoing.set(edge.source, list)
    routes.push(route)
  }
  return routes.sort((a, b) => Number(a.back) - Number(b.back) || Number(b.aligned) - Number(a.aligned))
}

function automaticDocks({ source, target, back, hasManual, obstacles }) {
  if (back) {
    const dock = sideCenterDock(returnDockSide(source, target))
    return { source: dock, target: dock }
  }
  const downwards = !hasManual && source.y + source.height <= target.y
  const { start, end } = autoPickDocks(source, target)
  return {
    source: bypassBlockedDock(source, target, downwards ? 'bottom' : start.side, obstacles),
    target: bypassBlockedDock(target, source, downwards ? 'top' : end.side, obstacles),
  }
}

function bypassBlockedDock(box, peer, side, obstacles) {
  const dx = centerX(peer) - centerX(box)
  if (!['top', 'bottom'].includes(side) || Math.abs(dx) <= box.width / 2)
    return sideCenterDock(side)
  const down = side === 'bottom'
  const point = { x: centerX(box), y: down ? box.y + box.height : box.y }
  const lead = { x: point.x, y: point.y + (down ? RETURN_SPACING : -RETURN_SPACING) }
  const blocked = obstacles.some(obstacle => obstacle !== peer && crossesBox(point, lead, obstacle))
  return sideCenterDock(blocked ? (dx < 0 ? 'left' : 'right') : side)
}
