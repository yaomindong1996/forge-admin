/**
 * AiCrudPage 组件 Props 定义
 * @author AI Form Team
 * @version 1.0.0
 */

export const aiCrudPageProps = {
  // ========== 搜索相关 ==========
  /**
   * 搜索表单配置
   * @type {Array<object>}
   */
  searchSchema: {
    type: Array,
    default: () => [],
  },

  /**
   * 是否显示搜索表单
   * @type {boolean}
   */
  showSearch: {
    type: Boolean,
    default: true,
  },

  /**
   * 空态标题（无筛选时）
   * @type {string}
   */
  emptyTitle: {
    type: String,
    default: '',
  },

  /**
   * 空态描述（无筛选时）
   * @type {string}
   */
  emptyDescription: {
    type: String,
    default: '',
  },

  /**
   * 空态描述别名（兼容列表区块 props.emptyText）
   * @type {string}
   */
  emptyText: {
    type: String,
    default: '',
  },

  /**
   * 有筛选条件但无结果时的空态标题
   * @type {string}
   */
  emptyFilterTitle: {
    type: String,
    default: '',
  },

  /**
   * 有筛选条件但无结果时的空态描述
   * @type {string}
   */
  emptyFilterDescription: {
    type: String,
    default: '',
  },

  /**
   * 搜索表单栅格列数
   * @type {number}
   */
  searchGridCols: {
    type: Number,
    default: 4,
  },

  /**
   * 搜索表单标签宽度
   * @type {string | number}
   */
  searchLabelWidth: {
    type: [String, Number],
    default: 'auto',
  },

  /**
   * 搜索表单是否启用折叠
   * @type {boolean}
   */
  searchEnableCollapse: {
    type: Boolean,
    default: true,
  },

  /**
   * 搜索表单最大显示字段数
   * @type {number}
   */
  searchMaxVisibleFields: {
    type: Number,
    default: 3,
  },

  /**
   * 搜索表单行间距
   * @type {number}
   */
  searchYGap: {
    type: Number,
    default: 10,
  },

  // ========== 表格相关 ==========
  /**
   * 表格列配置
   * @type {Array<object>}
   */
  columns: {
    type: Array,
    default: () => [],
    required: true,
  },

  /**
   * 设计器保存的内置行操作覆盖（改名/隐藏）。
   * AiCrudPage 在渲染前会按此裁剪操作列，避免上游漏 compose 时回落默认编辑/删除。
   * @type {Array<object>}
   */
  builtinRowActions: {
    type: Array,
    default: null,
  },

  /**
   * 行键字段名
   * @type {string | Function}
   */
  rowKey: {
    type: [String, Function],
    default: 'id',
  },

  /**
   * 是否隐藏多选
   * @type {boolean}
   */
  hideSelection: {
    type: Boolean,
    default: false,
  },

  /**
   * 是否显示斑马纹
   * @type {boolean}
   */
  striped: {
    type: Boolean,
    default: false,
  },

  /**
   * 是否显示边框
   * @type {boolean}
   */
  bordered: {
    type: Boolean,
    default: false,
  },

  /**
   * 表格尺寸
   * @type {'small'|'medium'|'large'}
   */
  tableSize: {
    type: String,
    default: 'medium',
  },

  /**
   * 表格数据行附加高度，用于低代码列表的行间距实时预览。
   * @type {number}
   */
  tableRowGap: {
    type: Number,
    default: 0,
  },

  /**
   * 数据渲染模式
   * @type {'table'|'card'}
   */
  renderMode: {
    type: String,
    default: 'table',
    validator: value => ['table', 'card'].includes(value),
  },

  /**
   * 卡片渲染配置
   * @type {object}
   */
  cardProps: {
    type: Object,
    default: () => ({}),
  },

  /**
   * 是否显示列表/卡片切换
   * @type {boolean}
   */
  showRenderModeSwitch: {
    type: Boolean,
    default: false,
  },

  /**
   * 表格最大高度
   * @type {number | string}
   */
  maxHeight: {
    type: [Number, String],
    default: undefined,
  },

  /**
   * 横向滚动宽度
   * @type {number}
   */
  scrollX: {
    type: Number,
    default: undefined,
  },

  /**
   * 表格其他属性
   * @type {object}
   */
  tableProps: {
    type: Object,
    default: () => ({}),
  },

  /**
   * 表格列是否允许拖拽调整宽度。
   * @type {boolean}
   */
  resizable: {
    type: Boolean,
    default: true,
  },

  /**
   * 行展开面板配置。支持 table/descriptions/form/tabs/custom，不局限子表。
   * @type {object}
   */
  expandConfig: {
    type: Object,
    default: () => ({}),
  },

  /**
   * 树形表配置。只负责树形数据结构；“添加下级”需通过 enableTreeAddChild 显式开启。
   * @type {object}
   */
  treeConfig: {
    type: Object,
    default: () => ({}),
  },

  /**
   * 运行配置 options（含 treeConfig / layoutType），嵌入式树表兜底读取。
   * @type {object}
   */
  options: {
    type: Object,
    default: () => ({}),
  },

  /**
   * 页面布局类型。tree-crud 为左树右表；其它 + treeConfig 为嵌入式树表。
   * @type {string}
   */
  layoutType: {
    type: String,
    default: 'simple-crud',
  },

  /**
   * 是否显示树形表“添加下级”操作。左树右表筛选场景默认不需要。
   * @type {boolean}
   */
  enableTreeAddChild: {
    type: Boolean,
    default: false,
  },

  // ========== 编辑表单相关 ==========
  /**
   * 编辑表单配置
   * @type {Array<object>}
   */
  editSchema: {
    type: Array,
    default: () => [],
  },

  /**
   * 当前用户字段权限（角色级 HIDE/MASK），对接 AiForm.fieldPermissions。
   * @type {Array<object>}
   */
  fieldPermissions: {
    type: Array,
    default: () => [],
  },

  /**
   * 主子表模板下的子表编辑配置。
   * @type {Array<object>}
   */
  childrenConfig: {
    type: Array,
    default: () => [],
  },

  /**
   * 编辑表单栅格列数
   * @type {number}
   */
  editGridCols: {
    type: Number,
    default: 1,
  },

  /**
   * 编辑表单标签宽度
   * @type {string | number}
   */
  editLabelWidth: {
    type: [String, Number],
    // 覆盖「最低用户类型」等 6 字标签，避免裁切；配合右对齐贴控件
    default: 120,
  },

  editLabelPlacement: {
    type: String,
    default: 'left',
    validator: value => ['left', 'top'].includes(value),
  },

  editLabelAlign: {
    type: String,
    default: 'right',
    validator: value => ['left', 'right'].includes(value),
  },

  /**
   * 编辑表单尺寸
   * @type {'small'|'medium'|'large'}
   */
  editSize: {
    type: String,
    default: 'medium',
    validator: value => ['small', 'medium', 'large'].includes(value),
  },

  /**
   * 是否显示编辑表单校验反馈
   * @type {boolean}
   */
  editShowFeedback: {
    type: Boolean,
    default: true,
  },

  /**
   * 编辑表单列间距
   * @type {number}
   */
  editXGap: {
    type: Number,
    default: 16,
  },

  /**
   * 编辑表单行间距
   * @type {number}
   */
  editYGap: {
    type: Number,
    default: 8,
  },

  /**
   * 编辑表单字段过多时是否折叠展示
   * @type {boolean}
   */
  editEnableCollapse: {
    type: Boolean,
    default: false,
  },

  /**
   * 编辑表单折叠时默认显示的字段数
   * @type {number}
   */
  editMaxVisibleFields: {
    type: Number,
    default: 6,
  },

  /**
   * 编辑表单自定义 class
   * @type {string | object | Array}
   */
  editFormClass: {
    type: [String, Object, Array],
    default: '',
  },

  /**
   * 编辑表单自定义 style
   * @type {string | object | Array}
   */
  editFormStyle: {
    type: [String, Object, Array],
    default: undefined,
  },

  /**
   * 表单资产列表，用于运行态按钮打开其他表单弹窗。
   * @type {Array<object>}
   */
  formAssets: {
    type: Array,
    default: () => [],
  },

  /**
   * 应用表单发布态的受管字段查询事件。
   * @type {Array<object>}
   */
  fieldEvents: {
    type: Array,
    default: () => [],
  },

  /**
   * 表单初始化配置（数据源统一架构 P0）
   * contextDefaults：Session / URL 参数 → 字段默认值；recordLoad：按定位参数加载存量记录
   * 与 fieldEvents 同源，来自 schema.settings.governance.formInit
   * @type {object}
   */
  formInit: {
    type: Object,
    default: () => ({}),
  },

  /**
   * 可作为查询参数使用的只读表单运行上下文，不参与服务端授权。
   * @type {object}
   */
  formRuntimeContext: {
    type: Object,
    default: () => ({}),
  },

  /**
   * 发布态离线草稿治理配置。未显式开启时不触碰本地存储。
   * @type {{ enabled?: boolean, applicationCode?: string, objectCode?: string, formCode?: string }}
   */
  offlineDraft: {
    type: Object,
    default: () => ({ enabled: false }),
  },

  /**
   * 弹窗宽度
   * @type {string}
   */
  modalWidth: {
    type: String,
    default: '800px',
  },

  /**
   * 详情弹窗宽度。详情默认使用弹窗展示，即使编辑使用抽屉。
   * @type {string}
   */
  detailModalWidth: {
    type: String,
    default: 'min(1080px, 92vw)',
  },
  /**
   * 详情模式是否隐藏组件默认只读表单和子表，仅保留详情插槽。
   * @type {boolean}
   */
  hideDefaultDetailContent: {
    type: Boolean,
    default: false,
  },
  /**
   * 详情扩展面板配置，支持数量台账等只读区块
   * @type {Array<object>}
   */
  detailPanels: {
    type: Array,
    default: () => [],
  },
  /**
   * 是否隐藏弹窗底部按钮
   * @type {boolean}
   */
  hideModalFooter: {
    type: Boolean,
    default: false,
  },

  /**
   * 弹窗类型：'modal' | 'drawer'
   * @type {string}
   */
  modalType: {
    type: String,
    default: 'modal',
    validator: value => ['modal', 'drawer'].includes(value),
  },

  /**
   * 表单打开方式：modal/drawer 沿用覆盖层，flat 为同页单面板，tabWorkspace 为同页多页签。
   * 为空时兼容 modalType。
   * @type {'' | 'modal' | 'drawer' | 'flat' | 'tabWorkspace'}
   */
  formOpenMode: {
    type: String,
    default: '',
    validator: value => ['', 'modal', 'drawer', 'flat', 'tabWorkspace'].includes(value),
  },

  /**
   * 是否隐藏编辑/详情表单顶部的分组导航（默认隐藏；需要时显式传 false）
   * @type {boolean}
   */
  hideFormSectionNav: {
    type: Boolean,
    default: true,
  },

  /**
   * 多页签录入工作区配置。
   * @type {object}
   */
  tabWorkspace: {
    type: Object,
    default: () => ({}),
  },

  /**
   * 抽屉位置：'left' | 'right' | 'top' | 'bottom'
   * @type {string}
   */
  drawerPlacement: {
    type: String,
    default: 'right',
    validator: value => ['left', 'right', 'top', 'bottom'].includes(value),
  },

  // ========== 工具栏相关 ==========
  /**
   * 是否隐藏工具栏
   * @type {boolean}
   */
  hideToolbar: {
    type: Boolean,
    default: false,
  },

  /**
   * 是否隐藏新增按钮
   * @type {boolean}
   */
  hideAdd: {
    type: Boolean,
    default: false,
  },

  /**
   * 新增按钮文本
   * @type {string}
   */
  addButtonText: {
    type: String,
    default: '新增',
  },

  /**
   * 是否隐藏批量删除按钮
   * @type {boolean}
   */
  hideBatchDelete: {
    type: Boolean,
    default: false,
  },

  /**
   * 是否显示导入按钮
   * @type {boolean}
   */
  showImport: {
    type: Boolean,
    default: false,
  },

  /**
   * 是否显示导出按钮
   * @type {boolean}
   */
  showExport: {
    type: Boolean,
    default: false,
  },

  /**
   * 是否显示列表打印（当前页筛选结果轻量打印）
   * @type {boolean}
   */
  showListPrint: {
    type: Boolean,
    default: true,
  },

  /**
   * 列表打印标题；空则用 exportFileName / 默认「列表打印」
   * @type {string}
   */
  listPrintTitle: {
    type: String,
    default: '',
  },

  /** 发布运行配置附带的标准操作权限。 */
  operationAccess: {
    type: Object,
    default: null,
  },

  /**
   * 是否启用自定义查询
   * @type {boolean}
   */
  enableCustomQuery: {
    type: Boolean,
    default: false,
  },

  /**
   * 自定义查询对应的配置键。不传时会尝试从动态CRUD列表接口解析。
   * @type {string}
   */
  customQueryConfigKey: {
    type: String,
    default: '',
  },

  /**
   * 自定义工具栏按钮配置。
   * @type {Array<object>}
   */
  toolbarActions: {
    type: Array,
    default: () => [],
  },

  /**
   * 运行态行操作配置。低代码业务对象可按记录状态追加动作。
   * @type {Array<object>}
   */
  runtimeActions: {
    type: Array,
    default: () => [],
  },

  /**
   * 详情/表单页动作配置。与列表行动作分开传递，避免详情动作被错误地
   * 合并到操作列，流程按钮可按配置同时出现在列表和详情页。
   * @type {Array<object>}
   */
  detailActions: {
    type: Array,
    default: () => [],
  },

  /** 编辑表单页动作配置，与详情只读动作分开传递。 */
  formActions: {
    type: Array,
    default: () => [],
  },

  /**
   * 当前低代码运行页对应的业务对象编码，用于详情页加载单据流程状态。
   * @type {string}
   */
  businessObjectCode: {
    type: String,
    default: '',
  },

  /**
   * 详情是否展示字段变更记录页签。隐藏页签不关闭后端采集。
   */
  showDataChangeLog: {
    type: Boolean,
    default: false,
  },

  /**
   * 数据审计对象 ID，详情页签查询使用。
   */
  dataAuditObjectId: {
    type: [String, Number],
    default: '',
  },

  /**
   * 是否只显示新增表单，不渲染列表和弹窗。
   * @type {boolean}
   */
  formOnly: {
    type: Boolean,
    default: false,
  },

  /**
   * 表单填报页标题
   * @type {string}
   */
  formOnlyTitle: {
    type: String,
    default: '',
  },

  /**
   * 表单填报页提交按钮文案
   * @type {string}
   */
  formOnlySubmitText: {
    type: String,
    default: '提交',
  },

  /**
   * 表单填报成功标题
   * @type {string}
   */
  formOnlySuccessTitle: {
    type: String,
    default: '提交成功',
  },

  /**
   * 表单填报成功说明
   * @type {string}
   */
  formOnlySuccessDescription: {
    type: String,
    default: '单据已保存',
  },

  /**
   * 导出按钮文本
   * @type {string}
   */
  exportButtonText: {
    type: String,
    default: '导出',
  },

  // ========== API 相关 ==========
  /**
   * RESTful API 基础路径
   * @type {string}
   * @example '/api/users'
   */
  api: {
    type: String,
    default: '',
  },

  /**
   * 是否使用加密请求
   * @type {boolean}
   */
  isEncrypt: {
    type: Boolean,
    default: false,
  },

  /**
   * 自定义 API 配置
   * @type {object}
   * @example {
   *   list: 'get@/api/users',
   *   create: 'post@/api/users',
   *   update: 'put@/api/users/:id',
   *   delete: 'delete@/api/users/:id',
   *   detail: 'get@/api/users/:id'
   * }
   * @description 支持 URL 占位符替换，如 :id、:dictId 等，会自动替换为对应的主键值。
   *              占位符名称应与 rowKey 属性一致，如 rowKey="dictId" 则使用 :dictId
   */
  apiConfig: {
    type: Object,
    default: () => ({}),
  },

  /**
   * 列表请求方法
   * @type {'get'|'post'}
   */
  listMethod: {
    type: String,
    default: 'get',
  },

  /**
   * 列表数据字段名
   * @type {string}
   */
  listDataField: {
    type: String,
    default: 'records',
  },

  /**
   * 总数字段名
   * @type {string}
   */
  listTotalField: {
    type: String,
    default: 'total',
  },

  /**
   * 导入 API
   * @type {string}
   */
  importApi: {
    type: String,
    default: '',
  },

  /**
   * 导入请求头
   * @type {object}
   */
  importHeaders: {
    type: Object,
    default: () => ({}),
  },

  /**
   * 导入额外数据
   * @type {object}
   */
  importData: {
    type: Object,
    default: () => ({}),
  },

  /**
   * 导入模板下载地址
   * @type {string}
   */
  importTemplateUrl: {
    type: String,
    default: '',
  },

  /**
   * 导出 API
   * @type {string}
   */
  exportApi: {
    type: String,
    default: '',
  },

  /**
   * 导出文件名
   * @type {string}
   */
  exportFileName: {
    type: String,
    default: '',
  },

  /**
   * 是否显示异步导出任务入口
   * @type {boolean}
   */
  showExportTasks: {
    type: Boolean,
    default: true,
  },

  /**
   * 导出任务对应的动态 CRUD 配置键。不传时会从 exportApi/apiConfig.export 解析。
   * @type {string}
   */
  exportTaskConfigKey: {
    type: String,
    default: '',
  },

  // ========== 分页相关 ==========
  /**
   * 是否显示分页
   * @type {boolean}
   */
  showPagination: {
    type: Boolean,
    default: true,
  },

  /**
   * 初始页码
   * @type {number}
   */
  pageNum: {
    type: Number,
    default: 1,
  },

  /**
   * 每页条数
   * @type {number}
   */
  pageSize: {
    type: Number,
    default: 10,
  },

  /**
   * 每页条数选项
   * @type {Array<number>}
   */
  pageSizes: {
    type: Array,
    default: () => [10, 20, 50, 100],
  },

  // ========== 钩子函数 ==========
  /**
   * 列表数据加载前钩子
   * @type {Function}
   * @param {object} params - 请求参数
   * @returns {object | Promise<object>} 处理后的参数
   */
  beforeLoadList: {
    type: Function,
    default: null,
  },

  /**
   * 列表数据渲染前钩子
   * @type {Function}
   * @param {Array} list - 列表数据
   * @returns {Array} 处理后的列表
   */
  beforeRenderList: {
    type: Function,
    default: null,
  },

  /**
   * 表单提交前钩子
   * @type {Function}
   * @param {object} formData - 表单数据
   * @returns {object | Promise<object> | false} 处理后的数据，返回 false 则中断提交
   */
  beforeSubmit: {
    type: Function,
    default: null,
  },

  /** 编辑表单字段变化钩子，可返回更新后的完整表单数据。 */
  formChange: {
    type: Function,
    default: null,
  },

  /** 受控行动作执行前钩子，返回 false 时中断动作。 */
  beforeRowAction: {
    type: Function,
    default: null,
  },

  /**
   * 表单提交数据构建后钩子
   * @type {Function}
   * @param {object} submitData - 已合并主从表后的最终提交数据
   * @returns {object | Promise<object> | false} 处理后的数据，返回 false 则中断提交
   */
  afterBuildSubmitData: {
    type: Function,
    default: null,
  },

  /**
   * 表单提交成功后钩子
   * @type {Function}
   * @param {object} payload - { data, response, isEdit }
   * @returns {void | Promise<void>}
   */
  afterSubmit: {
    type: Function,
    default: null,
  },

  /**
   * 删除前钩子
   * @type {Function}
   * @param {Array} rows - 待删除的行数据
   * @returns {boolean | Promise<boolean>} 返回 false 则中断删除
   */
  beforeDelete: {
    type: Function,
    default: null,
  },

  /**
   * 搜索重置前钩子
   * @type {Function}
   * @returns {void|Promise<void>}
   */
  beforeRenderReset: {
    type: Function,
    default: null,
  },

  /**
   * 搜索前钩子
   * @type {Function}
   * @param {object} params - 搜索参数
   * @returns {object | Promise<object> | false} 处理后的参数，返回 false 则中断搜索
   */
  beforeSearch: {
    type: Function,
    default: null,
  },

  /**
   * 详情数据渲染前钩子
   * @type {Function}
   * @param {object} data - 详情数据
   * @returns {object} 处理后的数据
   */
  beforeRenderDetail: {
    type: Function,
    default: null,
  },

  /**
   * 表单渲染前钩子
   * @type {Function}
   * @param {object} data - 表单数据
   * @returns {object} 处理后的数据
   */
  beforeRenderForm: {
    type: Function,
    default: null,
  },

  // ========== 其他配置 ==========
  /**
   * 是否懒加载（初始不加载数据）
   * @type {boolean}
   */
  lazy: {
    type: Boolean,
    default: false,
  },

  /**
   * 是否通过主键查询详情
   * 为 true 时编辑会调用详情接口，为 false 时直接使用列表数据
   * @type {boolean}
   */
  loadDetailOnEdit: {
    type: Boolean,
    default: false,
  },

  /**
   * 公共查询参数（会拼接到 URL）
   * @type {object}
   */
  publicQuery: {
    type: Object,
    default: () => ({}),
  },

  /**
   * 公共请求参数（会放到 body）
   * @type {object}
   */
  publicParams: {
    type: Object,
    default: () => ({}),
  },

  /**
   * 新增/编辑表单打开时的固定默认值，可包含表单外隐藏字段
   * @type {object}
   */
  formDefaultValues: {
    type: Object,
    default: () => ({}),
  },

  /**
   * 新增/编辑提交前固定合入的参数
   * @type {object}
   */
  submitDefaultParams: {
    type: Object,
    default: () => ({}),
  },
}
