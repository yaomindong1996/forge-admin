/**
 * 自由画布交互（对齐 bpmn.io）
 *
 * - 「连线」工具：点源 → 蓝虚线跟手 → 点目标；四边锚点可指定出边/入边
 * - 选中连线：点哪里加拐点、拖拐点改线；端点拖到节点另一边可换锚点
 */
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { computeAlignmentGuides } from '../canvas/alignment-guides.js'
import { nearestDockOnBox } from '../canvas/edge-dock.js'
import { findNearestSegment, insertBendAt, moveOrthoSegment, toStoredWaypoints } from '../canvas/edge-segment-edit.js'
import { getCanvasNodeSize } from '../canvas/layout-engine.js'
import { findClearNodePosition } from '../canvas/node-spacing.js'
import { FLOW_NODE_DRAG_TYPE, getNodeMenuItem } from '../constants/node-menu.js'
import { trackCanvasPointer } from './canvas-pointer.js'
import { useCanvasConnections } from './useCanvasConnections.js'

const ALIGN_THRESHOLD = 6
const DRAG_THRESHOLD = 4

export function useFreeCanvasInteraction({
  designer,
  history,
  layoutResult,
  canvasRef,
  draggingNodeId,
  readonly,
  onNodePlaced,
}) {
  const alignmentGuides = ref([])
  const selectedEdgeId = ref(null)
  const selectedWaypointIndex = ref(null)
  const tool = ref('select')
  let stopEdit = null
  let suppressNextNodeClick = false
  const { linking, startConnect, startReconnect, cancelConnect } = useCanvasConnections({
    designer,
    history,
    layoutResult,
    canvasRef,
    clientToCanvas,
    freezeIfNeeded,
  })

  function isReadonly() {
    return typeof readonly === 'function' ? readonly() : readonly?.value
  }

  function freezeIfNeeded() {
    designer.freezeLayoutPositions(layoutResult.value.nodePositions)
  }

  function clientToCanvas(clientX, clientY) {
    const canvas = canvasRef.value
    const el = canvas?.containerRef
    if (!canvas?.screenToCanvas || !el)
      return null
    const rect = el.getBoundingClientRect()
    return canvas.screenToCanvas(clientX - rect.left, clientY - rect.top)
  }

  function resetEdit() {
    stopEdit?.()
    stopEdit = null
    draggingNodeId.value = null
    alignmentGuides.value = []
  }

  function setTool(next) {
    tool.value = next || 'select'
    cancelConnect()
    resetEdit()
    selectedWaypointIndex.value = null
    if (next !== 'delete')
      selectedEdgeId.value = null
    if (next === 'connect')
      window.$message?.info?.('先选择起点，再选择要连接的节点')
  }

  function isReconnectDragging() {
    return linking.value?.mode === 'reconnect'
  }

  function isPrimaryPointer(event) {
    return event.button === 0 && event.isPrimary !== false
  }

  function pointerMoved(event, current) {
    return Math.hypot(current.clientX - event.clientX, current.clientY - event.clientY) >= DRAG_THRESHOLD
  }

  function beginEdit() {
    history.snapshot()
    freezeIfNeeded()
  }

  function attemptDeleteNode(node) {
    if (node.nodeType === 'start' || node.nodeType === 'end')
      return
    history.snapshot()
    try {
      designer.deleteNode(node.id)
    }
    catch (err) {
      window.$message?.warning?.(err?.message || '节点删除失败')
    }
  }

  function dragNode(event, node) {
    const position = layoutResult.value.nodePositions.get(node.id)
    const start = clientToCanvas(event.clientX, event.clientY)
    if (!start || !position)
      return
    resetEdit()
    const finish = () => {
      if (draggingNodeId.value) {
        const current = layoutResult.value.nodePositions.get(node.id)
        const others = [...layoutResult.value.nodePositions].filter(([id]) => id !== node.id).map(([, box]) => box)
        const position = findClearNodePosition(current, others)
        if (position !== current)
          designer.moveNodePosition(node.id, position)
        suppressNextNodeClick = true
      }
      resetEdit()
    }
    stopEdit = trackCanvasPointer(event, {
      move: (current) => {
        if (!draggingNodeId.value && !pointerMoved(event, current))
          return
        const point = clientToCanvas(current.clientX, current.clientY)
        if (!point)
          return
        if (!draggingNodeId.value) {
          beginEdit()
          draggingNodeId.value = node.id
        }
        const box = { ...position, x: position.x + point.x - start.x, y: position.y + point.y - start.y }
        const others = Array.from(layoutResult.value.nodePositions)
          .filter(([id]) => id !== node.id)
          .map(([id, pos]) => ({ ...pos, id }))
        const guides = computeAlignmentGuides(box, others, ALIGN_THRESHOLD)
        alignmentGuides.value = guides.lines
        designer.moveNodePosition(node.id, { x: guides.snapX ?? box.x, y: guides.snapY ?? box.y })
      },
      end: finish,
      cancel: finish,
    })
  }

  function onNodePointerDown(event, node) {
    if (isReadonly() || !node || !isPrimaryPointer(event) || linking.value?.mode === 'reconnect')
      return
    if (tool.value === 'pan' || event.target?.closest?.('.node-port, .flow-node-more, .branch-node-delete'))
      return
    suppressNextNodeClick = false
    if (tool.value === 'select' && !linking.value) {
      dragNode(event, node)
      return
    }
    event.preventDefault()
    event.stopPropagation()
    suppressNextNodeClick = true
    if (tool.value === 'delete')
      attemptDeleteNode(node)
    else if (tool.value === 'connect')
      startConnect(event, node, null, true)
  }

  /** 分支条件卡：拖动时带动该分支首个目标节点（卡位跟目标走） */
  function onBranchHeaderPointerDown(event, edge) {
    if (isReadonly() || !edge?.target || event.button !== 0)
      return
    if (tool.value === 'pan' || tool.value === 'connect' || tool.value === 'delete')
      return
    if (isReconnectDragging())
      return
    const target = designer.getNode(edge.target)
    if (!target)
      return
    onNodePointerDown(event, target)
  }

  function consumePointerClickSuppress() {
    if (!suppressNextNodeClick)
      return false
    suppressNextNodeClick = false
    return true
  }

  function onNodeClick(node) {
    if (isReadonly() || !node)
      return false
    if (suppressNextNodeClick) {
      suppressNextNodeClick = false
      return true
    }
    // 连线工具已在 pointerdown 处理，这里只拦截，避免打开配置抽屉
    if (tool.value === 'connect' || linking.value?.mode === 'new')
      return true
    return false
  }

  function startLink(event, node, side) {
    if (isReadonly() || !node || !isPrimaryPointer(event) || !['select', 'connect'].includes(tool.value))
      return
    event.preventDefault()
    event.stopPropagation()
    resetEdit()
    selectedEdgeId.value = null
    selectedWaypointIndex.value = null
    designer.selectedNodeId.value = null
    suppressNextNodeClick = true
    startConnect(event, node, side, tool.value === 'connect')
  }

  function onEndpointDown(edge, which, event) {
    if (isReadonly() || !edge?.id || !isPrimaryPointer(event) || tool.value !== 'select')
      return
    event.preventDefault()
    event.stopPropagation()
    resetEdit()
    suppressNextNodeClick = true
    startReconnect(event, edge, which)
  }

  function canEditPath(edge, event) {
    return !isReadonly() && edge?.id && isPrimaryPointer(event) && tool.value === 'select'
  }

  function currentEdgeDocks(edge) {
    const { edgePaths, nodePositions } = layoutResult.value
    const points = edgePaths.get(edge.id)?.points
    if (!points?.length)
      return {}
    const start = points[0]
    const end = points.at(-1)
    return {
      source: nearestDockOnBox(nodePositions.get(edge.source), start.x, start.y),
      target: nearestDockOnBox(nodePositions.get(edge.target), end.x, end.y),
    }
  }

  /** 以按下时的折线为基准，避免拖动时用上一帧新增的拐点继续累积。 */
  function editPath(event, edge, update, waypointIndex = null) {
    event.preventDefault()
    event.stopPropagation()
    cancelConnect()
    resetEdit()
    selectedEdgeId.value = edge.id
    selectedWaypointIndex.value = waypointIndex
    designer.selectedNodeId.value = null
    const docks = currentEdgeDocks(edge)
    let moved = false
    const finish = () => {
      stopEdit = null
    }
    stopEdit = trackCanvasPointer(event, {
      move: (current) => {
        if (!moved && !pointerMoved(event, current))
          return
        const point = clientToCanvas(current.clientX, current.clientY)
        if (!point)
          return
        if (!moved) {
          beginEdit()
          moved = true
        }
        designer.setEdgeWaypoints(edge.id, toStoredWaypoints(update(point)), docks)
      },
      end: finish,
      cancel: finish,
    })
  }

  function onEdgeHitPointerDown(edge, event) {
    if (!canEditPath(edge, event))
      return
    const point = clientToCanvas(event.clientX, event.clientY)
    const points = layoutResult.value.edgePaths.get(edge.id)?.points
    if (!point || !points?.length)
      return
    const segment = findNearestSegment(points, point.x, point.y, 18, false)
    if (!segment)
      return
    if (segment.horizontal || segment.vertical) {
      editPath(event, edge, next => moveOrthoSegment(points, segment.index, next))
      return
    }
    const bend = insertBendAt(points, point.x, point.y, 24)
    editPath(event, edge, next => bend.points.map((p, i) => i === bend.bendIndex + 1 ? next : p), bend.bendIndex)
  }

  function onBendDown(edge, bendIndex, event) {
    if (!canEditPath(edge, event) || !Number.isInteger(bendIndex))
      return
    const points = layoutResult.value.edgePaths.get(edge.id)?.points
    if (points?.length >= 3)
      editPath(event, edge, next => points.map((p, i) => i === bendIndex + 1 ? next : p), bendIndex)
  }

  function onSegmentDown(edge, segmentIndex, event) {
    if (!canEditPath(edge, event) || !Number.isInteger(segmentIndex))
      return
    const points = layoutResult.value.edgePaths.get(edge.id)?.points
    if (points?.length)
      editPath(event, edge, next => moveOrthoSegment(points, segmentIndex, next))
  }

  function onCanvasDrop(event) {
    if (isReadonly())
      return
    const type = event.dataTransfer?.getData(FLOW_NODE_DRAG_TYPE)
    if (!getNodeMenuItem(type))
      return
    const point = clientToCanvas(event.clientX, event.clientY)
    if (!point)
      return
    event.preventDefault()
    setTool('select')
    beginEdit()
    const size = getCanvasNodeSize(type)
    const box = {
      ...size,
      x: point.x - size.width / 2,
      y: point.y - size.height / 2,
    }
    const id = designer.placeNode(type, findClearNodePosition(box, layoutResult.value.nodePositions.values()))
    onNodePlaced?.(id)
  }

  function onCanvasDragOver(event) {
    if (!isReadonly() && event.dataTransfer?.types?.includes?.(FLOW_NODE_DRAG_TYPE)) {
      event.preventDefault()
      event.dataTransfer.dropEffect = 'copy'
    }
  }

  function autoLayout() {
    if (isReadonly())
      return
    history.snapshot()
    designer.clearNodePositions()
    selectedEdgeId.value = null
    selectedWaypointIndex.value = null
    cancelConnect()
  }

  function selectEdge(edge) {
    if (isReadonly() || !edge?.id || tool.value === 'connect')
      return
    if (tool.value === 'delete') {
      history.snapshot()
      try {
        designer.disconnectEdge(edge.id)
      }
      catch (err) {
        console.warn(err)
      }
      selectedEdgeId.value = null
      selectedWaypointIndex.value = null
      cancelConnect()
      return
    }
    selectedEdgeId.value = edge.id
    selectedWaypointIndex.value = null
    designer.selectedNodeId.value = null
    cancelConnect()
  }

  function clearEdgeSelection() {
    cancelConnect()
    selectedEdgeId.value = null
    selectedWaypointIndex.value = null
  }

  function removeSelectedWaypoint() {
    const edgeId = selectedEdgeId.value
    const idx = selectedWaypointIndex.value
    if (!edgeId || idx == null)
      return false
    const path = layoutResult.value.edgePaths.get(edgeId)
    if (!path?.points || path.points.length < 3)
      return false
    history.snapshot()
    const points = path.points.map(p => ({ x: p.x, y: p.y }))
    points.splice(idx + 1, 1)
    designer.setEdgeWaypoints(edgeId, toStoredWaypoints(points))
    selectedWaypointIndex.value = null
    return true
  }

  function removeSelectedEdge() {
    if (isReadonly() || !selectedEdgeId.value)
      return
    if (removeSelectedWaypoint())
      return
    history.snapshot()
    try {
      designer.disconnectEdge(selectedEdgeId.value)
    }
    catch (err) {
      console.warn(err)
    }
    finally {
      selectedEdgeId.value = null
      selectedWaypointIndex.value = null
      cancelConnect()
    }
  }

  function onKeyDown(event) {
    if (isReadonly())
      return
    if (event.target?.closest?.('input, textarea, select, [contenteditable="true"]'))
      return
    if (event.key === 'Delete' || event.key === 'Backspace') {
      if (!selectedEdgeId.value)
        return
      event.preventDefault()
      removeSelectedEdge()
    }
    if (event.key === 'Escape') {
      if (linking.value) {
        cancelConnect()
        return
      }
      clearEdgeSelection()
      resetEdit()
      if (tool.value !== 'select')
        setTool('select')
    }
  }

  onMounted(() => {
    window.addEventListener('keydown', onKeyDown)
  })
  onBeforeUnmount(() => {
    window.removeEventListener('keydown', onKeyDown)
    resetEdit()
    cancelConnect()
  })

  return {
    tool,
    setTool,
    linking,
    draggingNodeId,
    alignmentGuides,
    selectedEdgeId,
    selectedWaypointIndex,
    isReconnectDragging,
    onNodePointerDown,
    onBranchHeaderPointerDown,
    consumePointerClickSuppress,
    onNodeClick,
    startLink,
    onEndpointDown,
    onEdgeHitPointerDown,
    onBendDown,
    onSegmentDown,
    onCanvasDrop,
    onCanvasDragOver,
    autoLayout,
    selectEdge,
    clearEdgeSelection,
    removeSelectedEdge,
    cancelConnect,
  }
}
