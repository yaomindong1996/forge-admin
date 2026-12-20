const CLEARANCE = 16
const NODE_EDGE_GAP = 12
const EDGE_CROSSING_COST = 80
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

export function returnDockSide(source, target) {
  const dx = target.x + target.width / 2 - source.x - source.width / 2
  const dy = target.y + target.height / 2 - source.y - source.height / 2
  if (Math.abs(dy) >= Math.abs(dx))
    return dx > 0 ? 'left' : 'right'
  return 'bottom'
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

export function crossesBox(a, b, box) {
  if (a.x === b.x) {
    return a.x > box.x && a.x < box.x + box.width
      && Math.max(a.y, b.y) > box.y && Math.min(a.y, b.y) < box.y + box.height
  }
  if (a.y === b.y) {
    return a.y > box.y && a.y < box.y + box.height
      && Math.max(a.x, b.x) > box.x && Math.min(a.x, b.x) < box.x + box.width
  }
  const x = [(box.x - a.x) / (b.x - a.x), (box.x + box.width - a.x) / (b.x - a.x)]
  const y = [(box.y - a.y) / (b.y - a.y), (box.y + box.height - a.y) / (b.y - a.y)]
  return Math.max(0, Math.min(...x), Math.min(...y)) < Math.min(1, Math.max(...x), Math.max(...y))
}

export function pathSegments(points = []) {
  return points.slice(1).map((point, index) => [points[index], point])
}

/** 未连接到的卡片也需要留白，给线宽、箭头和圆角留出空间。 */
export function nodeClearanceBox(box) {
  return {
    x: box.x - NODE_EDGE_GAP,
    y: box.y - NODE_EDGE_GAP,
    width: box.width + NODE_EDGE_GAP * 2,
    height: box.height + NODE_EDGE_GAP * 2,
  }
}

function horizontalCorridor(a, b, y) {
  return [{ x: a.x, y }, { x: b.x, y }]
}

function verticalCorridor(a, b, x) {
  return [{ x, y: a.y }, { x, y: b.y }]
}

function strictlyBetween(value, a, b) {
  return value > Math.min(a, b) && value < Math.max(a, b)
}

function overlapLength(a, b, c, d) {
  return Math.min(Math.max(a, b), Math.max(c, d)) - Math.max(Math.min(a, b), Math.min(c, d))
}

function edgeInterference(a, b, c, d) {
  if (a.x === b.x && c.x === d.x && Math.abs(a.x - c.x) < 1)
    return Math.max(0, overlapLength(a.y, b.y, c.y, d.y) - CLEARANCE) * 4
  if (a.y === b.y && c.y === d.y && Math.abs(a.y - c.y) < 1)
    return Math.max(0, overlapLength(a.x, b.x, c.x, d.x) - CLEARANCE) * 4
  if (a.y === b.y && c.x === d.x && strictlyBetween(c.x, a.x, b.x) && strictlyBetween(a.y, c.y, d.y))
    return EDGE_CROSSING_COST
  if (a.x === b.x && c.y === d.y && strictlyBetween(a.x, c.x, d.x) && strictlyBetween(c.y, a.y, b.y))
    return EDGE_CROSSING_COST
  return 0
}

function scoreRoute(points, boxes, clearance, usedSegments) {
  let cost = (points.length - 2) * CLEARANCE
  let blocked = 0
  let crowded = 0
  let interference = 0
  for (let i = 1; i < points.length; i += 1) {
    const a = points[i - 1]
    const b = points[i]
    cost += Math.abs(a.x - b.x) + Math.abs(a.y - b.y)
    for (const box of boxes)
      blocked += Number(crossesBox(a, b, box))
    for (const box of clearance)
      crowded += Number(crossesBox(a, b, box))
    for (const [c, d] of usedSegments)
      interference += edgeInterference(a, b, c, d)
  }
  return { points, blocked, crowded, interference, cost: cost + interference }
}

function standardRoutes(start, end, a, b, source, target, lane, reverse) {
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
  return [
    ...(reverse ? [] : dockRoutes.map(route => [start, ...route, end])),
    ...corridors.map(route => [start, a, ...route, b, end]),
    [start, a, { x: a.x, y: b.y }, b, end],
    [start, a, { x: b.x, y: a.y }, b, end],
  ]
}

function compareRoutes(a, b) {
  return a.blocked - b.blocked || a.crowded - b.crowded || a.cost - b.cost
}

function bestRoute(candidates, { start, end, reverse, boxes, clearance, usedSegments }, best = null) {
  for (const candidate of candidates) {
    const points = simplify(candidate)
    if (points.length < (reverse ? 3 : 2) || !leavesDock(start, points[1]) || !leavesDock(end, points.at(-2)))
      continue
    const score = scoreRoute(points, boxes, clearance, usedSegments)
    if (!best || compareRoutes(score, best) < 0)
      best = score
  }
  return best
}

function detours(start, end, a, b, boxes, clearance) {
  const minX = Math.min(a.x, b.x) - CLEARANCE
  const maxX = Math.max(a.x, b.x) + CLEARANCE
  const minY = Math.min(a.y, b.y) - CLEARANCE
  const maxY = Math.max(a.y, b.y) + CLEARANCE
  const xs = new Set([
    Math.min(...boxes.map(box => box.x)) - CLEARANCE,
    Math.max(...boxes.map(box => box.x + box.width)) + CLEARANCE,
  ])
  const ys = new Set([
    Math.min(...boxes.map(box => box.y)) - CLEARANCE,
    Math.max(...boxes.map(box => box.y + box.height)) + CLEARANCE,
  ])
  for (const box of clearance) {
    if (box.x > maxX || box.x + box.width < minX || box.y > maxY || box.y + box.height < minY)
      continue
    xs.add(box.x).add(box.x + box.width)
    ys.add(box.y).add(box.y + box.height)
  }
  return [
    ...Array.from(xs, x => [start, a, ...verticalCorridor(a, b, x), b, end]),
    ...Array.from(ys, y => [start, a, ...horizontalCorridor(a, b, y), b, end]),
  ]
}

function clearRoute(route) {
  return route && !route.blocked && !route.crowded
}

/** 自动连线先避开卡片及其边缘，再按长度和交叉情况选择走线。 */
export function routeBetweenDocks(start, end, source, target, { lane = 0, reverse = false, obstacles, usedSegments = [], returnLane } = {}) {
  const boxes = obstacles?.length ? obstacles : [source, target]
  const clearance = boxes.filter(box => box !== source && box !== target).map(nodeClearanceBox)
  const options = { start, end, reverse, boxes, clearance, usedSegments }
  const direct = bestRoute([[start, end]], options)
  if (clearRoute(direct) && !direct.interference)
    return direct.points

  const a = extend(start, boxes)
  const b = extend(end, boxes)
  const outside = returnLane == null ? null : bestRoute([[start, a, ...verticalCorridor(a, b, returnLane), b, end]], options)
  if (clearRoute(outside) && !outside.interference)
    return outside.points

  const candidates = standardRoutes(start, end, a, b, source, target, lane, reverse)
  let best = bestRoute(candidates, options, outside ?? direct)
  if (!clearRoute(best) || best.interference)
    best = bestRoute(detours(start, end, a, b, boxes, clearance), options, best)
  return best?.points ?? simplify([start, a, { x: a.x, y: b.y }, b, end])
}
