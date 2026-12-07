import { computed, shallowRef } from 'vue'
import { layoutDesignerFlow } from '../canvas/designer-layout.js'
import {
  dockOnSidePreferCenter,
  END_INCOMING_DOCK,
  nearestDockOnBox,
  pointFromDock,
  sideCenterDock,
} from '../canvas/edge-dock.js'
import { edgePairKey } from '../canvas/edge-route.js'
import { trackCanvasPointer } from './canvas-pointer.js'

const SNAP_RADIUS = 22
const PREVIEW_EDGE_ID = Symbol('preview edge')

function distanceToBox(box, { x, y }) {
  const dx = Math.max(box.x - x, 0, x - box.x - box.width)
  const dy = Math.max(box.y - y, 0, y - box.y - box.height)
  return Math.hypot(dx, dy)
}

export function useCanvasConnections({ designer, history, layoutResult, canvasRef, clientToCanvas, freezeIfNeeded }) {
  const linking = shallowRef(null)
  const edgePairs = computed(() => new Set(designer.flowJson.value.edges.map(edge => edgePairKey(edge.source, edge.target))))
  let state = null
  let stopDrag = null
  let followPointer = null

  function positionOf(id) {
    return layoutResult.value.nodePositions.get(id)
  }

  function cancelConnect() {
    stopDrag?.()
    stopDrag = null
    if (followPointer)
      window.removeEventListener('pointermove', followPointer, true)
    followPointer = null
    state = null
    linking.value = null
  }

  function findHit(event, point) {
    const canvas = canvasRef.value
    const element = canvas?.containerRef
    const elements = document.elementsFromPoint?.(event.clientX, event.clientY) || []
    if (!element || !elements.includes(element))
      return null
    for (const item of elements) {
      const node = item.closest('.node-renderer-wrap[data-node-id]')
      if (node && element.contains(node))
        return { id: node.dataset.nodeId, side: item.closest('[data-port-side]')?.dataset.portSide }
    }
    const scale = canvas.viewport?.scale?.value || 1
    let bestDistance = SNAP_RADIUS / scale
    let hit = null
    for (const [id, box] of layoutResult.value.nodePositions) {
      if (id === state.fixedId)
        continue
      const distance = distanceToBox(box, point)
      if (distance < bestDistance) {
        bestDistance = distance
        hit = { id }
      }
    }
    return hit
  }

  function dockForHit(hit, point) {
    if (hit.side)
      return sideCenterDock(hit.side)
    if (state.mode === 'new')
      return null
    const box = positionOf(hit.id)
    const { side } = nearestDockOnBox(box, point.x, point.y)
    return dockOnSidePreferCenter(box, side, point.x, point.y)
  }

  function describeConnection(hit, point) {
    const movingSource = state.which === 'source'
    const sourceId = movingSource ? hit.id : state.fixedId
    const targetId = movingSource ? state.fixedId : hit.id
    if (sourceId === targetId)
      return { error: '请选择另一个节点' }
    const endTarget = designer.getNode(targetId)?.nodeType === 'end'
    if (designer.getNode(sourceId)?.nodeType === 'end')
      return { error: '结束节点只能接收入线' }
    if (designer.getNode(targetId)?.nodeType === 'start')
      return { error: '发起人只能连接出线' }
    const edge = state.edgeId ? designer.getEdge(state.edgeId) : null
    const isCurrent = edge?.source === sourceId && edge?.target === targetId
    if (!isCurrent && edgePairs.value.has(edgePairKey(sourceId, targetId)))
      return { error: '这两个节点之间已有连线' }
    const movingDock = dockForHit(hit, point)
    return {
      source: sourceId,
      target: targetId,
      sourceDock: movingSource ? movingDock : (state.sourceDock ?? edge?.uiSourceDock),
      targetDock: endTarget ? END_INCOMING_DOCK : (movingSource ? edge?.uiTargetDock : movingDock),
      endTarget,
    }
  }

  function fixedAnchor() {
    const points = layoutResult.value.edgePaths.get(state.edgeId)?.points
    if (points?.length)
      return state.which === 'source' ? points.at(-1) : points[0]
    return pointFromDock(positionOf(state.fixedId), state.sourceDock)
  }

  function snappedPath(connection) {
    const flow = designer.flowJson.value
    const edge = state.edgeId ? designer.getEdge(state.edgeId) : null
    const id = edge?.id ?? PREVIEW_EDGE_ID
    const sameEndpoints = edge?.source === connection.source && edge?.target === connection.target
    const candidate = {
      ...edge,
      id,
      source: connection.source,
      target: connection.target,
      isDefault: edge?.source === connection.source && Boolean(edge.isDefault),
      uiSourceDock: connection.sourceDock,
      uiTargetDock: connection.targetDock,
      uiWaypoints: sameEndpoints ? edge.uiWaypoints : [],
    }
    const nodes = flow.nodes.map((node) => {
      const box = positionOf(node.id)
      return box ? { ...node, uiPosition: { x: box.x, y: box.y, w: box.width, h: box.height } } : node
    })
    const edges = edge ? flow.edges.map(item => item.id === id ? candidate : item) : [...flow.edges, candidate]
    return layoutDesignerFlow({ ...flow, nodes, edges }).edgePaths.get(id)?.points
  }

  function follow(event) {
    const point = clientToCanvas(event.clientX, event.clientY)
    const fixed = fixedAnchor()
    if (!point || !fixed)
      return
    const hit = findHit(event, point)
    const connection = hit ? describeConnection(hit, point) : null
    const points = connection && !connection.error ? snappedPath(connection) : null
    if (points?.length >= 2) {
      linking.value = {
        ...state,
        points,
        tip: state.which === 'source' ? points[0] : points.at(-1),
        hoveredId: hit.id,
      }
      return
    }
    linking.value = { ...state, points: [fixed, point], tip: point, hoveredId: null }
  }

  function complete(hit, point) {
    if (!hit || !point)
      return
    const connection = describeConnection(hit, point)
    if (connection.error) {
      window.$message?.warning?.(connection.error)
      return
    }
    const { source, target, sourceDock, targetDock } = connection
    history.snapshot()
    freezeIfNeeded()
    if (state.mode === 'reconnect') {
      const edge = designer.getEdge(state.edgeId)
      if (edge.source === source && edge.target === target) {
        const dock = state.which === 'source' ? sourceDock : targetDock
        designer.setEdgeDock(edge.id, state.which, dock)
      }
      else {
        designer.reconnect(edge.id, source, target, { sourceDock, targetDock })
      }
    }
    else {
      designer.connectNodes(source, target, {
        uiSourceDock: sourceDock,
        uiTargetDock: targetDock,
      })
    }
    return true
  }

  function startTracking(event) {
    stopDrag = trackCanvasPointer(event, {
      move: follow,
      end: (last) => {
        const point = clientToCanvas(last.clientX, last.clientY)
        if (point && Math.hypot(last.clientX - event.clientX, last.clientY - event.clientY) >= 4)
          complete(findHit(last, point), point)
        cancelConnect()
      },
      cancel: cancelConnect,
    })
  }

  function startConnect(event, node, side, clickMode) {
    if (clickMode && state?.mode === 'new') {
      const point = clientToCanvas(event.clientX, event.clientY)
      if (node.id === state.fixedId || complete({ id: node.id, side }, point))
        cancelConnect()
      return
    }
    if (node.nodeType === 'end') {
      window.$message?.warning?.('请选择连线起点')
      return
    }
    cancelConnect()
    state = { mode: 'new', sourceId: node.id, fixedId: node.id, sourceDock: side ? sideCenterDock(side) : null }
    follow(event)
    if (clickMode) {
      followPointer = follow
      window.addEventListener('pointermove', followPointer, true)
    }
    else {
      startTracking(event)
    }
  }

  function startReconnect(event, edge, which) {
    cancelConnect()
    state = {
      mode: 'reconnect',
      edgeId: edge.id,
      which,
      fixedId: which === 'source' ? edge.target : edge.source,
    }
    follow(event)
    startTracking(event)
  }

  return { linking, startConnect, startReconnect, cancelConnect }
}
