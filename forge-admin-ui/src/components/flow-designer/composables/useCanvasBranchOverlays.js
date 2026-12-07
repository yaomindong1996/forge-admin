import { computed } from 'vue'
import { getNodeMenuItem } from '../constants/node-menu.js'
import { GATEWAY_TYPES } from './flow-designer-helpers.js'

function nodeCenterX(pos) {
  return pos.x + pos.width / 2
}

function branchLaneY(gatewayPos, targetPos) {
  return (gatewayPos.y + gatewayPos.height + targetPos.y) / 2
}

function segmentLength(a, b) {
  if (!a || !b)
    return 0
  return Math.hypot(b.x - a.x, b.y - a.y)
}

function findLongestSegment(points, predicate) {
  let best = null
  for (let i = 1; i < points.length; i += 1) {
    const a = points[i - 1]
    const b = points[i]
    if (!predicate(a, b))
      continue
    const length = segmentLength(a, b)
    if (!best || length > best.length)
      best = { a, b, length }
  }
  return best
}

function branchHeaderPosition(path, gatewayPos, targetPos) {
  const horizontal = findLongestSegment(path, (a, b) => Math.abs(a.y - b.y) < 1 && Math.abs(a.x - b.x) > 24)
  if (horizontal) {
    return {
      x: (horizontal.a.x + horizontal.b.x) / 2,
      y: horizontal.a.y - 18,
    }
  }

  const vertical = findLongestSegment(path, (a, b) => Math.abs(a.x - b.x) < 1 && Math.abs(a.y - b.y) > 24)
  if (vertical) {
    const gatewayCenterX = nodeCenterX(gatewayPos)
    const targetCenterX = nodeCenterX(targetPos)
    const labelOnLeft = Math.abs(gatewayCenterX - targetCenterX) < 1 || targetCenterX <= gatewayCenterX
    return {
      x: vertical.a.x + (labelOnLeft ? -42 : 42),
      y: (vertical.a.y + vertical.b.y) / 2,
    }
  }

  const gatewayCenterX = nodeCenterX(gatewayPos)
  const targetCenterX = nodeCenterX(targetPos)
  return {
    x: Math.abs(gatewayCenterX - targetCenterX) < 1 ? targetCenterX - 86 : (gatewayCenterX + targetCenterX) / 2,
    y: branchLaneY(gatewayPos, targetPos),
  }
}

function avoidHeaderCollision(position, placed, addButtons) {
  const next = { ...position }
  let guard = 0
  while (
    guard < 8
    && (
      placed.some(item => Math.abs(item.x - next.x) < 128 && Math.abs(item.y - next.y) < 30)
      || addButtons.some(({ position }) => Math.abs(position.x - next.x) < 64 && Math.abs(position.y - next.y) < 30)
    )
  ) {
    next.y += 30
    guard += 1
  }
  placed.push(next)
  return next
}

export function useCanvasBranchOverlays(designer, layoutResult) {
  const branchAddButtons = computed(() => {
    const out = []
    for (const node of designer.flowJson.value.nodes) {
      if (!GATEWAY_TYPES.has(node.nodeType))
        continue
      const gwPos = layoutResult.value.nodePositions.get(node.id)
      if (!gwPos)
        continue
      const outgoing = designer.getOutgoingEdges(node.id)
      const targetPositions = outgoing
        .map(edge => layoutResult.value.nodePositions.get(edge.target))
        .filter(Boolean)
      if (!targetPositions.length)
        continue
      const gatewayBottomY = gwPos.y + gwPos.height
      const downstreamTargets = targetPositions
        .filter(pos => pos.y >= gatewayBottomY)
        .sort((a, b) => a.y - b.y)
      const anchorTarget = downstreamTargets[0]
        || targetPositions
          .slice()
          .sort((a, b) => Math.abs(a.y - gatewayBottomY) - Math.abs(b.y - gatewayBottomY))[0]
      out.push({
        gatewayId: node.id,
        label: `添加${getNodeMenuItem(node.nodeType).label}`,
        position: {
          x: nodeCenterX(gwPos),
          y: layoutResult.value.branchJunctions.get(node.id)
            ?? (anchorTarget ? Math.min(branchLaneY(gwPos, anchorTarget), gatewayBottomY + 40) : gatewayBottomY + 40),
        },
      })
    }
    return out
  })

  const branchHeaders = computed(() => {
    const out = []
    const placed = []
    for (const node of designer.flowJson.value.nodes) {
      if (!GATEWAY_TYPES.has(node.nodeType))
        continue
      const gwPos = layoutResult.value.nodePositions.get(node.id)
      if (!gwPos)
        continue
      const outgoing = designer.getOutgoingEdges(node.id)
      for (const [index, edge] of outgoing.entries()) {
        const targetPos = layoutResult.value.nodePositions.get(edge.target)
        if (!targetPos)
          continue
        const cardPosition = layoutResult.value.branchCards.get(edge.id)
        const position = cardPosition || branchHeaderPosition(layoutResult.value.edgePaths.get(edge.id)?.points || [], gwPos, targetPos)
        out.push({
          edge,
          // 条件/并行出口只是线的标注，不用大卡片冒充节点
          card: false,
          compact: true,
          index: index + 1,
          gatewayType: node.nodeType,
          position: avoidHeaderCollision(position, placed, branchAddButtons.value),
        })
      }
    }
    return out
  })

  return { branchHeaders, branchAddButtons }
}
