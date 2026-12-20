import { longestSegmentMidpoint } from './add-button-layout.js'
import { crossesBox, nodeClearanceBox, pathSegments } from './edge-route.js'
import { layoutFlow } from './layout-engine.js'
import { recomputeBounds } from './orthogonal-path.js'

const GATEWAY_TYPES = new Set(['condition', 'parallel', 'inclusive'])
const CHIP_HALF_HEIGHT = 12
const CHIP_GAP = 16
const BRANCH_STEM = 22

/** 同层独立分支共用分叉横梁。跨层线、回退线和手动走线沿用各自的路径。 */
export function layoutDesignerFlow(flow, { movingNodeId } = {}) {
  const gateways = (flow?.nodes || []).filter(node => GATEWAY_TYPES.has(node.nodeType))
  const layout = layoutFlow(flow, { V_GAP: gateways.length ? 84 : 72, H_GAP: 96, MARGIN_TOP: 92, movingNodeId })
  layout.branchCards = new Map()
  layout.branchJunctions = new Map()
  for (const gateway of gateways)
    layoutBranchSplit(flow, layout, gateway.id)
  layout.canvasBounds = recomputeBounds(layout.nodePositions, layout.edgePaths)
  return layout
}

function layoutBranchSplit(flow, layout, gatewayId) {
  const edges = flow.edges.filter(edge => edge.source === gatewayId)
  const source = layout.nodePositions.get(gatewayId)
  const targets = edges.map(edge => layout.nodePositions.get(edge.target))
  if (!canUseBranchSplit(flow, layout, edges, source, targets))
    return

  const sourceX = source.x + source.width / 2
  const sourceBottom = source.y + source.height
  const junctionY = sourceBottom + BRANCH_STEM
  const cardY = junctionY + CHIP_GAP + CHIP_HALF_HEIGHT
  const paths = edges.map((edge, index) => {
    if (edge.uiSourceDock || edge.uiTargetDock || edge.uiWaypoints?.length)
      return null
    const target = targets[index]
    const targetX = target.x + target.width / 2
    return [
      { x: sourceX, y: sourceBottom },
      { x: sourceX, y: junctionY },
      { x: targetX, y: junctionY },
      { x: targetX, y: target.y },
    ]
  })
  const boxes = Array.from(layout.nodePositions.values())
  if (paths.some((points, index) => points && crossesNearbyNode(points, boxes, source, targets[index])))
    return

  if (paths.some(Boolean))
    layout.branchJunctions.set(gatewayId, junctionY)
  edges.forEach((edge, index) => {
    const points = paths[index]
    const position = points ? { x: points.at(-1).x, y: cardY } : longestSegmentMidpoint(layout.edgePaths.get(edge.id)?.points)
    if (position)
      layout.branchCards.set(edge.id, position)
    if (points)
      layout.edgePaths.set(edge.id, { type: 'rounded', points })
  })
}

function crossesNearbyNode(points, boxes, source, target) {
  const clearance = boxes.filter(box => box !== source && box !== target).map(nodeClearanceBox)
  return pathSegments(points).some(([a, b]) => clearance.some(box => crossesBox(a, b, box)))
}

function canUseBranchSplit(flow, layout, edges, source, targets) {
  if (!source || edges.length < 2 || targets.some(target => !target))
    return false
  const minVertical = BRANCH_STEM + CHIP_HALF_HEIGHT * 2 + CHIP_GAP * 2
  if (targets.some(target => target.y !== targets[0].y || target.y - source.y - source.height < minVertical))
    return false
  if (edges.some(edge => layout.edgePaths.get(edge.id)?.feedback || flow.edges.some(other => other !== edge && other.target === edge.target)))
    return false
  const xs = targets.map(target => target.x).sort((a, b) => a - b)
  return xs.every((x, index) => index === 0 || x - xs[index - 1] >= 148)
}
