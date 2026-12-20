/**
 * 市场「费用报销」完整样例应用包：
 * - 主表 + 费用明细子表
 * - 报销中心 / 全功能列表 / 发起表单 / 审批办理
 * - 业务流程草稿（提交审批 → 审批节点 → 回写状态）
 * - 内嵌审批流模型 market_expense_approval（BPMN + 导入时自动创建并发布）
 * - 可对接打印字段
 *
 * 导入方式：插件中心 / 应用中心 → 导入 .forge-app.json
 * 前提：目标环境已启用流程服务（FlowClient），否则 flowModels 会记入 warnings。
 */
import { writeFileSync, copyFileSync, mkdirSync, existsSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = dirname(fileURLToPath(import.meta.url))
const websiteRoot = join(__dirname, '../../../forge-website/forge-website-official-ui')
const website = join(websiteRoot, 'public/market/packages')
const fixtures = join(__dirname, '../src/utils/__tests__/fixtures/market')
const writeWebsite = existsSync(websiteRoot)

function field(id, componentKey, label, fieldCode, columnName, layoutSpan, extra = {}) {
  const {
    props = {},
    validation = { required: true, requiredMessage: `请填写${label}` },
    options,
  } = extra
  return {
    id,
    componentKey,
    label,
    fieldBinding: {
      mode: 'field',
      fieldCode,
      columnName,
      createIfMissing: true,
      source: 'field_asset',
    },
    props: options ? { ...props, options } : props,
    layout: { span: layoutSpan },
    validation,
    visibility: {},
  }
}

const optional = { required: false }

const expenseTypeOptions = [
  { label: '差旅费', value: 'travel' },
  { label: '交通费', value: 'transport' },
  { label: '招待费', value: 'entertainment' },
  { label: '办公费', value: 'office' },
  { label: '通讯费', value: 'telecom' },
  { label: '培训费', value: 'training' },
  { label: '其他', value: 'other' },
]

const statusOptions = [
  { label: '草稿', value: 'DRAFT' },
  { label: '已提交', value: 'SUBMITTED' },
  { label: '审批中', value: 'APPROVING' },
  { label: '已通过', value: 'APPROVED' },
  { label: '已驳回', value: 'REJECTED' },
  { label: '已取消', value: 'CANCELED' },
]

const flowStatusOptions = [
  { label: '未发起', value: 'NONE' },
  { label: '流转中', value: 'RUNNING' },
  { label: '已通过', value: 'APPROVED' },
  { label: '已驳回', value: 'REJECTED' },
  { label: '已取消', value: 'CANCELED' },
]

const currencyOptions = [
  { label: '人民币 CNY', value: 'CNY' },
  { label: '美元 USD', value: 'USD' },
  { label: '港币 HKD', value: 'HKD' },
]

const payMethodOptions = [
  { label: '银行转账', value: 'bank' },
  { label: '现金', value: 'cash' },
  { label: '冲借款', value: 'offset_loan' },
]

/** 部门主管 → 财务；处理人先落到发起人，便于样例自测（可在设计器改审批人） */
const marketExpenseApprovalBpmn = `<?xml version="1.0" encoding="UTF-8"?>
<bpmn:definitions xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                  xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                  xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
                  xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
                  xmlns:di="http://www.omg.org/spec/DD/20100524/DI"
                  xmlns:flowable="http://flowable.org/bpmn"
                  id="Definitions_market_expense_approval"
                  targetNamespace="http://forge.mdframe.com/bpmn">
  <bpmn:process id="market_expense_approval" name="费用报销审批" isExecutable="true"
                flowable:rejectStrategy="TO_END" flowable:allowSubmitterWithdraw="true">
    <bpmn:startEvent id="StartEvent_1" name="提交报销" flowable:initiator="initiator">
      <bpmn:outgoing>Flow_1</bpmn:outgoing>
    </bpmn:startEvent>
    <bpmn:userTask id="Task_manager" name="部门主管审批"
                   flowable:assignee="\${initiator}"
                   flowable:assigneeType="initiator"
                   flowable:allowApprove="true" flowable:allowReject="true"
                   flowable:allowDelegate="true" flowable:allowReturn="false"
                   flowable:allowTerminate="false" flowable:requireComment="true">
      <bpmn:incoming>Flow_1</bpmn:incoming>
      <bpmn:outgoing>Flow_2</bpmn:outgoing>
    </bpmn:userTask>
    <bpmn:userTask id="Task_finance" name="财务审批"
                   flowable:assignee="\${initiator}"
                   flowable:assigneeType="initiator"
                   flowable:allowApprove="true" flowable:allowReject="true"
                   flowable:allowDelegate="true" flowable:allowReturn="false"
                   flowable:allowTerminate="false" flowable:requireComment="true">
      <bpmn:incoming>Flow_2</bpmn:incoming>
      <bpmn:outgoing>Flow_3</bpmn:outgoing>
    </bpmn:userTask>
    <bpmn:endEvent id="EndEvent_1" name="审批结束">
      <bpmn:incoming>Flow_3</bpmn:incoming>
    </bpmn:endEvent>
    <bpmn:sequenceFlow id="Flow_1" sourceRef="StartEvent_1" targetRef="Task_manager" />
    <bpmn:sequenceFlow id="Flow_2" sourceRef="Task_manager" targetRef="Task_finance" />
    <bpmn:sequenceFlow id="Flow_3" sourceRef="Task_finance" targetRef="EndEvent_1" />
  </bpmn:process>
  <bpmndi:BPMNDiagram id="BPMNDiagram_market_expense_approval">
    <bpmndi:BPMNPlane id="BPMNPlane_market_expense_approval" bpmnElement="market_expense_approval">
      <bpmndi:BPMNShape id="StartEvent_1_di" bpmnElement="StartEvent_1">
        <dc:Bounds x="100" y="192" width="36" height="36" />
      </bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="Task_manager_di" bpmnElement="Task_manager">
        <dc:Bounds x="220" y="170" width="140" height="80" />
      </bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="Task_finance_di" bpmnElement="Task_finance">
        <dc:Bounds x="440" y="170" width="140" height="80" />
      </bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="EndEvent_1_di" bpmnElement="EndEvent_1">
        <dc:Bounds x="660" y="192" width="36" height="36" />
      </bpmndi:BPMNShape>
      <bpmndi:BPMNEdge id="Flow_1_di" bpmnElement="Flow_1">
        <di:waypoint x="136" y="210" /><di:waypoint x="220" y="210" />
      </bpmndi:BPMNEdge>
      <bpmndi:BPMNEdge id="Flow_2_di" bpmnElement="Flow_2">
        <di:waypoint x="360" y="210" /><di:waypoint x="440" y="210" />
      </bpmndi:BPMNEdge>
      <bpmndi:BPMNEdge id="Flow_3_di" bpmnElement="Flow_3">
        <di:waypoint x="580" y="210" /><di:waypoint x="660" y="210" />
      </bpmndi:BPMNEdge>
    </bpmndi:BPMNPlane>
  </bpmndi:BPMNDiagram>
</bpmn:definitions>
`

const lineFields = [
  // 外键必须进表单资产，否则动态 CRUD 写入会被 formVisible=false 字段过滤掉
  {
    ...field('cmp_line_claim_id', 'number', '报销单ID', 'claimId', 'claim_id', 12, {
      props: { placeholder: '主表记录 ID（子表台账手工维护时填写）', min: 1, step: 1 },
      validation: { required: true, requiredMessage: '请填写所属报销单 ID' },
    }),
    modelDataType: 'LONG',
  },
  field('cmp_line_item', 'input', '费用项目', 'expenseItem', 'expense_item', 12, {
    props: { placeholder: '如：高铁票 / 住宿费' },
  }),
  field('cmp_line_date', 'date', '发生日期', 'expenseDate', 'expense_date', 12, {
    props: { type: 'date', clearable: true },
  }),
  field('cmp_line_amount', 'number', '金额', 'amount', 'amount', 12, {
    props: { min: 0, step: 0.01, placeholder: '元' },
  }),
  field('cmp_line_tax', 'number', '税额', 'taxAmount', 'tax_amount', 12, {
    props: { min: 0, step: 0.01, placeholder: '无票可填 0' },
    validation: optional,
  }),
  field('cmp_line_invoice', 'input', '发票号', 'invoiceNo', 'invoice_no', 12, {
    props: { placeholder: '发票号码' },
    validation: optional,
  }),
  field('cmp_line_desc', 'textarea', '明细说明', 'lineRemark', 'line_remark', 24, {
    props: { rows: 2, placeholder: '补充说明（选填）' },
    validation: optional,
  }),
]

const formPayload = {
  schemaVersion: 1,
  formKey: 'market_expense_form',
  formName: '费用报销单',
  usage: ['create', 'edit', 'approve'],
  layout: {
    labelPlacement: 'left',
    labelAlign: 'right',
    labelWidth: '110px',
    size: 'medium',
    modalType: 'drawer',
    showFeedback: true,
    gridColumns: 2,
    rowGap: 16,
    columnGap: 16,
  },
  components: [
    field('cmp_claim_no', 'input', '报销单号', 'claimNo', 'claim_no', 12, {
      props: { placeholder: '可空，保存后系统生成或手工填写' },
      validation: optional,
    }),
    field('cmp_title', 'input', '报销标题', 'title', 'title', 12, {
      props: { placeholder: '如：3月华东差旅报销' },
    }),
    field('cmp_applicant', 'input', '申请人', 'applicantName', 'applicant_name', 12, {
      props: { placeholder: '姓名' },
    }),
    field('cmp_emp_no', 'input', '工号', 'employeeNo', 'employee_no', 12, {
      props: { placeholder: '员工工号' },
      validation: optional,
    }),
    field('cmp_dept', 'input', '所属部门', 'department', 'department', 12, {
      props: { placeholder: '部门全称' },
    }),
    field('cmp_phone', 'input', '联系电话', 'mobile', 'mobile', 12, {
      props: { placeholder: '便于财务联系' },
      validation: optional,
    }),
    field('cmp_expense_type', 'select', '费用类型', 'expenseType', 'expense_type', 12, {
      props: { placeholder: '请选择' },
      options: expenseTypeOptions,
    }),
    field('cmp_cost_center', 'input', '成本中心', 'costCenter', 'cost_center', 12, {
      props: { placeholder: '成本中心 / 预算单元' },
      validation: optional,
    }),
    field('cmp_project', 'input', '关联项目', 'projectName', 'project_name', 12, {
      props: { placeholder: '项目名称（选填）' },
      validation: optional,
    }),
    field('cmp_currency', 'select', '币种', 'currency', 'currency', 12, {
      props: { placeholder: '请选择' },
      options: currencyOptions,
    }),
    field('cmp_total', 'number', '报销合计', 'totalAmount', 'total_amount', 12, {
      props: { min: 0, step: 0.01, placeholder: '明细合计' },
    }),
    field('cmp_invoice_count', 'number', '发票张数', 'invoiceCount', 'invoice_count', 12, {
      props: { min: 0, step: 1, placeholder: '张' },
      validation: optional,
    }),
    field('cmp_occur', 'date', '费用发生日', 'occurDate', 'occur_date', 12, {
      props: { type: 'date', clearable: true },
    }),
    field('cmp_pay_method', 'select', '收款方式', 'payMethod', 'pay_method', 12, {
      props: { placeholder: '请选择' },
      options: payMethodOptions,
      validation: optional,
    }),
    field('cmp_bank', 'input', '收款账号', 'bankAccount', 'bank_account', 12, {
      props: { placeholder: '银行卡号 / 账户名' },
      validation: optional,
    }),
    field('cmp_urgent', 'select', '加急报销', 'urgentFlag', 'urgent_flag', 12, {
      props: { placeholder: '是否加急' },
      options: [
        { label: '否', value: '0' },
        { label: '是', value: '1' },
      ],
      validation: optional,
    }),
    field('cmp_reason', 'textarea', '报销事由', 'reason', 'reason', 24, {
      props: { rows: 3, placeholder: '说明业务背景、出差行程或费用用途' },
    }),
    field('cmp_status', 'select', '业务状态', 'status', 'status', 12, {
      props: { placeholder: '单据状态' },
      options: statusOptions,
      validation: optional,
    }),
    field('cmp_flow_status', 'select', '流程状态', 'flowStatus', 'flow_status', 12, {
      props: { placeholder: '审批引擎状态（独立字段）' },
      options: flowStatusOptions,
      validation: optional,
    }),
    field('cmp_approver', 'input', '当前审批人', 'currentApprover', 'current_approver', 12, {
      props: { placeholder: '审批办理时填写' },
      validation: optional,
    }),
    field('cmp_approve_remark', 'textarea', '审批意见', 'approveRemark', 'approve_remark', 24, {
      props: { rows: 2, placeholder: '通过 / 驳回说明' },
      validation: optional,
    }),
    field('cmp_remark', 'textarea', '备注', 'remark', 'remark', 24, {
      props: { rows: 2, placeholder: '补充说明（选填）' },
      validation: optional,
    }),
    {
      id: 'cmp_lines',
      componentKey: 'subTable',
      label: '费用明细',
      props: {
        header: '费用明细',
        relationKey: 'expense_lines',
        targetObjectCode: 'expense_claim_line',
        displayMode: 'inline_grid',
        allowCreate: true,
        allowSelectExisting: false,
        columns: [
          { fieldCode: 'expenseItem', fieldLabel: '费用项目' },
          { fieldCode: 'expenseDate', fieldLabel: '发生日期' },
          { fieldCode: 'amount', fieldLabel: '金额' },
          { fieldCode: 'taxAmount', fieldLabel: '税额' },
          { fieldCode: 'invoiceNo', fieldLabel: '发票号' },
          { fieldCode: 'lineRemark', fieldLabel: '明细说明' },
        ],
      },
      layout: { span: 24, align: 'left' },
      validation: { required: false },
      visibility: {},
    },
  ],
}

const masterFieldCodes = formPayload.components
  .filter(c => c.fieldBinding?.fieldCode)
  .map(c => c.fieldBinding.fieldCode)

function toModelField(c) {
  const code = c.fieldBinding.fieldCode
  // 外键 / *Id 数字字段用 LONG，避免 number 组件默认 DECIMAL 导致 1.00
  const dataType = c.modelDataType
    || (c.componentKey === 'number' && /(^id$|Id$|_id$)/.test(code)
      ? 'LONG'
      : c.componentKey === 'number'
        ? 'DECIMAL'
        : c.componentKey === 'date'
          ? 'DATE'
          : c.componentKey === 'textarea'
            ? 'TEXT'
            : 'STRING')
  return {
    fieldCode: code,
    fieldName: c.label,
    columnName: c.fieldBinding.columnName,
    dataType,
    required: !!c.validation?.required,
    formVisible: true,
  }
}

const masterModelFields = formPayload.components
  .filter(c => c.fieldBinding?.fieldCode)
  .map(toModelField)

const lineModelFields = lineFields.map(toModelField)

const lineFormPayload = {
  schemaVersion: 1,
  formKey: 'market_expense_line_form',
  formName: '费用明细',
  usage: ['create', 'edit'],
  layout: {
    labelPlacement: 'left',
    labelAlign: 'right',
    labelWidth: '100px',
    size: 'medium',
    modalType: 'drawer',
    showFeedback: true,
    gridColumns: 2,
    rowGap: 12,
    columnGap: 12,
  },
  components: lineFields,
}

const formPack = {
  kind: 'form',
  name: '费用报销表单',
  version: '1.0.0',
  payload: formPayload,
}

function objectRef(pageMode, objectCode = 'expense_claim') {
  return {
    objectCode,
    objectName: objectCode === 'expense_claim' ? '费用报销单' : '费用明细',
    pageMode,
    pageKey: pageMode === 'form' ? 'form' : 'list',
  }
}

function crudBlock({ id, title, pageMode, formOnly = false, objectCode = 'expense_claim', formAssetId = 'form_expense_claim' }) {
  const layoutType = formOnly ? 'form' : pageMode === 'list-form' ? 'list-form' : 'list'
  const fieldCodes = objectCode === 'expense_claim' ? masterFieldCodes : lineFields.map(f => f.fieldBinding.fieldCode)
  return {
    id,
    blockType: 'AiCrudPage',
    label: title,
    gridX: 0,
    gridY: 0,
    gridW: 12,
    gridH: formOnly ? 22 : 24,
    props: {
      title,
      formAssetId,
      formAssetFieldsInitialized: true,
      fieldRefs: fieldCodes,
      objectRef: objectRef(formOnly ? 'form' : pageMode === 'list-form' ? 'list' : 'list', objectCode),
      layoutType,
      ...(formOnly
        ? {
            formOnly: true,
            hideToolbar: true,
            hideBatchDelete: true,
            showSearch: false,
            formOpenMode: 'flat',
            modalType: 'flat',
          }
        : {
            formOnly: false,
            hideToolbar: false,
            hideBatchDelete: false,
            showSearch: true,
            formOpenMode: pageMode === 'list-form' ? 'flat' : 'drawer',
            modalType: pageMode === 'list-form' ? 'flat' : 'drawer',
          }),
    },
  }
}

function pageLayout(items, layoutType = 'list') {
  return {
    gridLayout: {
      cols: 12,
      rowHeight: 32,
      gap: 8,
      designWidth: 1366,
      layoutType,
      items,
    },
  }
}

function pageNode({ id, title, pageType, pageShape, pageTemplate, sort, objectRef: ref }) {
  return {
    id,
    type: 'page',
    title,
    pageType,
    pageShape,
    pageTemplate,
    parentId: null,
    sort,
    navigationVisible: true,
    systemMenuVisible: false,
    ...(ref ? { objectRef: ref } : {}),
  }
}

const listBlock = crudBlock({
  id: 'blk_expense_list_crud',
  title: '报销台账',
  pageMode: 'list',
})
const applyBlock = crudBlock({
  id: 'blk_expense_apply_crud',
  title: '发起报销',
  pageMode: 'form',
  formOnly: true,
})
const approveBlock = crudBlock({
  id: 'blk_expense_approve_crud',
  title: '审批办理',
  pageMode: 'list-form',
})
const lineListBlock = crudBlock({
  id: 'blk_expense_line_list_crud',
  title: '费用明细台账',
  pageMode: 'list',
  objectCode: 'expense_claim_line',
  formAssetId: 'form_expense_line',
})

const homeLayout = pageLayout([
  {
    id: 'blk_home_quick_entry',
    blockType: 'quick-entry',
    label: '快捷入口',
    gridX: 0,
    gridY: 0,
    gridW: 12,
    gridH: 3,
    props: {
      columns: 4,
      items: [
        {
          key: 'go_apply',
          title: '发起报销',
          description: '填写主表与费用明细',
          icon: 'WalletOutline',
          tone: 'primary',
          targetPageId: 'page_expense_apply',
        },
        {
          key: 'go_list',
          title: '报销台账',
          description: '查询、导出与跟进',
          icon: 'ListOutline',
          tone: 'info',
          targetPageId: 'page_expense_list',
        },
        {
          key: 'go_approve',
          title: '审批办理',
          description: '处理待审报销单',
          icon: 'CheckmarkCircleOutline',
          tone: 'success',
          targetPageId: 'page_expense_approve',
        },
        {
          key: 'go_lines',
          title: '明细台账',
          description: '按费用行汇总查看',
          icon: 'GridOutline',
          tone: 'warning',
          targetPageId: 'page_expense_lines',
        },
      ],
      style: { widthMode: 'full', heightMode: 'auto', height: 120 },
    },
  },
  {
    id: 'blk_home_stats',
    blockType: 'stats-strip',
    label: '报销统计',
    gridX: 0,
    gridY: 3,
    gridW: 12,
    gridH: 2,
    props: {
      metrics: [
        { label: '本月申请', value: '42', trend: '+8%' },
        { label: '待审批', value: '11', trend: '+3' },
        { label: '已通过金额', value: '¥86.4k', trend: '+12%' },
        { label: '平均周期', value: '2.1天', trend: '-0.4' },
      ],
      style: { widthMode: 'full', heightMode: 'auto', height: 88 },
    },
  },
  {
    id: 'blk_home_bar_chart',
    blockType: 'bar-chart',
    label: '费用类型分布',
    gridX: 0,
    gridY: 5,
    gridW: 6,
    gridH: 8,
    props: {
      title: '费用类型分布',
      height: 260,
      showLegend: false,
      categories: ['差旅', '交通', '招待', '办公', '培训'],
      series: [{ name: '金额(千元)', data: [28, 12, 9, 7, 5] }],
      style: { widthMode: 'full', heightMode: 'fixed', height: 300 },
    },
  },
  {
    id: 'blk_home_line_chart',
    blockType: 'line-chart',
    label: '近六月趋势',
    gridX: 6,
    gridY: 5,
    gridW: 6,
    gridH: 8,
    props: {
      title: '近六月报销趋势',
      height: 260,
      showLegend: true,
      smooth: true,
      showArea: true,
      categories: ['1月', '2月', '3月', '4月', '5月', '6月'],
      series: [
        { name: '申请单数', data: [18, 22, 19, 26, 24, 31] },
        { name: '通过单数', data: [14, 18, 16, 21, 20, 27] },
      ],
      style: { widthMode: 'full', heightMode: 'fixed', height: 300 },
    },
  },
  {
    ...listBlock,
    id: 'blk_home_list_crud',
    gridX: 0,
    gridY: 13,
    gridW: 12,
    gridH: 18,
    props: {
      ...listBlock.props,
      title: '最近报销单',
    },
  },
], 'list')

const workbenchPage = {
  title: '个人工作台',
  pageType: 'content',
  layout: {
    workbenchLayoutVersion: 4,
    gridLayout: {
      cols: 12,
      rowHeight: 32,
      gap: 8,
      designWidth: 1366,
      layoutType: 'list',
      items: [
        {
          id: 'blk_wb_tip',
          blockType: 'alert',
          label: '使用提示',
          gridX: 0,
          gridY: 0,
          gridW: 12,
          gridH: 2,
          props: {
            type: 'info',
            title: '费用报销样例',
            content: '从左侧进入报销中心：发起含明细子表的报销单；导入包已内嵌并自动发布审批流 market_expense_approval（部门主管→财务）。',
            style: {
              widthMode: 'full',
              heightMode: 'auto',
              height: 96,
            },
          },
        },
      ],
    },
  },
}

/** 业务流程：手动提交 → 审批 → 按结果回写业务状态 */
const approvalProcessJson = {
  schemaVersion: '1.0',
  processCode: 'expense_submit_approval',
  subject: {
    objectId: 'expense_claim',
    objectCode: 'expense_claim',
    objectVersionId: null,
    recordIdSource: 'RUNTIME_RECORD',
  },
  nodes: [
    {
      id: 'start_manual',
      type: 'START_MANUAL',
      name: '提交审批',
      ports: ['NEXT'],
      config: {
        positions: ['ROW', 'DETAIL'],
        permission: 'ai:businessProcess:start',
        confirmText: '确认提交当前报销单审批？',
        visibleCondition: {
          operator: 'AND',
          rules: [{ source: 'record', field: 'status', operator: 'EQ', value: 'DRAFT' }],
        },
      },
    },
    {
      id: 'mark_submitted',
      type: 'ACTION',
      name: '标记已提交',
      ports: ['NEXT'],
      config: {
        actionType: 'UPDATE_RECORD',
        objectCode: 'expense_claim',
        fieldMappings: [
          { field: 'status', valueSource: 'CONSTANT', value: 'SUBMITTED' },
          { field: 'flowStatus', valueSource: 'CONSTANT', value: 'RUNNING' },
        ],
      },
    },
    {
      id: 'approval_expense',
      type: 'APPROVAL',
      name: '费用审批',
      ports: ['APPROVED', 'REJECTED', 'CANCELED', 'FAILED'],
      config: {
        flowModelKey: 'market_expense_approval',
        versionPolicy: 'PINNED_AT_APPLICATION_PUBLISH',
        statusField: 'flowStatus',
        titleTemplate: '费用报销-{claimNo}',
        formAsset: {
          formKey: 'form_expense_claim',
          formName: '费用报销单',
          formMode: 'BUSINESS_OBJECT_FORM',
        },
        variableMappings: [
          { field: 'id', variable: 'recordId' },
          { field: 'claimNo', variable: 'claimNo' },
          { field: 'title', variable: 'title' },
          { field: 'totalAmount', variable: 'totalAmount' },
          { field: 'applicantName', variable: 'applicantName' },
        ],
      },
    },
    {
      id: 'mark_approved',
      type: 'ACTION',
      name: '更新为已通过',
      ports: ['NEXT'],
      config: {
        actionType: 'UPDATE_RECORD',
        objectCode: 'expense_claim',
        fieldMappings: [
          { field: 'status', valueSource: 'CONSTANT', value: 'APPROVED' },
          { field: 'flowStatus', valueSource: 'CONSTANT', value: 'APPROVED' },
        ],
      },
    },
    {
      id: 'mark_rejected',
      type: 'ACTION',
      name: '更新为已驳回',
      ports: ['NEXT'],
      config: {
        actionType: 'UPDATE_RECORD',
        objectCode: 'expense_claim',
        fieldMappings: [
          { field: 'status', valueSource: 'CONSTANT', value: 'REJECTED' },
          { field: 'flowStatus', valueSource: 'CONSTANT', value: 'REJECTED' },
        ],
      },
    },
    {
      id: 'mark_canceled',
      type: 'ACTION',
      name: '更新为已取消',
      ports: ['NEXT'],
      config: {
        actionType: 'UPDATE_RECORD',
        objectCode: 'expense_claim',
        fieldMappings: [
          { field: 'status', valueSource: 'CONSTANT', value: 'CANCELED' },
          { field: 'flowStatus', valueSource: 'CONSTANT', value: 'CANCELED' },
        ],
      },
    },
    { id: 'end_success', type: 'END', name: '审批完成', ports: [], config: { result: 'SUCCESS' } },
    { id: 'end_rejected', type: 'END', name: '已驳回', ports: [], config: { result: 'REJECTED' } },
    { id: 'end_canceled', type: 'END', name: '已取消', ports: [], config: { result: 'CANCELED' } },
    { id: 'end_failed', type: 'END', name: '启动失败', ports: [], config: { result: 'FAILED' } },
  ],
  edges: [
    { id: 'e1', source: 'start_manual', target: 'mark_submitted', sourcePort: 'NEXT', condition: {}, isDefault: null },
    { id: 'e2', source: 'mark_submitted', target: 'approval_expense', sourcePort: 'NEXT', condition: {}, isDefault: null },
    { id: 'e3', source: 'approval_expense', target: 'mark_approved', sourcePort: 'APPROVED', condition: {}, isDefault: null },
    { id: 'e4', source: 'approval_expense', target: 'mark_rejected', sourcePort: 'REJECTED', condition: {}, isDefault: null },
    { id: 'e5', source: 'approval_expense', target: 'mark_canceled', sourcePort: 'CANCELED', condition: {}, isDefault: null },
    { id: 'e6', source: 'approval_expense', target: 'end_failed', sourcePort: 'FAILED', condition: {}, isDefault: null },
    { id: 'e7', source: 'mark_approved', target: 'end_success', sourcePort: 'NEXT', condition: {}, isDefault: null },
    { id: 'e8', source: 'mark_rejected', target: 'end_rejected', sourcePort: 'NEXT', condition: {}, isDefault: null },
    { id: 'e9', source: 'mark_canceled', target: 'end_canceled', sourcePort: 'NEXT', condition: {}, isDefault: null },
  ],
  policies: {
    approvalConcurrency: 'ONE_ACTIVE_PER_BUSINESS_KEY',
    maxSubProcessDepth: 5,
    retry: { mode: 'LIMITED', maxAttempts: 3, backoffSeconds: [30, 120, 600] },
  },
  dependencies: {
    objects: ['expense_claim'],
    flowModels: ['market_expense_approval'],
    formAssets: ['form_expense_claim'],
    businessActions: [],
    messageTemplates: [],
    capabilities: [],
    subProcesses: [],
  },
  metadata: {
    marketSample: true,
    usageHint: '导入后若流程服务可用，将自动创建并发布 market_expense_approval；发布应用后即可从行操作提交审批。',
  },
}

/** 仅状态机：不依赖 Flowable，导入即可用（草稿→已提交） */
const submitOnlyProcessJson = {
  schemaVersion: '1.0',
  processCode: 'expense_mark_submitted',
  subject: {
    objectId: 'expense_claim',
    objectCode: 'expense_claim',
    objectVersionId: null,
    recordIdSource: 'RUNTIME_RECORD',
  },
  nodes: [
    {
      id: 'start_manual',
      type: 'START_MANUAL',
      name: '提交财务',
      ports: ['NEXT'],
      config: {
        positions: ['ROW', 'DETAIL', 'TOOLBAR'],
        permission: 'ai:businessProcess:start',
        confirmText: '确认将草稿提交为「已提交」？',
        visibleCondition: {
          operator: 'AND',
          rules: [{ source: 'record', field: 'status', operator: 'EQ', value: 'DRAFT' }],
        },
      },
    },
    {
      id: 'mark_submitted',
      type: 'ACTION',
      name: '更新为已提交',
      ports: ['NEXT'],
      config: {
        actionType: 'UPDATE_RECORD',
        objectCode: 'expense_claim',
        fieldMappings: [
          { field: 'status', valueSource: 'CONSTANT', value: 'SUBMITTED' },
        ],
      },
    },
    { id: 'end_success', type: 'END', name: '完成', ports: [], config: { result: 'SUCCESS' } },
  ],
  edges: [
    { id: 'e1', source: 'start_manual', target: 'mark_submitted', sourcePort: 'NEXT', condition: {}, isDefault: null },
    { id: 'e2', source: 'mark_submitted', target: 'end_success', sourcePort: 'NEXT', condition: {}, isDefault: null },
  ],
  policies: {
    approvalConcurrency: 'ONE_ACTIVE_PER_BUSINESS_KEY',
    maxSubProcessDepth: 5,
    retry: { mode: 'LIMITED', maxAttempts: 3, backoffSeconds: [30, 120, 600] },
  },
  dependencies: {
    objects: ['expense_claim'],
    flowModels: [],
    formAssets: [],
    businessActions: [],
    messageTemplates: [],
    capabilities: [],
    subProcesses: [],
  },
  metadata: {
    marketSample: true,
    usageHint: '不依赖审批流模型，导入发布后即可在行上「提交财务」。',
  },
}

const appPack = {
  format: 'forge-application-bundle',
  schemaVersion: 2,
  exportedAt: new Date().toISOString(),
  source: {
    applicationCode: 'market_expense_app',
    applicationName: '费用报销',
    suiteCode: 'FINANCE',
  },
  selection: {
    mode: 'FULL',
    pageIds: [
      'page_expense_home',
      'page_expense_list',
      'page_expense_apply',
      'page_expense_approve',
      'page_expense_lines',
    ],
    objectCodes: ['expense_claim', 'expense_claim_line'],
  },
  application: {
    applicationName: '费用报销',
    applicationCode: 'market_expense_app',
    suiteCode: 'FINANCE',
    icon: 'ionicons5:WalletOutline',
    description: '财务费用报销完整样例：主子表明细、报销中心仪表盘、全功能台账、发起表单、审批办理，含可运行业务流程草稿与审批流挂接说明。',
    status: 1,
    options: {
      inAppBuilder: {
        schemaVersion: 2,
        homePageId: 'page_expense_home',
        nodes: [
          pageNode({
            id: 'page_expense_home',
            title: '报销中心',
            pageType: 'object',
            pageShape: 'list',
            pageTemplate: 'list',
            sort: 0,
            objectRef: objectRef('list'),
          }),
          pageNode({
            id: 'page_expense_list',
            title: '报销台账',
            pageType: 'object',
            pageShape: 'list',
            pageTemplate: 'list',
            sort: 10,
            objectRef: objectRef('list'),
          }),
          pageNode({
            id: 'page_expense_apply',
            title: '发起报销',
            pageType: 'object',
            pageShape: 'form',
            pageTemplate: 'form',
            sort: 20,
            objectRef: objectRef('form'),
          }),
          pageNode({
            id: 'page_expense_approve',
            title: '审批办理',
            pageType: 'object',
            pageShape: 'list-form',
            pageTemplate: 'list-form',
            sort: 30,
            objectRef: objectRef('list'),
          }),
          pageNode({
            id: 'page_expense_lines',
            title: '明细台账',
            pageType: 'object',
            pageShape: 'list',
            pageTemplate: 'list',
            sort: 40,
            objectRef: objectRef('list', 'expense_claim_line'),
          }),
        ],
        pages: {
          page_expense_home: {
            title: '报销中心',
            description: '费用报销总览与快捷入口',
            layout: homeLayout,
          },
          page_expense_list: {
            title: '报销台账',
            description: '全功能列表：查询、编辑、批量删除与导出',
            layout: pageLayout([listBlock], 'list'),
          },
          page_expense_apply: {
            title: '发起报销',
            description: '填写报销主表与费用明细子表',
            layout: pageLayout([applyBlock], 'form'),
          },
          page_expense_approve: {
            title: '审批办理',
            description: '主管/财务查看单据并维护审批状态与意见',
            layout: pageLayout([approveBlock], 'list-form'),
          },
          page_expense_lines: {
            title: '明细台账',
            description: '按费用行查询与维护',
            layout: pageLayout([lineListBlock], 'list'),
          },
          'system:workbench': workbenchPage,
        },
        formAssets: [
          {
            id: 'form_expense_claim',
            formKey: 'form_expense_claim',
            name: '费用报销单',
            formDesignerSchema: formPayload,
          },
          {
            id: 'form_expense_line',
            formKey: 'form_expense_line',
            name: '费用明细',
            formDesignerSchema: lineFormPayload,
          },
        ],
      },
    },
    portalConfig: {},
  },
  objects: [
    {
      objectCode: 'expense_claim',
      objectName: '费用报销单',
      objectType: 'MASTER',
      role: 'PRIMARY',
      displayField: 'title',
      icon: 'ionicons5:WalletOutline',
      description: '费用报销主对象（含业务状态与独立流程状态）',
      modelSchema: {
        object: { code: 'expense_claim', name: '费用报销单' },
        fields: masterModelFields,
      },
      formDesignerSchema: formPayload,
      relations: [
        {
          sourceObjectCode: 'expense_claim',
          targetObjectCode: 'expense_claim_line',
          relationType: 'DETAIL',
          relationName: '费用明细',
          sourceFieldCode: 'id',
          targetFieldCode: 'claimId',
          // 后端 DTO 为 String，必须是 JSON 文本，不能是对象
          relationConfig: JSON.stringify({ relationKey: 'expense_lines' }),
          description: '报销单下的费用明细行',
          status: 1,
          sortOrder: 0,
        },
      ],
      documentConfig: {},
    },
    {
      objectCode: 'expense_claim_line',
      objectName: '费用明细',
      objectType: 'DETAIL',
      role: 'SHARED',
      displayField: 'expenseItem',
      icon: 'ionicons5:ListOutline',
      description: '费用报销明细行',
      modelSchema: {
        object: { code: 'expense_claim_line', name: '费用明细' },
        fields: lineModelFields,
      },
      formDesignerSchema: lineFormPayload,
      relations: [],
      documentConfig: {},
    },
  ],
  entries: [],
  bindings: [
    {
      bindingType: 'FLOW',
      bindingKey: 'market_expense_approval',
      bindingName: '费用报销审批流',
      bindingConfig: {
        flowModelKey: 'market_expense_approval',
        openMode: 'ROUTE',
        openPath: '/flow/model',
        openLabel: '打开流程配置',
        hint: '包内已包含 market_expense_approval（部门主管→财务）；导入时自动创建并发布，可在流程设计器调整审批人。',
      },
      status: 1,
      sortOrder: 0,
      targetType: 'OBJECT',
      targetCode: 'expense_claim',
    },
  ],
  flowModels: [
    {
      modelKey: 'market_expense_approval',
      modelName: '费用报销审批',
      category: 'expense',
      flowType: 'expense',
      designerType: 'approval',
      formType: 'dynamic',
      description: '市场样例：部门主管 → 财务；默认审批人为发起人便于自测。',
      deployOnImport: true,
      bpmnXml: marketExpenseApprovalBpmn,
    },
  ],
  processes: [
    {
      processCode: 'expense_mark_submitted',
      processName: '提交财务（免流程模型）',
      processDescription: '草稿单据一键标记为已提交，不依赖 Flowable，导入即可演示业务流程按钮。',
      subjectObjectCode: 'expense_claim',
      designStatus: 'DRAFT',
      status: 1,
      businessProcessJson: submitOnlyProcessJson,
    },
    {
      processCode: 'expense_submit_approval',
      processName: '费用报销审批',
      processDescription: '提交后进入审批流 market_expense_approval，按通过/驳回/取消回写业务状态与流程状态。',
      subjectObjectCode: 'expense_claim',
      designStatus: 'DRAFT',
      status: 1,
      businessProcessJson: approvalProcessJson,
    },
  ],
  extensions: [],
  triggers: [],
  printing: {
    templates: [],
    bindings: [],
    warnings: [
      '打印模板可另行从市场下载「请假审批单」类打印包，将字段绑定改为 claimNo / totalAmount / applicantName 等。',
    ],
  },
}

mkdirSync(fixtures, { recursive: true })
writeFileSync(join(fixtures, 'expense-reimburse.form.json'), `${JSON.stringify(formPack, null, 2)}\n`)
writeFileSync(join(fixtures, 'expense-reimburse.forge-app.json'), `${JSON.stringify(appPack, null, 2)}\n`)

let websiteWritten = false
if (writeWebsite) {
  try {
    mkdirSync(join(website, 'form'), { recursive: true })
    mkdirSync(join(website, 'app'), { recursive: true })
    copyFileSync(join(fixtures, 'expense-reimburse.form.json'), join(website, 'form/expense-reimburse.form.json'))
    copyFileSync(join(fixtures, 'expense-reimburse.forge-app.json'), join(website, 'app/expense-reimburse.forge-app.json'))
    websiteWritten = true
  }
  catch (error) {
    console.warn(`skip website package write: ${error.message}`)
  }
}

const builder = appPack.application.options.inAppBuilder
console.log(JSON.stringify({
  formComponents: formPayload.components.length,
  masterFields: masterModelFields.length,
  lineFields: lineModelFields.length,
  nodes: builder.nodes.length,
  pages: Object.keys(builder.pages),
  processes: appPack.processes.map(p => p.processCode),
  flowModels: (appPack.flowModels || []).map(m => m.modelKey),
  objects: appPack.objects.map(o => o.objectCode),
  writeWebsite: websiteWritten,
}, null, 2))
