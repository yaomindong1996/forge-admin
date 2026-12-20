import { describe, expect, it } from 'vitest'
import { layoutDesignerFlow } from '../../canvas/designer-layout.js'
import { convertBpmnToJson } from '../bpmn-to-json.js'
import { convertJsonToBpmn } from '../json-to-bpmn.js'
import { findElementsByLocalName, getAttr, parseBpmnXml } from '../xml-utils.js'

const DOLLAR = '$'

const SAMPLE_LINEAR = [
  '<?xml version="1.0" encoding="UTF-8"?>',
  '<bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL" xmlns:flowable="http://flowable.org/bpmn">',
  '  <bpmn:process id="Process_R" name="请假流程" isExecutable="true">',
  '    <bpmn:startEvent id="S"/>',
  `    <bpmn:userTask id="T1" name="经理审批" flowable:assignee="${DOLLAR}{deptManager}" flowable:allowReturn="true"/>`,
  '    <bpmn:endEvent id="E"/>',
  '    <bpmn:sequenceFlow id="F1" sourceRef="S" targetRef="T1"/>',
  '    <bpmn:sequenceFlow id="F2" sourceRef="T1" targetRef="E"/>',
  '  </bpmn:process>',
  '</bpmn:definitions>',
].join('\n')

it('bPMN 往返保留事件子流程配置', () => {
  const source = SAMPLE_LINEAR.replace(
    /<bpmn:userTask [^>]*\/>/,
    '<bpmn:subProcess id="T1" triggeredByEvent="true"/>',
  )
  const reloaded = convertBpmnToJson(convertJsonToBpmn(convertBpmnToJson(source)))
  expect(reloaded.nodes.find(node => node.id === 'T1')).toMatchObject({
    nodeType: 'subProcess',
    config: { triggeredByEvent: true },
  })
})

const SAMPLE_BRANCH = [
  '<?xml version="1.0" encoding="UTF-8"?>',
  '<bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL" xmlns:flowable="http://flowable.org/bpmn" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance">',
  '  <bpmn:process id="Process_R2" isExecutable="true">',
  '    <bpmn:startEvent id="S"/>',
  '    <bpmn:exclusiveGateway id="GW" default="F_else"/>',
  `    <bpmn:userTask id="T_a" flowable:assignee="${DOLLAR}{user_1001}"/>`,
  `    <bpmn:userTask id="T_b" flowable:assignee="${DOLLAR}{user_1002}"/>`,
  '    <bpmn:endEvent id="E"/>',
  '    <bpmn:sequenceFlow id="F_in" sourceRef="S" targetRef="GW"/>',
  '    <bpmn:sequenceFlow id="F_a" sourceRef="GW" targetRef="T_a">',
  `      <bpmn:conditionExpression xsi:type="bpmn:tFormalExpression">${DOLLAR}{days &gt; 3}</bpmn:conditionExpression>`,
  '    </bpmn:sequenceFlow>',
  '    <bpmn:sequenceFlow id="F_else" sourceRef="GW" targetRef="T_b"/>',
  '    <bpmn:sequenceFlow id="F_a_e" sourceRef="T_a" targetRef="E"/>',
  '    <bpmn:sequenceFlow id="F_b_e" sourceRef="T_b" targetRef="E"/>',
  '  </bpmn:process>',
  '</bpmn:definitions>',
].join('\n')

const SAMPLE_MI = [
  '<?xml version="1.0" encoding="UTF-8"?>',
  '<bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL" xmlns:flowable="http://flowable.org/bpmn">',
  '  <bpmn:process id="P_MI" isExecutable="true">',
  '    <bpmn:startEvent id="S"/>',
  `    <bpmn:userTask id="T_mi" flowable:assignee="${DOLLAR}{assignee}" flowable:candidateUsers="1,2,3">`,
  `      <bpmn:multiInstanceLoopCharacteristics isSequential="false" flowable:collection="${DOLLAR}{countersignUserList}" flowable:elementVariable="assignee">`,
  `        <bpmn:completionCondition>${DOLLAR}{nrOfCompletedInstances/nrOfInstances >= 0.6}</bpmn:completionCondition>`,
  '      </bpmn:multiInstanceLoopCharacteristics>',
  '    </bpmn:userTask>',
  '    <bpmn:endEvent id="E"/>',
  '    <bpmn:sequenceFlow id="F1" sourceRef="S" targetRef="T_mi"/>',
  '    <bpmn:sequenceFlow id="F2" sourceRef="T_mi" targetRef="E"/>',
  '  </bpmn:process>',
  '</bpmn:definitions>',
].join('\n')

function getNode(doc, localName, id) {
  return findElementsByLocalName(doc, localName).find(n => getAttr(n, 'id') === id)
}

describe('roundtrip - 线性流程语义等价', () => {
  it('节点 + 边数量 + assignee + allowReturn 保留', () => {
    const json1 = convertBpmnToJson(SAMPLE_LINEAR)
    const xml2 = convertJsonToBpmn(json1)
    const json2 = convertBpmnToJson(xml2)

    expect(json2.nodes.length).toBe(json1.nodes.length)
    expect(json2.edges.length).toBe(json1.edges.length)

    const t1 = json2.nodes.find(n => n.id === 'T1')
    expect(t1.config.assignee).toBe(`${DOLLAR}{deptManager}`)
    expect(t1.config.allowReturn).toBe(true)
  })
})

