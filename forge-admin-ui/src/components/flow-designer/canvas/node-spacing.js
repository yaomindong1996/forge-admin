const NODE_CLEARANCE = 16

export function boxesOverlap(a, b, gap = 0) {
  return a.x < b.x + b.width + gap && b.x < a.x + a.width + gap
    && a.y < b.y + b.height + gap && b.y < a.y + a.height + gap
}

/** 沿最近的一侧让开卡片，已有空位时沿用指针落点。 */
export function findClearNodePosition(box, obstacles, gap = NODE_CLEARANCE) {
  const others = Array.from(obstacles)
  const fits = candidate => others.every(other => !boxesOverlap(candidate, other, gap))
  if (fits(box))
    return box
  const candidates = others.flatMap(other => [
    { ...box, y: other.y + other.height + gap },
    { ...box, y: other.y - box.height - gap },
    { ...box, x: other.x + other.width + gap },
    { ...box, x: other.x - box.width - gap },
  ])
  const distance = candidate => Math.abs(candidate.x - box.x) + Math.abs(candidate.y - box.y)
  candidates.sort((a, b) => distance(a) - distance(b))
  return candidates.find(fits) ?? box
}

export function spaceOverlappingNodes(positions, nodes, movingNodeId) {
  // 已摆好的位置优先，再安置新增的节点。当前拖动节点允许越过其它卡片。
  const orderedNodes = [...nodes].sort((a, b) => Number(Boolean(b.uiPosition)) - Number(Boolean(a.uiPosition)))
  const placed = []
  for (const node of orderedNodes) {
    const box = positions.get(node.id)
    if (!box || node.id === movingNodeId)
      continue
    const position = placed.some(other => boxesOverlap(box, other)) ? findClearNodePosition(box, placed) : box
    positions.set(node.id, position)
    placed.push(position)
  }
}
