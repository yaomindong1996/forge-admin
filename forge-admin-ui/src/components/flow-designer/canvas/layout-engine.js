import { calculateLayout as baseLayout } from '../converter/layout-algorithm.js'
import { layoutEdgePaths } from './flow-edge-layout.js'
import { findFeedbackEdges, layoutLayeredNodes } from './layered-layout.js'
import { spaceOverlappingNodes } from './node-spacing.js'
import { recomputeBounds } from './orthogonal-path.js'

const DEFAULT_OPTS = {
  NODE_WIDTH: 200,
  NODE_HEIGHT: 56,
  GATEWAY_SIZE: 44,
  // 命中盒与结束圆点一致，节点名称在盒子之外。
  END_WIDTH: 20,
  END_HEIGHT: 20,
  V_GAP: 56,
  H_GAP: 72,
  MARGIN_TOP: 56,
  MARGIN_LEFT: 240,
}

const GATEWAY_TYPES = new Set(['condition', 'parallel', 'inclusive'])

export function getCanvasNodeSize(nodeType, cfg = DEFAULT_OPTS) {
  if (GATEWAY_TYPES.has(nodeType))
    return { width: cfg.GATEWAY_SIZE, height: cfg.GATEWAY_SIZE }
  if (nodeType === 'end')
    return { width: cfg.END_WIDTH, height: cfg.END_HEIGHT }
  return { width: cfg.NODE_WIDTH, height: cfg.NODE_HEIGHT }
}

/** 先确定卡片位置，再对整张图分配连线端口和路径。 */
export function layoutFlow(flowJson, opts = {}) {
  const cfg = { ...DEFAULT_OPTS, ...opts }
  if (!Array.isArray(flowJson?.nodes) || !flowJson.nodes.length) {
    return {
      nodePositions: new Map(),
      edgePaths: new Map(),
      canvasBounds: { minX: 0, minY: 0, maxX: 0, maxY: 0 },
    }
  }

  const feedback = findFeedbackEdges(flowJson)
  const unplaced = flowJson.nodes.filter(node => !hasUiPosition(node))
  const hasManual = unplaced.length < flowJson.nodes.length
  const initialPositions = unplaced.length ? baseLayout(flowJson, cfg).nodePositions : new Map()
  const positions = hasManual ? initialPositions : layoutLayeredNodes(flowJson, initialPositions, feedback, cfg)
  const nodePositions = new Map(flowJson.nodes.map(node => [node.id, visibleBox(node, positions.get(node.id), cfg)]))

  if (hasManual && unplaced.length)
    snapUnplacedToPredecessors(unplaced, flowJson.edges, nodePositions, feedback, cfg.V_GAP)
  spaceOverlappingNodes(nodePositions, flowJson.nodes, opts.movingNodeId)
  const edgePaths = layoutEdgePaths(flowJson, nodePositions, feedback, hasManual)
  return { nodePositions, edgePaths, canvasBounds: recomputeBounds(nodePositions, edgePaths) }
}

function hasUiPosition(node) {
  return Number.isFinite(node.uiPosition?.x) && Number.isFinite(node.uiPosition?.y)
}

function visibleBox(node, box, cfg) {
  const size = getCanvasNodeSize(node.nodeType, cfg)
  if (!hasUiPosition(node)) {
    return {
      x: box.x + (box.width - size.width) / 2,
      y: box.y + (box.height - size.height) / 2,
      ...size,
    }
  }
  const { x, y, w, h } = node.uiPosition
  // 旧 BPMN 将结束点按普通卡片保存，重新对齐到旧卡片中心。
  if (node.nodeType === 'end' && !(Number.isFinite(w) && w <= size.width + 8)) {
    return {
      x: x + ((Number.isFinite(w) ? w : cfg.NODE_WIDTH) - size.width) / 2,
      y: y + ((Number.isFinite(h) ? h : cfg.NODE_HEIGHT) - size.height) / 2,
      ...size,
    }
  }
  return { x, y, ...size }
}

function snapUnplacedToPredecessors(nodes, edges, positions, feedback, gap) {
  const unplaced = new Set(nodes.map(node => node.id))
  for (const edge of edges) {
    const source = positions.get(edge.source)
    if (!source || feedback.has(edge.id) || !unplaced.delete(edge.target))
      continue
    const target = positions.get(edge.target)
    const y = source.y + source.height + gap
    if (Math.abs(target.y - y) <= 160 && Math.abs(target.x - source.x) <= 320)
      continue
    positions.set(edge.target, { ...target, x: source.x + (source.width - target.width) / 2, y })
  }
}