describe('roundtrip - 排他分支语义等价', () => {
  it('分支 condition / default / 网关 default 属性都保留', () => {
    const xml2 = convertJsonToBpmn(convertBpmnToJson(SAMPLE_BRANCH))
    const doc = parseBpmnXml(xml2)
    const gw = getNode(doc, 'exclusiveGateway', 'GW')
    expect(getAttr(gw, 'default')).toBe('F_else')

    const fa = getNode(doc, 'sequenceFlow', 'F_a')
    expect(fa.textContent).toContain(`${DOLLAR}{days > 3}`)

    const fe = getNode(doc, 'sequenceFlow', 'F_else')
    // default 边不应有 conditionExpression
    expect(findElementsByLocalName(fe, 'conditionExpression').length).toBe(0)
  })
})

describe('roundtrip - 会签语义等价', () => {
  it('candidateUsers + ratio 60 → ratio 60 解析回来一致', () => {
    const json1 = convertBpmnToJson(SAMPLE_MI)
    const xml2 = convertJsonToBpmn(json1)
    const json2 = convertBpmnToJson(xml2)

    const t = json2.nodes.find(n => n.id === 'T_mi')
    expect(t.config.taskType).toBe('assignee')
    expect(t.config.assignee).toBe(`${DOLLAR}{assignee}`)
    expect(t.config.multiInstanceType).toBe('parallel')
    expect(t.config.multiInstanceCollection).toBe(`${DOLLAR}{countersignUserList}`)
    expect(t.config.multiInstanceElementVariable).toBe('assignee')
    expect(t.config.completionCondition).toBe('ratio')
    expect(t.config.passRate).toBe(60)
  })

  it('all / any / ratio 在二次往返后保持一致', () => {
    const variants = ['all', 'any', 'ratio']
    for (const c of variants) {
      const json = {
        processId: 'P',
        nodes: [
          { id: 'S', nodeType: 'start', name: '', config: {} },
          { id: 'T', nodeType: 'approver', name: '', config: {
            taskType: 'candidateUsers',
            candidateUsers: ['1'],
            multiInstanceType: 'parallel',
            completionCondition: c,
            passRate: c === 'ratio' ? 70 : (c === 'all' ? 100 : null),
          } },
          { id: 'E', nodeType: 'end', name: '', config: {} },
        ],
        edges: [
          { id: 'F1', source: 'S', target: 'T' },
          { id: 'F2', source: 'T', target: 'E' },
        ],
      }
      const xml = convertJsonToBpmn(json)
      const json2 = convertBpmnToJson(xml)
      const t = json2.nodes.find(n => n.id === 'T')
      expect(t.config.completionCondition).toBe(c)
      if (c === 'ratio')
        expect(t.config.passRate).toBe(70)
    }
  })
})

describe('free-layout end marker round trip', () => {
  it('keeps the 20px end marker geometry through BPMN DI so viewers do not shift it', async () => {
    const { layoutFlow } = await import('../../canvas/layout-engine.js')
    const flow = convertBpmnToJson(SAMPLE_LINEAR)
    flow.config = { ...flow.config, freeLayout: true }
    const place = (id, uiPosition) => {
      flow.nodes.find(node => node.id === id).uiPosition = uiPosition
    }
    place('S', { x: 240, y: 92 })
    place('T1', { x: 240, y: 220 })
    place('E', { x: 330, y: 348, w: 20, h: 20 })

    const xml = convertJsonToBpmn(flow)
    const endShape = findElementsByLocalName(parseBpmnXml(xml), 'BPMNShape').find(shape => getAttr(shape, 'bpmnElement') === 'E')
    const bounds = findElementsByLocalName(endShape, 'Bounds')[0]
    expect([getAttr(bounds, 'x'), getAttr(bounds, 'y'), getAttr(bounds, 'width'), getAttr(bounds, 'height')]).toEqual(['330', '348', '20', '20'])

    const reloaded = convertBpmnToJson(xml)
    expect(reloaded.nodes.find(node => node.id === 'E').uiPosition).toEqual({ x: 330, y: 348, w: 20, h: 20 })
    const endPosition = layoutFlow(reloaded).nodePositions.get('E')
    expect(endPosition).toMatchObject({ x: 330, y: 348, width: 20, height: 20 })
  })

  it('重开已保存的流程后保留手动锚点、折线及分支条件', () => {
    const flow = convertBpmnToJson(SAMPLE_BRANCH)
    flow.config.freeLayout = true
    const layout = layoutDesignerFlow(flow)
    for (const node of flow.nodes) {
      const { x, y, width, height } = layout.nodePositions.get(node.id)
      node.uiPosition = { x, y, w: width, h: height }
    }
    const edge = flow.edges.find(item => item.id === 'F_a')
    const geometry = {
      uiSourceDock: { side: 'left', t: 0.5 },
      uiTargetDock: { side: 'top', t: 0.5 },
      uiWaypoints: [{ x: 100, y: 165 }, { x: 100, y: 220 }],
    }
    Object.assign(edge, geometry)

    const xml = convertJsonToBpmn(flow)
    const reloaded = convertBpmnToJson(xml)
    const reloadedEdge = reloaded.edges.find(item => item.id === edge.id)
    expect(reloadedEdge).toMatchObject({ ...geometry, condition: edge.condition, target: edge.target })
    expect(reloaded.edges.find(item => item.id === 'F_else').isDefault).toBe(true)
    const diagramEdge = findElementsByLocalName(parseBpmnXml(xml), 'BPMNEdge')
      .find(item => getAttr(item, 'bpmnElement') === edge.id)
    const diagramPoints = findElementsByLocalName(diagramEdge, 'waypoint')
      .map(item => ({ x: Number(getAttr(item, 'x')), y: Number(getAttr(item, 'y')) }))
    expect(diagramPoints).toEqual(layoutDesignerFlow(reloaded).edgePaths.get(edge.id).points)
  })
})
