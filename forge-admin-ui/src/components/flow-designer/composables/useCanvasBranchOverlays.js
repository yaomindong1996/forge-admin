import { computed } from 'vue'
import { crossesBox, pathSegments } from '../canvas/edge-route.js'
import { boxesOverlap } from '../canvas/node-spacing.js'
import { getNodeMenuItem } from '../constants/node-menu.js'
import { GATEWAY_TYPES } from './flow-designer-helpers.js'

function nodeCenterX(pos) {
  return pos.x + pos.width / 2
}

function branchLaneY(gatewayPos, targetPos) {
  return (gatewayPos.y + gatewayPos.height + targetPos.y) / 2
}

const CHIP_WIDTH = 132
const CHIP_HEIGHT = 24

function chipBox({ x, y }) {
  return { x: x - CHIP_WIDTH / 2, y: y - CHIP_HEIGHT / 2, width: CHIP_WIDTH, height: CHIP_HEIGHT }
}

function labelCandidates(segments, preferred, width) {
  const longest = [...segments].sort(([a, b], [c, d]) => Math.hypot(d.x - c.x, d.y - c.y) - Math.hypot(b.x - a.x, b.y - a.y))
  const onLine = []
  const beside = []
  for (const [a, b] of longest) {
    const horizontal = a.y === b.y
    for (const ratio of [0.5, 0.35, 0.65, 0.2, 0.8]) {
      const x = a.x + (b.x - a.x) * ratio
      const y = a.y + (b.y - a.y) * ratio
      onLine.push({ x, y })
      const dx = horizontal ? 0 : width / 2 + 8
      const dy = horizontal ? CHIP_HEIGHT / 2 + 6 : 0
      beside.push({ x: x - dx, y: y - dy }, { x: x + dx, y: y + dy })
      beside.push({ x: x - dx * 2, y: y - dy * 2 }, { x: x + dx * 2, y: y + dy * 2 })
    }
  }
  return [...(preferred ? [preferred] : []), ...onLine, ...beside]
}

/** 沿本边选择标签落点，避免把标签推到相邻分支的线上。 */
function branchHeaderPosition(segments, preferred, obstacles, otherSegments, width) {
  const candidates = labelCandidates(segments, preferred, width)
  const inFreeSpace = candidates.filter(position => obstacles.every(box => !boxesOverlap(chipBox(position), box, 4)))
  return inFreeSpace.find(position => otherSegments.every(([a, b]) => !crossesBox(a, b, chipBox(position))))
    ?? inFreeSpace[0] ?? candidates[0]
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
            ?? (anchorTarget ? Math.min(branchLaneY(gwPos, anchorTarget), gatewayBottomY + 24) : gatewayBottomY + 24),
        },
      })
    }
    return out
  })

  const branchHeaders = computed(() => {
    const out = []
    const { nodePositions, edgePaths, branchCards } = layoutResult.value
    const obstacles = [...nodePositions.values(), ...branchAddButtons.value.map(({ position }) => ({
      x: position.x - 9,
      y: position.y - 14,
      width: 18,
      height: 28,
    }))]
    const segmentsByEdge = Array.from(edgePaths, ([id, path]) => [id, pathSegments(path.points)])
    for (const node of designer.flowJson.value.nodes) {
      if (!GATEWAY_TYPES.has(node.nodeType))
        continue
      const outgoing = designer.getOutgoingEdges(node.id)
      for (const [index, edge] of outgoing.entries()) {
        const segments = pathSegments(edgePaths.get(edge.id)?.points)
        if (!segments.length)
          continue
        const otherSegments = segmentsByEdge.flatMap(([id, segments]) => id === edge.id ? [] : segments)
        const position = branchHeaderPosition(segments, branchCards.get(edge.id), obstacles, otherSegments, edge.isDefault ? 56 : CHIP_WIDTH)
        obstacles.push(chipBox(position))
        out.push({
          edge,
          // 条件/并行出口只是线的标注，不用大卡片冒充节点
          card: false,
          compact: true,
          index: index + 1,
          gatewayType: node.nodeType,
          position,
        })
      }
    }
    return out
  })

  return { branchHeaders, branchAddButtons }
}
