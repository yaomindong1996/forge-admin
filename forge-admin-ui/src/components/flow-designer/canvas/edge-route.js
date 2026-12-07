const CLEARANCE = 16
const DIRECTIONS = {
  top: { x: 0, y: -1 },
  right: { x: 1, y: 0 },
  bottom: { x: 0, y: 1 },
  left: { x: -1, y: 0 },
}

export function edgePairKey(source, target) {
  return JSON.stringify([source, target])
}

export function edgeLane(index, count) {
  return index - (count - 1) / 2
}

export function isReverseEdge(edge, source, target, edgePairs) {
  if (!edgePairs.has(edgePairKey(edge.target, edge.source)))
    return false
  const dx = source.x + source.width / 2 - target.x - target.width / 2
  const dy = source.y + source.height / 2 - target.y - target.height / 2
  return Math.sign(Math.abs(dy) > 1 ? dy : dx) > 0
    || (dx === 0 && dy === 0 && edge.source > edge.target)
}

export function returnDockSide(source, target) {
  const dx = target.x + target.width / 2 - source.x - source.width / 2
  const dy = target.y + target.height / 2 - source.y - source.height / 2
  return Math.abs(dy) >= Math.abs(dx) ? 'right' : 'bottom'
}

function nextObstacle(point, direction, boxes) {
  const axis = direction.x ? 'x' : 'y'
  const across = direction.x ? 'y' : 'x'
  const size = direction.x ? 'width' : 'height'
  const acrossSize = direction.x ? 'height' : 'width'
  const sign = direction[axis]
  let nearest = Infinity
  for (const box of boxes) {
    if (point[across] <= box[across] || point[across] >= box[across] + box[acrossSize])
      continue
    const face = sign > 0 ? box[axis] : box[axis] + box[size]
    const distance = (face - point[axis]) * sign
    if (distance > 0 && distance < nearest)
      nearest = distance
  }
  return nearest
}

function extend(point, boxes) {
  const direction = DIRECTIONS[point.side]
  // 锚点之间的空隙不足时，缩短引线，避免第一段越过邻近节点边界。
  const length = Math.min(CLEARANCE, nextObstacle(point, direction, boxes) / 2)
  return { x: point.x + length * direction.x, y: point.y + length * direction.y }
}

function samePoint(a, b) {
  return a.x === b.x && a.y === b.y
}

function sameDirection(a, b, c) {
  return (a.x === b.x && b.x === c.x && (b.y - a.y) * (c.y - b.y) >= 0)
    || (a.y === b.y && b.y === c.y && (b.x - a.x) * (c.x - b.x) >= 0)
}

function simplify(points) {
  const result = []
  for (const { x, y } of points) {
    const point = { x, y }
    const prev = result.at(-1)
    if (prev && samePoint(prev, point))
      continue
    if (result.length >= 2 && sameDirection(result.at(-2), prev, point))
      result.pop()
    result.push(point)
  }
  return result
}

function leavesDock(point, next) {
  const direction = DIRECTIONS[point.side]
  const dx = next.x - point.x
  const dy = next.y - point.y
  return dx * direction.x + dy * direction.y > 0
    && dx * direction.y === dy * direction.x
}

function crossesBox(a, b, box) {
  if (a.x === b.x) {
    return a.x > box.x && a.x < box.x + box.width
      && Math.max(a.y, b.y) > box.y && Math.min(a.y, b.y) < box.y + box.height
  }
  return a.y > box.y && a.y < box.y + box.height
    && Math.max(a.x, b.x) > box.x && Math.min(a.x, b.x) < box.x + box.width
}

function horizontalCorridor(a, b, y) {
  return [{ x: a.x, y }, { x: b.x, y }]
}

function verticalCorridor(a, b, x) {
  return [{ x, y: a.y }, { x, y: b.y }]
}

function routeCost(points, boxes) {
  let cost = (points.length - 2) * CLEARANCE
  for (let i = 1; i < points.length; i += 1) {
    const a = points[i - 1]
    const b = points[i]
    cost += Math.abs(a.x - b.x) + Math.abs(a.y - b.y)
    for (const box of boxes) {
      if (crossesBox(a, b, box))
        cost += 10000
    }
  }
  return cost
}

/** 保留指定出入方向，优先找短路径。回线单独走节点外侧，给顺向线留出点击空间。 */
export function routeBetweenDocks(start, end, source, target, { lane = 0, reverse = false, obstacles } = {}) {
  const boxes = obstacles ?? [source, target]
  if (!reverse && leavesDock(start, end) && leavesDock(end, start) && !boxes.some(box => crossesBox(start, end, box)))
    return [{ x: start.x, y: start.y }, { x: end.x, y: end.y }]

  const a = extend(start, boxes)
  const b = extend(end, boxes)
  const offset = lane * 14
  const midY = (start.y + end.y) / 2 + offset
  const midX = (start.x + end.x) / 2 + offset
  const dockRoutes = [
    horizontalCorridor(start, end, midY),
    verticalCorridor(start, end, midX),
    [{ x: start.x, y: end.y }],
    [{ x: end.x, y: start.y }],
  ]
  const minX = Math.min(source.x, target.x) - CLEARANCE
  const maxX = Math.max(source.x + source.width, target.x + target.width) + CLEARANCE
  const minY = Math.min(source.y, target.y) - CLEARANCE
  const maxY = Math.max(source.y + source.height, target.y + target.height) + CLEARANCE
  const gapX = (Math.min(source.x + source.width, target.x + target.width) + Math.max(source.x, target.x)) / 2
  const gapY = (Math.min(source.y + source.height, target.y + target.height) + Math.max(source.y, target.y)) / 2
  const corridors = [
    verticalCorridor(a, b, maxX),
    horizontalCorridor(a, b, maxY),
    verticalCorridor(a, b, minX),
    horizontalCorridor(a, b, minY),
    verticalCorridor(a, b, gapX),
    horizontalCorridor(a, b, gapY),
  ]
  const candidates = [
    ...(reverse ? [] : dockRoutes.map(route => [start, ...route, end])),
    ...corridors.map(route => [start, a, ...route, b, end]),
    [start, a, { x: a.x, y: b.y }, b, end],
    [start, a, { x: b.x, y: a.y }, b, end],
  ]
  let best
  let bestCost = Infinity
  for (const candidate of candidates) {
    const points = simplify(candidate)
    if (reverse && points.length === 2)
      continue
    if (points.length < 2 || !leavesDock(start, points[1]) || !leavesDock(end, points.at(-2)))
      continue
    const cost = routeCost(points, boxes)
    if (cost < bestCost) {
      best = points
      bestCost = cost
    }
  }
  return best ?? simplify([start, a, { x: a.x, y: b.y }, b, end])
}
