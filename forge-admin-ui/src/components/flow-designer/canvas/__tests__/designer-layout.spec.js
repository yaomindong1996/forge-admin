import { describe, expect, it } from 'vitest'
import { createEmptyFlow, useFlowDesigner } from '../../composables/useFlowDesigner.js'
import { layoutDesignerFlow } from '../designer-layout.js'
import { crossesBox, pathSegments } from '../edge-route.js'
import { boxesOverlap } from '../node-spacing.js'

function crowdedApproval() {
  const nodes = [
    ['S', 'start', 192, 36],
    ['A', 'approver', 192, 164],
    ['G1', 'condition', 51, 207],
    ['B', 'approver', 192, 292],
    ['C', 'approver', 153, 341],
    ['G2', 'condition', 90, 417],
    ['E', 'end', 281, 565],
    ['R', 'approver', 488, 548],
  ].map(([id, nodeType, x, y]) => ({ id, nodeType, uiPosition: { x, y, ...(nodeType === 'end' ? { w: 20, h: 20 } : {}) } }))
  const edges = [
    ['SA', 'S', 'A'],
    ['AB', 'A', 'B'],
    ['AG', 'A', 'G1'],
    ['GB', 'G1', 'B'],
    ['GC', 'G1', 'C'],
    ['BG', 'B', 'G2'],
    ['CG', 'C', 'G2'],
    ['GE', 'G2', 'E'],
    ['GR', 'G2', 'R'],
    ['RA', 'R', 'A'],
  ].map(([id, source, target]) => ({ id, source, target, isDefault: id === 'GC' || id === 'GE' }))
  return { nodes, edges }
}

