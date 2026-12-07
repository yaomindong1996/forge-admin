import dagre from 'dagre'

/** 按流程拓扑识别回到上游的边。先走默认出口，避免驳回支路抢占正常审批顺序。 */
export function findFeedbackEdges({ nodes, edges }) {
  const outgoing = new Map(nodes.map(node => [node.id, []]))
  for (const edge of edges) {
    if (outgoing.has(edge.target))
      outgoing.get(edge.source)?.push(edge)
  }
  const feedback = new Set()
  const visited = new Set()
  const active = new Set()

  function visit(nodeId) {
    if (visited.has(nodeId))
      return
    visited.add(nodeId)
    active.add(nodeId)
    const ordered = outgoing.get(nodeId).slice().sort((a, b) => Number(Boolean(b.isDefault)) - Number(Boolean(a.isDefault)))
    for (const edge of ordered) {
      if (active.has(edge.target))
        feedback.add(edge.id)
      else
        visit(edge.target)
    }
    active.delete(nodeId)
  }

  const start = nodes.find(node => node.nodeType === 'start')
  if (start)
    visit(start.id)
  nodes.forEach(node => visit(node.id))
  return feedback
}

/** 遇到跨层汇合时按前向边分层，避免递归树把汇合点放到某条支路上方。 */
export function layoutLayeredNodes(flow, positions, feedback, cfg) {
  const forward = flow.edges.filter(edge => !feedback.has(edge.id)
    && positions.has(edge.source) && positions.has(edge.target))
  if (forward.every(edge => positions.get(edge.source).y < positions.get(edge.target).y))
    return positions

  const graph = new dagre.graphlib.Graph()
  graph.setGraph({ rankdir: 'TB', nodesep: cfg.H_GAP, ranksep: cfg.V_GAP, marginx: cfg.MARGIN_LEFT, marginy: cfg.MARGIN_TOP })
  graph.setDefaultEdgeLabel(() => ({}))
  for (const id of positions.keys())
    graph.setNode(id, { width: cfg.NODE_WIDTH, height: cfg.NODE_HEIGHT })
  for (const edge of forward)
    graph.setEdge(edge.source, edge.target, { weight: edge.isDefault ? 2 : 1 })
  dagre.layout(graph)

  return new Map(Array.from(positions, ([id, box]) => {
    const node = graph.node(id)
    return [id, { ...box, x: node.x - box.width / 2, y: node.y - box.height / 2 }]
  }))
}
