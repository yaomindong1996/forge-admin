/**
 * 四向锚点连线：支持手动 dock（边上任意点）+ 用户拐点（自由折线）。
 */
import { resolveDockPoints, sideCenterDock } from './edge-dock.js'
import { returnDockSide, routeBetweenDocks } from './edge-route.js'

function routeDocks(source, target, opts) {
  const automaticDock = opts.reverse ? sideCenterDock(returnDockSide(source, target)) : null
  return resolveDockPoints(
    source,
    target,
    opts.sourceDock || automaticDock,
    opts.targetDock || automaticDock,
    { endTarget: Boolean(opts.endTarget) },
  )
}

/**
 * @param {{x,y,width,height}} source
 * @param {{x,y,width,height}} target
 * @param {{ lane?: number, sourceDock?: object, targetDock?: object, endTarget?: boolean }} [opts]
 */
export function buildOrthogonalPath(source, target, opts = {}) {
  if (!source || !target)
    return { points: [], type: 'orthogonal' }
  const { start, end } = routeDocks(source, target, opts)
  const points = routeBetweenDocks(start, end, source, target, opts)
  return { points, type: points.length === 2 ? 'straight' : 'orthogonal' }
}

/**
 * 带用户拐点：源锚点 → 拐点… → 目标锚点（允许斜线）。
 */
export function buildPathWithWaypoints(source, target, waypoints = [], opts = {}) {
  if (!source || !target)
    return { points: [], type: 'orthogonal' }
  const { start, end } = routeDocks(source, target, opts)
  const bends = waypoints
    .filter(p => Number.isFinite(p?.x) && Number.isFinite(p?.y))
    .map(p => ({ x: Number(p.x), y: Number(p.y) }))

  // 结束节点：拐点若绕到圆下方，丢弃重走上方正交，避免椭圆绕底
  if (opts.endTarget) {
    const below = bends.some(b => b.y > target.y + target.height * 0.5)
    if (below || !bends.length)
      return buildOrthogonalPath(source, target, opts)
  }

  if (!bends.length)
    return buildOrthogonalPath(source, target, opts)
  const points = [
    { x: start.x, y: start.y },
    ...bends,
    { x: end.x, y: end.y },
  ]
  return {
    type: points.length === 2 ? 'straight' : 'polyline',
    points,
  }
}

export function recomputeBounds(nodePositions, edgePaths) {
  let minX = Infinity
  let minY = Infinity
  let maxX = -Infinity
  let maxY = -Infinity
  for (const pos of nodePositions.values()) {
    minX = Math.min(minX, pos.x)
    minY = Math.min(minY, pos.y)
    maxX = Math.max(maxX, pos.x + pos.width)
    maxY = Math.max(maxY, pos.y + pos.height)
  }
  for (const path of edgePaths.values()) {
    for (const p of path.points || []) {
      minX = Math.min(minX, p.x)
      minY = Math.min(minY, p.y)
      maxX = Math.max(maxX, p.x)
      maxY = Math.max(maxY, p.y)
    }
  }
  if (!Number.isFinite(minX))
    return { minX: 0, minY: 0, maxX: 0, maxY: 0 }
  return { minX, minY, maxX, maxY }
}