describe('审批画布展示布局', () => {
  it('只为同层独立后继提供条件卡，不修改原流程及边顺序', () => {
    const designer = useFlowDesigner(createEmptyFlow())
    const gateway = designer.addNode('StartEvent_1', 'condition')
    const before = JSON.stringify(designer.flowJson.value)
    const layout = layoutDesignerFlow(designer.flowJson.value)
    const outgoing = designer.getOutgoingEdges(gateway)
    expect(layout.branchCards.size).toBe(2)
    for (const edge of outgoing) {
      const card = layout.branchCards.get(edge.id)
      const target = layout.nodePositions.get(edge.target)
      const path = layout.edgePaths.get(edge.id).points
      const junctionY = path[1].y
      const chipTop = card.y - 12
      expect(card.x).toBe(target.x + target.width / 2)
      expect(card.y + 12).toBeLessThan(target.y)
      // 横线与条件标注至少留出空隙，不能默认贴死
      expect(junctionY).toBeLessThan(chipTop - 8)
    }
    expect(JSON.stringify(designer.flowJson.value)).toBe(before)
  })

  it('多个出口共享后继时不叠放条件卡', () => {
    const flow = createEmptyFlow()
    flow.nodes.splice(1, 0, { id: 'GW', nodeType: 'condition', config: {} })
    flow.edges = [
      { id: 'F1', source: 'StartEvent_1', target: 'GW' },
      { id: 'F2', source: 'GW', target: 'EndEvent_1' },
      { id: 'F3', source: 'GW', target: 'EndEvent_1', isDefault: true },
    ]
    expect(layoutDesignerFlow(flow).branchCards.size).toBe(0)
  })

  it('自由拖拽冻结坐标后仍保留并行/条件分支卡，不退回空标签', () => {
    const designer = useFlowDesigner(createEmptyFlow())
    const gateway = designer.addNode('StartEvent_1', 'parallel')
    const layoutBefore = layoutDesignerFlow(designer.flowJson.value)
    expect(layoutBefore.branchCards.size).toBe(2)

    // 模拟拖拽其它节点后冻结全部坐标
    for (const node of designer.flowJson.value.nodes) {
      const pos = layoutBefore.nodePositions.get(node.id)
      if (pos)
        node.uiPosition = { x: pos.x, y: pos.y }
    }
    designer.flowJson.value = { ...designer.flowJson.value }

    const layoutAfter = layoutDesignerFlow(designer.flowJson.value)
    expect(layoutAfter.branchCards.size).toBe(2)
    for (const edge of designer.getOutgoingEdges(gateway)) {
      expect(layoutAfter.branchCards.get(edge.id)).toBeTruthy()
      expect(layoutAfter.edgePaths.get(edge.id).points.length).toBeGreaterThanOrEqual(3)
    }
  })

  it('自由布局横线与条件卡也保持空隙', () => {
    const designer = useFlowDesigner(createEmptyFlow())
    const gateway = designer.addNode('StartEvent_1', 'condition')
    const layoutBefore = layoutDesignerFlow(designer.flowJson.value)
    for (const node of designer.flowJson.value.nodes) {
      const pos = layoutBefore.nodePositions.get(node.id)
      if (pos)
        node.uiPosition = { x: pos.x, y: pos.y }
    }
    // 拉开网关与后继，模拟自由拖拽后仍有分叉空间
    for (const edge of designer.getOutgoingEdges(gateway)) {
      const target = designer.getNode(edge.target)
      if (target?.uiPosition)
        target.uiPosition.y += 120
    }
    designer.flowJson.value = { ...designer.flowJson.value }
    const layout = layoutDesignerFlow(designer.flowJson.value)
    for (const edge of designer.getOutgoingEdges(gateway)) {
      const card = layout.branchCards.get(edge.id)
      const path = layout.edgePaths.get(edge.id).points
      expect(card).toBeTruthy()
      expect(path[1].y).toBeLessThan(card.y - 12 - 8)
    }
  })

  it('用户拖过的分支折线不被条件卡模板覆盖', () => {
    const designer = useFlowDesigner(createEmptyFlow())
    const gateway = designer.addNode('StartEvent_1', 'condition')
    const layoutBefore = layoutDesignerFlow(designer.flowJson.value)
    for (const node of designer.flowJson.value.nodes) {
      const pos = layoutBefore.nodePositions.get(node.id)
      if (pos)
        node.uiPosition = { x: pos.x, y: pos.y }
    }
    const edge = designer.getOutgoingEdges(gateway)[0]
    edge.uiWaypoints = [
      { x: 120, y: 180 },
      { x: 260, y: 180 },
    ]
    designer.flowJson.value = { ...designer.flowJson.value }
    const layout = layoutDesignerFlow(designer.flowJson.value)
    const points = layout.edgePaths.get(edge.id).points
    expect(points.some(p => p.y === 180)).toBe(true)
    expect(layout.branchCards.get(edge.id)).toBeTruthy()
  })

  it('旧图中的分支卡片重叠会避开，互不相关的线不挤在同一段', () => {
    const flow = crowdedApproval()
    const before = JSON.stringify(flow)
    const layout = layoutDesignerFlow(flow)
    const { nodePositions, edgePaths } = layout
    expect(nodePositions.get('B')).toMatchObject(flow.nodes.find(node => node.id === 'B').uiPosition)
    expect(boxesOverlap(nodePositions.get('B'), nodePositions.get('C'))).toBe(false)
    for (const edge of flow.edges) {
      const segments = pathSegments(edgePaths.get(edge.id).points)
      const otherNodes = [...nodePositions].filter(([id]) => id !== edge.source && id !== edge.target)
      expect(segments.some(([a, b]) => otherNodes.some(([, box]) => crossesBox(a, b, box))), edge.id).toBe(false)
    }
    const branchHorizontal = pathSegments(edgePaths.get('GC').points).filter(([a, b]) => a.y === b.y)
    const approvalHorizontal = pathSegments(edgePaths.get('BG').points).filter(([a, b]) => a.y === b.y)
    expect(branchHorizontal.some(([a]) => approvalHorizontal.some(([b]) => a.y === b.y))).toBe(false)
    expect(JSON.stringify(flow)).toBe(before)
  })

  it('旧回退线与主线共用锚点时，保留对接边并留出独立入口', () => {
    const flow = crowdedApproval()
    const back = flow.edges.find(edge => edge.id === 'RA')
    back.uiSourceDock = { side: 'top', t: 0.5 }
    back.uiTargetDock = { side: 'bottom', t: 0.5 }
    const { nodePositions, edgePaths } = layoutDesignerFlow(flow)
    const approval = nodePositions.get('A')
    const rework = nodePositions.get('R')
    const main = edgePaths.get('AB').points
    const returned = edgePaths.get('RA')
    expect(main).toHaveLength(2)
    expect(returned.feedback).toBe(true)
    expect(returned.points.at(-1).y).toBe(approval.y + approval.height)
    expect(returned.points.at(-1).x - main[0].x).toBeGreaterThanOrEqual(20)
    expect(Math.max(...returned.points.map(point => point.x))).toBeGreaterThan(rework.x + rework.width)
    expect(back.uiTargetDock).toEqual({ side: 'bottom', t: 0.5 })
  })

  it('自动布局把跨层汇合排在两条支路之后，并把回退留在外侧', () => {
    const flow = crowdedApproval()
    flow.nodes.forEach(node => delete node.uiPosition)
    const { nodePositions, edgePaths } = layoutDesignerFlow(flow)
    for (const edge of flow.edges.filter(edge => edge.id !== 'RA'))
      expect(nodePositions.get(edge.target).y, edge.id).toBeGreaterThan(nodePositions.get(edge.source).y)
    const back = edgePaths.get('RA')
    const approval = nodePositions.get('A')
    expect(back.feedback).toBe(true)
    expect(back.points.at(-1).x).toBe(approval.x + approval.width)
    expect(nodePositions.get('B').y).toBe(nodePositions.get('C').y)
  })

  it.each([220, 220.5])('审批 B 到修改节点的线避开审批 A 上沿 %s 及主线', (approvalY) => {
    const nodes = [
      ['B', 'approver', 40, 30],
      ['S', 'start', 507, 52],
      ['A', 'approver', 240, approvalY],
      ['R', 'approver', 896, 192],
      ['E', 'end', 154, 413],
    ].map(([id, nodeType, x, y]) => ({ id, nodeType, uiPosition: { x, y, ...(nodeType === 'end' ? { w: 20, h: 20 } : {}) } }))
    const edges = [['SA', 'S', 'A'], ['AB', 'A', 'B'], ['BR', 'B', 'R'], ['BE', 'B', 'E'], ['RA', 'R', 'A']]
      .map(([id, source, target]) => ({ id, source, target }))
    const { nodePositions, edgePaths } = layoutDesignerFlow({ nodes, edges })
    const approval = nodePositions.get('A')
    const branch = edgePaths.get('BR').points
    const reserved = { x: approval.x - 12, y: approval.y - 12, width: approval.width + 24, height: approval.height + 24 }
    const main = ['SA', 'AB'].flatMap(id => pathSegments(edgePaths.get(id).points))
    const mainLineBounds = main.map(([a, b]) => ({
      x: Math.min(a.x, b.x) - 1,
      y: Math.min(a.y, b.y) - 1,
      width: Math.abs(a.x - b.x) + 2,
      height: Math.abs(a.y - b.y) + 2,
    }))

    expect(approval).toMatchObject({ x: 240, y: approvalY })
    expect(branch[0]).toEqual({ x: 240, y: 58 })
    expect(branch.at(-1)).toEqual({ x: 896, y: 220 })
    expect(pathSegments(branch).some(([a, b]) => crossesBox(a, b, reserved))).toBe(false)
    expect(pathSegments(branch).some(([a, b]) => mainLineBounds.some(box => crossesBox(a, b, box)))).toBe(false)
    expect(pathSegments(edgePaths.get('BE').points).some(([a, b]) => mainLineBounds.some(box => crossesBox(a, b, box)))).toBe(false)
    expect(edgePaths.get('RA').feedback).toBe(true)
  })
})
