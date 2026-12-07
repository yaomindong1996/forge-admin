/**
 * useFlowDesigner 的私有工具函数
 *
 * 拆出来便于：
 * 1. useFlowDesigner.js 主体精简
 * 2. 单元测试直接 import 验证算法（deleteGateway / deletePlain）
 */

const GATEWAY_TYPES = new Set(['condition', 'parallel', 'inclusive'])

export function cloneJson(json) {
  return JSON.parse(JSON.stringify(json))
}

export function makeEdge(id, source, target, extras = {}) {
  return {
    id,
    source,
    target,
    bpmnElementId: id,
    conditionType: null,
    condition: '',
    isDefault: false,
    branchId: null,
    ...extras,
  }
}

export function clearDefaultFlow(json, edge, replacement = '') {
  const owner = json.nodes.find(node => node.id === edge.source)
  if (owner?.config?.defaultFlowId === edge.id)
    owner.config.defaultFlowId = replacement
}

function branchMetadata(edge) {
  return {
    condition: edge.condition,
    conditionType: edge.conditionType,
    isDefault: Boolean(edge.isDefault),
    branchId: edge.branchId,
  }
}

function edgeSignature(source, target, metadata) {
  return JSON.stringify([source, target, metadata.condition || '', metadata.conditionType || null, Boolean(metadata.isDefault)])
}

function reconnectAroundNode(json, nodeId, idGen, transferOutgoing) {
  const incoming = json.edges.filter(edge => edge.target === nodeId && edge.source !== nodeId)
  const outgoing = json.edges.filter(edge => edge.source === nodeId && edge.target !== nodeId)
  json.nodes = json.nodes.filter(node => node.id !== nodeId)
  json.edges = json.edges.filter(edge => edge.source !== nodeId && edge.target !== nodeId)
  const used = new Map(json.edges.map(edge => [edgeSignature(edge.source, edge.target, edge), edge.id]))

  for (const input of incoming) {
    let defaultReplacement = ''
    for (const output of outgoing) {
      if (input.source === output.target)
        continue
      const metadata = branchMetadata(transferOutgoing ? output : input)
      if (input.isDefault)
        metadata.isDefault = !defaultReplacement
      const key = edgeSignature(input.source, output.target, metadata)
      let replacement = used.get(key)
      if (!replacement) {
        replacement = idGen.nextEdgeId()
        used.set(key, replacement)
        json.edges.push(makeEdge(replacement, input.source, output.target, metadata))
      }
      if (input.isDefault && metadata.isDefault)
        defaultReplacement = replacement
    }
    clearDefaultFlow(json, input, defaultReplacement)
  }
}

/**
 * 删除普通节点：把入边 source 重连到出边 target（笛卡儿组合）。
 * 入边的 condition / branchId / isDefault 优先保留，避免分支链中插入的节点被删除时丢分支元数据。
 */
export function deletePlain(json, nodeId, idGen) {
  reconnectAroundNode(json, nodeId, idGen, false)
}

/**
 * 删除网关节点（软删）：只移除网关本身，保留各分支节点。
 *
 * 入边 × 出边重连；分支条件 / branchId / isDefault 取自原出边，
 * 避免删除条件网关时把分支上的审批节点一并清掉。
 */
export function deleteGateway(json, gatewayId, idGen) {
  reconnectAroundNode(json, gatewayId, idGen, true)
}

/** 流程是否处于自由布局（已有手工坐标或显式标记）。 */
export function isFreeLayout(json) {
  return Boolean(json?.config?.freeLayout)
    || (json?.nodes || []).some(n => Number.isFinite(n?.uiPosition?.x) && Number.isFinite(n?.uiPosition?.y))
}

export function markFreeLayout(json, enabled = true) {
  json.config = { ...(json.config || {}), freeLayout: Boolean(enabled) }
}

/**
 * 在自由布局下，把新节点放到锚点下方（或左右展开），避免无坐标节点飘到自动布局位置导致“分离”。
 */
export function placeNodeNearAnchor(json, nodeId, anchorId, offset = { x: 0, y: 120 }) {
  const node = json.nodes.find(n => n.id === nodeId)
  const anchor = json.nodes.find(n => n.id === anchorId)
  if (!node || !anchor?.uiPosition)
    return
  node.uiPosition = {
    x: anchor.uiPosition.x + (offset.x || 0),
    y: anchor.uiPosition.y + (offset.y || 120),
  }
}

export { GATEWAY_TYPES }
