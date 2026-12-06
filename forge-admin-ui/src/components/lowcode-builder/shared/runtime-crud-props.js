/**
 * 将已发布的 CRUD 配置转换为 AiCrudPage 的运行参数。
 *
 * 列表设计器预览和应用页面都使用这份轻量桥接：接口、表单和列表字段始终
 * 来自同一个 configKey，应用设计器只允许覆盖外观与局部行为，不另存一套接口。
 *
 * 表单布局：设计态 formDesignerSchema → 统一 uiDocument → AiForm schema，
 * 与审批端 TaskFormUiDocumentCompiler 同构，保证设计/渲染/后续 H5 协议一致。
 */
import {
  compileUiDocumentFromDesigner,
  UI_DOCUMENT_PROTOCOL_VERSION,
} from '@/protocols/ui-document'
import {
  isBuiltinRowActionKey,
  resolveVisibleBuiltinRowActions,
} from '../page/builtin-row-actions'

/**
 * 合成操作列：按 builtinRowActions 改名/隐藏，再并入自定义行按钮；
 * 若源 columns 根本没有操作列（设计器预览常见），则新建一列，避免回落到 AiCrudPage 硬编码「编辑/删除」。
 */
export function composeActionColumns(columns = [], builtinRowActions = [], rowActions = [], options = {}) {
  const withBuiltins = applyBuiltinRowActionsToColumns(columns, builtinRowActions, options)
  const withCustoms = enrichActionColumnWithRowActions(withBuiltins, rowActions)
  const hasActionColumn = (Array.isArray(withCustoms) ? withCustoms : []).some((column) => {
    const key = String(column?.prop || column?.key || column?.dataIndex || '').trim().toLowerCase()
    const title = String(column?.label || column?.title || '').trim()
    const isAction = ['action', 'actions', 'operation', 'operations', '__actions'].includes(key)
      || column?.type === 'action'
      || title === '操作'
    return isAction && (Array.isArray(column.actions) || typeof column.render === 'function')
  })
  if (hasActionColumn)
    return withCustoms

  const hasExplicitBuiltins = Array.isArray(builtinRowActions) && builtinRowActions.length > 0
  const customs = (Array.isArray(rowActions) ? rowActions : [])
    .filter(action => action && typeof action === 'object' && action.visible !== false)
    .map(action => ({
      ...action,
      position: String(action.position || 'row').trim().toLowerCase() || 'row',
    }))
    .filter(action => action.position === 'row' && !isBuiltinRowActionKey(action.key))
  // 无显式内置配置且无自定义行按钮时，保持原 columns（兼容旧发布包/单测）
  if (!hasExplicitBuiltins && !customs.length)
    return Array.isArray(withCustoms) ? withCustoms : []
  const visibleBuiltins = resolveVisibleBuiltinRowActions(builtinRowActions, options)
  const actions = [
    ...visibleBuiltins.map(item => ({
      key: item.key,
      label: item.label,
      type: item.type || 'default',
      position: 'row',
    })),
    ...customs,
  ]
  return [
    ...(Array.isArray(withCustoms) ? withCustoms : []),
    {
      key: 'actions',
      prop: 'actions',
      title: '操作',
      fixed: 'right',
      width: Math.max(96, Math.max(1, actions.length) * 58),
      maxActionButtons: Math.min(3, Math.max(1, actions.length)),
      actions,
    },
  ]
}
import { applyEmbeddedTreeTableRuntimeProps } from './runtime-tree-table'
import { buildFormGovernanceHookProps } from './form-governance-runtime'

export function buildRuntimeCrudProps(config = {}, { designPreview = false } = {}) {
  const options = config.options || {}
  // 表单设计器保存的 layout 是表单项配置的单一事实来源，优先于运行配置的平铺键
  const fdsSource = options.formDesignerSchema || config.formDesignerSchema
  const designerLayout = resolveDesignerFormLayout(fdsSource)
  const formOpenMode = resolveFormOpenMode(options, config, designerLayout)
  const governance = resolveDesignerFormGovernance(fdsSource)
  const configKey = String(config.configKey || '').trim()
  // 已发布对象：列表/详情走正式运行配置，避免 designPreview=1 在后端编译草稿/探库时挂死。
  // 前端 schema 仍可用 designPreview 的 render 结果（含未发布的默认值改动）。
  const publishStatus = String(config.publishStatus || '').trim().toUpperCase()
  const apiDesignPreview = designPreview && publishStatus !== 'PUBLISHED'
  const apiConfig = ensureRuntimeApiConfig(
    normalizeApiConfig(config.apiConfig, configKey, apiDesignPreview),
    configKey,
    apiDesignPreview,
  )
  const flatEditSchema = mergeDesignerEditSchema(
    normalizeFields(config.editSchema),
    fdsSource,
  )
  const uiDocument = fdsSource
    ? compileUiDocumentFromDesigner(fdsSource, { resolvedFields: flatEditSchema })
    : null
  const pageCustomActions = resolvePageCustomActions(config)
  const configuredRuntimeActions = mergeConfiguredRuntimeActions(options, pageCustomActions)
  const builtinRowActions = resolvePageBuiltinRowActions(config)
  const treeRuntime = Boolean(options.treeConfig?.enabled || config.treeConfig?.enabled)
  const baseProps = {
    searchSchema: normalizeFields(config.searchSchema),
    columns: composeActionColumns(
      normalizeColumns(config.columnsSchema, config.transConfig),
      builtinRowActions,
      configuredRuntimeActions.filter(action => String(action.position || 'row').toLowerCase() === 'row'),
      { treeRuntime },
    ),
    // 平铺 fields 保留给 fieldRefs 过滤；布局由 uiDocument / hydrateRuntimeFormLayout 合成
    editSchema: flatEditSchema,
    fieldCatalog: buildRuntimeFieldCatalog(config),
    childrenConfig: options.masterDetailConfig?.children || [],
    expandConfig: options.expandConfig || config.expandConfig || {},
    detailPanels: options.detailPanels || config.detailPanels || [],
    apiConfig,
    operationAccess: config.operationAccess,
    // 兜底根路径，避免 apiConfig.create 缺失时 POST 打到 axios baseURL（/dev-api）
    api: configKey ? `/ai/crud/${configKey}` : '',
    configKey,
    designPreview,
    layoutType: config.layoutType || options.layoutType || 'simple-crud',
    options,
    rowKey: config.rowKey || 'id',
    formOnly: options.formOnly ?? config.formOnly ?? false,
    formOnlyTitle: options.formOnlyTitle ?? config.formOnlyTitle,
    formOnlySubmitText: options.formOnlySubmitText ?? config.formOnlySubmitText,
    formOnlySuccessTitle: options.formOnlySuccessTitle ?? config.formOnlySuccessTitle,
    formOnlySuccessDescription: options.formOnlySuccessDescription ?? config.formOnlySuccessDescription,
    formOpenMode,
    tabWorkspace: options.tabWorkspace || config.tabWorkspace || {},
    modalType: resolveModalType(formOpenMode, options, config, designerLayout),
    modalWidth: designerLayout.modalWidth || options.modalWidth || config.modalWidth || '800px',
    detailModalWidth: designerLayout.detailModalWidth || options.detailModalWidth || config.detailModalWidth || 'min(1080px, 92vw)',
    drawerPlacement: designerLayout.drawerPlacement || options.drawerPlacement || config.drawerPlacement || 'right',
    editGridCols: designerLayout.gridColumns || options.editGridCols || config.editGridCols || 1,
    editLabelWidth: designerLayout.labelWidth || options.editLabelWidth || config.editLabelWidth || 'auto',
    editLabelPlacement: designerLayout.labelPlacement || options.editLabelPlacement || config.editLabelPlacement || 'left',
    editLabelAlign: designerLayout.labelAlign || options.editLabelAlign || config.editLabelAlign || 'right',
    editSize: designerLayout.size || options.editSize || config.editSize || 'medium',
    editEnableCollapse: designerLayout.enableCollapse ?? options.editEnableCollapse ?? config.editEnableCollapse ?? false,
    editMaxVisibleFields: numberOption(designerLayout.maxVisibleFields ?? options.editMaxVisibleFields ?? config.editMaxVisibleFields, 6),
    editShowFeedback: designerLayout.showFeedback ?? options.editShowFeedback ?? config.editShowFeedback ?? true,
    editFormClass: designerLayout.formClass || options.editFormClass || config.editFormClass || '',
    editFormStyle: designerLayout.formStyle || options.editFormStyle || config.editFormStyle,
    formAssets: options.formAssets || config.formAssets || [],
    // 表单设计器「自动化」配置（字段事件 / 初始化默认值）随运行配置下发，
    // 与 views/ai/crud-page.vue 的 buildRuntimeFormProfile 产出保持同构。
    fieldEvents: Array.isArray(governance.fieldEvents) ? governance.fieldEvents : [],
    formInit: governance.formInit && typeof governance.formInit === 'object' ? governance.formInit : {},
    // governance.events（afterLoad setFieldValue 等）→ beforeRenderForm / beforeSubmit / afterSubmit
    ...buildFormGovernanceHookProps(governance.events),
    editXGap: numberOption(designerLayout.columnGap ?? options.editXGap ?? config.editXGap, 12),
    editYGap: numberOption(designerLayout.rowGap ?? options.editYGap ?? config.editYGap, 8),
    tableRowGap: normalizeTableRowGap(options.tableRowGap ?? config.tableRowGap, 8),
    loadDetailOnEdit: options.loadDetailOnEdit ?? config.loadDetailOnEdit ?? true,
    searchGridCols: options.searchGridCols || config.searchGridCols || 4,
    showSearch: options.showSearch ?? config.showSearch ?? true,
    showPagination: options.showPagination ?? config.showPagination ?? true,
    hideAdd: options.hideAdd ?? config.hideAdd ?? false,
    hideBatchDelete: options.hideBatchDelete ?? config.hideBatchDelete ?? false,
    showImport: options.showImport ?? config.showImport ?? false,
    showExport: options.showExport ?? config.showExport ?? false,
    enableCustomQuery: options.enableCustomQuery ?? config.enableCustomQuery ?? true,
    customQueryConfigKey: config.configKey || '',
    // 左树右表：右表未开嵌入式树时强制关闭「添加下级」；已启用则跟随 options
    ...((() => {
      const layoutType = String(config.layoutType || options.layoutType || '')
      const embeddedOn = options.treeConfig?.enabled === true
        || options.treeConfig?.enabled === 1
        || options.treeConfig?.enabled === '1'
        || options.treeConfig?.enabled === 'true'
      if (layoutType === 'tree-crud' && !embeddedOn)
        return { enableTreeAddChild: false }
      return typeof options.enableTreeAddChild === 'boolean'
        ? { enableTreeAddChild: options.enableTreeAddChild }
        : {}
    })()),
    treeConfig: options.treeConfig && typeof options.treeConfig === 'object' ? options.treeConfig : {},
    // 左树 / TreeCrudTemplate 从 publicParams 读 orderBy；把 options.defaultSort 一并灌入
    publicParams: {
      ...(options.defaultSort && typeof options.defaultSort === 'object' ? options.defaultSort : {}),
      ...(options.publicParams || config.publicParams || {}),
    },
    publicQuery: { ...(options.publicQuery || config.publicQuery || {}) },
    formDefaultValues: { ...(options.formDefaultValues || config.formDefaultValues || {}) },
    submitDefaultParams: { ...(options.submitDefaultParams || config.submitDefaultParams || {}) },
    toolbarActions: Array.isArray(options.toolbarActions) ? options.toolbarActions : [],
    detailActions: Array.isArray(options.detailActions) ? options.detailActions : [],
    formActions: Array.isArray(options.formActions) ? options.formActions : [],
    rowActions: Array.isArray(options.rowActions) ? options.rowActions : [],
    // 设计器内置行操作改名/隐藏；区块合并时优先 blockProps，其次这里
    builtinRowActions,
    // 发布配置把自定义行按钮写在 options.rowActions；AiCrudPage 只读 runtimeActions 合并进操作列
    runtimeActions: configuredRuntimeActions,
    businessObjectCode: config.objectCode || options.businessObjectCode || '',
    showDataChangeLog: designerLayout.showDataChangeLog === true || options.showDataChangeLog === true,
    dataAuditObjectId: options.dataAuditObjectId || '',
    // 统一渲染协议（H5 / 多端可直接消费）
    uiDocument: uiDocument || null,
    protocolVersion: uiDocument ? UI_DOCUMENT_PROTOCOL_VERSION : null,
    // 列表自由布局 / 模型：门户与 GridBlockRenderer 据此决定是否改走 RuntimeListGridFlow
    pageSchema: config.pageSchema && typeof config.pageSchema === 'object' ? config.pageSchema : null,
    modelSchema: config.modelSchema && typeof config.modelSchema === 'object' ? config.modelSchema : null,
  }
  return applyEmbeddedTreeTableRuntimeProps(baseProps, config, { designPreview })
}

/**
 * 用页面资源绑定的 formDesignerSchema 覆盖运行 CRUD 的新增/编辑表单。
 * 业务对象 config 仍负责接口与列表列；表单布局/字段以绑定的页面表单为准。
 */
export function overlayFormDesignerOnRuntimeCrudProps(runtimeProps = null, formDesignerSchema = null) {
  if (!runtimeProps || typeof runtimeProps !== 'object')
    return runtimeProps
  if (!formDesignerSchema || typeof formDesignerSchema !== 'object')
    return runtimeProps
  const designerLayout = resolveDesignerFormLayout(formDesignerSchema)
  const formOpenMode = resolveFormOpenMode(runtimeProps.options || {}, runtimeProps, designerLayout)
  const governance = resolveDesignerFormGovernance(formDesignerSchema)
  // 切换页面表单时以设计器字段为准，不再把旧 editSchema 字段拼回来
  const designerFields = mergeDesignerEditSchema([], formDesignerSchema)
  const flatEditSchema = designerFields.length
    ? designerFields
    : mergeDesignerEditSchema(normalizeFields(runtimeProps.editSchema), formDesignerSchema)
  const uiDocument = compileUiDocumentFromDesigner(formDesignerSchema, { resolvedFields: flatEditSchema })
  return {
    ...runtimeProps,
    // 标记：新增/编辑已切到页面资源表单，后续勿再用列表 fieldRefs 裁切 editSchema
    pageFormAssetBound: true,
    editSchema: flatEditSchema,
    uiDocument: uiDocument || runtimeProps.uiDocument || null,
    protocolVersion: uiDocument ? UI_DOCUMENT_PROTOCOL_VERSION : runtimeProps.protocolVersion,
    formOpenMode,
    modalType: resolveModalType(formOpenMode, runtimeProps.options || {}, runtimeProps, designerLayout),
    modalWidth: designerLayout.modalWidth || runtimeProps.modalWidth || '800px',
    detailModalWidth: designerLayout.detailModalWidth || runtimeProps.detailModalWidth || 'min(1080px, 92vw)',
    drawerPlacement: designerLayout.drawerPlacement || runtimeProps.drawerPlacement || 'right',
    editGridCols: designerLayout.gridColumns || runtimeProps.editGridCols || 1,
    editLabelWidth: designerLayout.labelWidth || runtimeProps.editLabelWidth || 'auto',
    editLabelPlacement: designerLayout.labelPlacement || runtimeProps.editLabelPlacement || 'left',
    editLabelAlign: designerLayout.labelAlign || runtimeProps.editLabelAlign || 'right',
    editSize: designerLayout.size || runtimeProps.editSize || 'medium',
    editEnableCollapse: designerLayout.enableCollapse ?? runtimeProps.editEnableCollapse ?? false,
    editMaxVisibleFields: numberOption(
      designerLayout.maxVisibleFields ?? runtimeProps.editMaxVisibleFields,
      6,
    ),
    editShowFeedback: designerLayout.showFeedback ?? runtimeProps.editShowFeedback ?? true,
    editFormClass: designerLayout.formClass || runtimeProps.editFormClass || '',
    editFormStyle: designerLayout.formStyle || runtimeProps.editFormStyle,
    editXGap: numberOption(designerLayout.columnGap ?? runtimeProps.editXGap, 12),
    editYGap: numberOption(designerLayout.rowGap ?? runtimeProps.editYGap, 8),
    fieldEvents: Array.isArray(governance.fieldEvents) ? governance.fieldEvents : (runtimeProps.fieldEvents || []),
    formInit: governance.formInit && typeof governance.formInit === 'object'
      ? governance.formInit
      : (runtimeProps.formInit || {}),
    // 页面资源表单覆盖时同步治理事件钩子，避免仍用旧 form 的 beforeRenderForm
    ...buildFormGovernanceHookProps(governance.events),
    options: {
      ...(runtimeProps.options || {}),
      formDesignerSchema,
    },
  }
}

/** 按区块绑定的 formAssetId（或唯一表单兜底）取页面资源表单设计稿 */
export function resolveBoundFormDesignerSchema(block = {}, formAssets = []) {
  const assets = Array.isArray(formAssets) ? formAssets : []
  const explicit = String(block?.props?.formAssetId || '').trim()
  const fallback = assets.length === 1
    ? String(assets[0]?.id || assets[0]?.formKey || '').trim()
    : ''
  const key = explicit || fallback
  if (!key)
    return null
  const asset = assets.find(item => String(item?.id || item?.formKey || '').trim() === key)
  return asset?.formDesignerSchema || null
}

function normalizeApiConfig(apiConfig, configKey, designPreview) {
  const source = typeof apiConfig === 'string'
    ? safeParseJsonObject(apiConfig)
    : (apiConfig && typeof apiConfig === 'object' && !Array.isArray(apiConfig) ? apiConfig : {})
  return Object.fromEntries(Object.entries(source).map(([key, value]) => {
    const resolved = resolveCurrentConfigPlaceholder(value, configKey)
    // 已发布对象必须剥掉配置里自带的 designPreview=1，否则仍会打草稿路径并占死连接
    return [key, designPreview
      ? appendDesignPreviewToApiValue(resolved)
      : stripDesignPreviewFromApiValue(resolved)]
  }))
}

/** 补齐 CRUD 必备接口；缺 create 时新增会 POST 到空 URL（表现为 /dev-api 404）。 */
function ensureRuntimeApiConfig(apiConfig = {}, configKey = '', designPreview = false) {
  if (!configKey)
    return apiConfig
  const prefix = `/ai/crud/${configKey}`
  const defaults = {
    list: `get@${prefix}/page`,
    detail: `get@${prefix}/:id`,
    create: `post@${prefix}`,
    update: `put@${prefix}`,
    delete: `delete@${prefix}/:id`,
    import: `post@${prefix}/import`,
    export: `get@${prefix}/export`,
  }
  const next = { ...apiConfig }
  Object.entries(defaults).forEach(([key, value]) => {
    if (!String(next[key] || '').trim())
      next[key] = designPreview ? appendDesignPreviewToApiValue(value) : value
  })
  return next
}

function safeParseJsonObject(value = '') {
  try {
    const parsed = JSON.parse(String(value || ''))
    return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? parsed : {}
  }
  catch {
    return {}
  }
}

/**
 * 对单个 API 配置值追加 designPreview=1 参数（幂等）。
 * 值格式为 `method@url` 或纯 URL，参数追加在 URL 的 query string 中。
 */
export function appendDesignPreviewToApiValue(value) {
  const text = String(value || '').trim()
  if (!text || text.includes('designPreview='))
    return text
  // 值可能带 method 前缀（如 `get@/ai/crud/key/page`），需在 URL 部分追加参数。
  const atIndex = text.indexOf('@')
  const method = atIndex > -1 ? text.slice(0, atIndex) : ''
  const url = atIndex > -1 ? text.slice(atIndex + 1) : text
  const finalUrl = `${url}${url.includes('?') ? '&' : '?'}designPreview=1`
  return method ? `${method}@${finalUrl}` : finalUrl
}

/**
 * 去掉 API 配置值上的 designPreview 查询参数（幂等）。
 * 后端草稿 apiConfig 常自带 designPreview=1，已发布运行态必须剥掉，否则会一直走草稿 /page。
 */
export function stripDesignPreviewFromApiValue(value) {
  const text = String(value || '').trim()
  if (!text || !text.includes('designPreview='))
    return text
  const atIndex = text.indexOf('@')
  const method = atIndex > -1 ? text.slice(0, atIndex) : ''
  const rawUrl = atIndex > -1 ? text.slice(atIndex + 1) : text
  const qIndex = rawUrl.indexOf('?')
  if (qIndex < 0)
    return text
  const path = rawUrl.slice(0, qIndex)
  const search = rawUrl.slice(qIndex + 1)
  const kept = search
    .split('&')
    .map(part => part.trim())
    .filter(Boolean)
    .filter(part => !/^designPreview=/i.test(part))
  const nextUrl = kept.length ? `${path}?${kept.join('&')}` : path
  return method ? `${method}@${nextUrl}` : nextUrl
}

/**
 * 对 apiConfig 对象中的所有值追加 designPreview=1 参数（幂等）。
 * 空值会被过滤。
 */
export function appendDesignPreviewToApiConfig(apiConfig = {}) {
  return Object.fromEntries(Object.entries(apiConfig || {})
    .map(([key, value]) => [key, appendDesignPreviewToApiValue(value)])
    .filter(([, value]) => value))
}

export function isDesignPreviewCrudProps(runtimeCrudProps = {}) {
  return runtimeCrudProps.designPreview === true || runtimeCrudProps.draftOnly === true
}

/**
 * 静态结构预览只属于不可交互的设计画布。
 *
 * 正式应用运行页即使没有保存 previewLiveData（该字段只是设计器开关），也必须
 * 正常查询和提交；否则会被误判成静态预览并触发 beforeSubmit 拦截。
 */
export function shouldUseStaticCrudPreview({
  blockType = '',
  runtimeInteractive = false,
  previewLiveData = false,
  hasConfiguredRequest = false,
} = {}) {
  if (blockType !== 'AiCrudPage' || runtimeInteractive === true)
    return false
  return !(previewLiveData === true && hasConfiguredRequest === true)
}

export function resolveCurrentConfigPlaceholder(value, configKey) {
  const text = String(value || '').trim()
  if (!text)
    return ''
  if (!text.includes('/ai/crud/当前配置'))
    return text
  // 没有真实 configKey 时不要把占位字符串传到运行时，避免请求当前页面 URL。
  if (!configKey)
    return ''
  return text.replaceAll('/ai/crud/当前配置', `/ai/crud/${configKey}`)
}

export function resolveRuntimeBlockApi(value, configKey, designPreview = false) {
  const resolved = resolveCurrentConfigPlaceholder(value, configKey)
  return designPreview ? appendDesignPreviewToApiValue(resolved) : resolved
}

/** 将页面区块的列布局覆盖到已编译的运行列上。 */
export function applyTableColumnLayout(columns = [], blockProps = {}) {
  const globalAlign = normalizeAlign(blockProps.globalAlign)
  const settings = blockProps.fieldSettings && typeof blockProps.fieldSettings === 'object'
    ? blockProps.fieldSettings
    : {}
  return (Array.isArray(columns) ? columns : [])
    .filter((column) => {
      const key = canonicalFlowStatusCode(
        String(column?.prop || column?.field || column?.key || column?.dataIndex || '').trim(),
        column,
      )
      // 列表设计器眼睛隐藏写入 fieldSettings.visible=false，运行态必须尊重
      return key ? !isFieldExplicitlyHidden(settings, key) : true
    })
    .map((column) => {
      const key = canonicalFlowStatusCode(
        String(column?.prop || column?.field || column?.key || column?.dataIndex || '').trim(),
        column,
      )
      const setting = key ? (settings[key] || {}) : {}
      const fieldAlign = normalizeAlign(setting.align)
      const align = fieldAlign || globalAlign
      const next = { ...column }
      const title = String(setting.title || setting.label || '').trim()
      if (title)
        next.title = title
      if (setting.width !== undefined && setting.width !== null && setting.width !== '')
        next.width = setting.width
      if (setting.minWidth !== undefined && setting.minWidth !== null && setting.minWidth !== '')
        next.minWidth = setting.minWidth
      if (setting.fixed)
        next.fixed = setting.fixed
      else if (setting.fixed === '')
        delete next.fixed
      if (setting.renderType)
        next.renderType = setting.renderType
      if (setting.ellipsis === false)
        next.ellipsis = false
      else if (setting.ellipsis === true)
        next.ellipsis = { tooltip: true }
      if (align) {
        next.align = align
        next.titleAlign = align
      }
      return next
    })
}

export function normalizeTableRowGap(value, fallback = 8) {
  const number = Number(value)
  return Number.isFinite(number) ? Math.max(0, Math.min(32, number)) : fallback
}

/**
 * 解析 CRUD 区块自己的查询字段目录。
 *
 * 新协议以 props.searchFieldRefs 为准；只有旧区块没有该属性时，才兼容使用
 * 列表 fieldRefs，避免列表列调整后把查询条件错误地一起改掉。
 */
export function filterCrudItemsByFieldRefs(items = [], fieldRefs = []) {
  if (!Array.isArray(items) || !items.length)
    return Array.isArray(items) ? items : []
  if (!Array.isArray(fieldRefs) || !fieldRefs.length)
    return items
  const allow = new Set(fieldRefs.filter(Boolean).map(value => canonicalFlowStatusCode(String(value))))
  return items.filter((item) => {
    const key = canonicalFlowStatusCode(String(item?.prop || item?.field || item?.key || item?.dataIndex || '').trim())
    if (!key || item?.type === 'action' || item?.fixed === 'right' || key === 'action')
      return true
    return allow.has(key)
  })
}

/**
 * 列表列以 fieldRefs 为唯一顺序与成员来源；发布 columnsSchema 只提供标题/渲染等元数据。
 * 缺列时从字段目录补齐（常见如 id），避免设计态有列、预览/运行被求交吃掉。
 */
export function resolveColumnsByFieldRefs(columns = [], fieldRefs = [], fieldCatalog = []) {
  const source = Array.isArray(columns) ? columns : []
  const refs = Array.isArray(fieldRefs) ? fieldRefs.filter(Boolean) : []
  if (!refs.length)
    return source

  const byKey = new Map()
  source.forEach((column) => {
    const key = canonicalFlowStatusCode(
      String(column?.prop || column?.field || column?.key || column?.dataIndex || '').trim(),
      column,
    )
    if (key && !byKey.has(key))
      byKey.set(key, column)
  })

  const catalogByCode = new Map()
  ;(Array.isArray(fieldCatalog) ? fieldCatalog : []).forEach((field) => {
    const code = canonicalFlowStatusCode(String(field?.field || field?.fieldCode || '').trim(), field)
    if (code && !catalogByCode.has(code))
      catalogByCode.set(code, field)
  })

  const ordered = []
  const used = new Set()
  refs.forEach((ref) => {
    const key = canonicalFlowStatusCode(String(ref).trim())
    if (!key || used.has(key))
      return
    const existing = byKey.get(key)
    if (existing) {
      ordered.push(existing)
      used.add(key)
      return
    }
    const field = catalogByCode.get(key)
    if (field?.listVisible === false)
      return
    ordered.push({
      key,
      field: key,
      prop: key,
      dataIndex: key,
      title: field?.label || field?.fieldName || field?.title || key,
      listVisible: true,
      minWidth: Number(field?.width) || 110,
    })
    used.add(key)
  })

  source.forEach((column) => {
    const key = String(column?.prop || column?.field || column?.key || column?.dataIndex || '').trim()
    if (!key || used.has(key))
      return
    if (column?.type === 'action' || column?.fixed === 'right' || key === 'action' || key === 'actions' || key === '__actions') {
      ordered.push(column)
      used.add(key)
    }
  })
  return ordered
}

/** @deprecated 使用 resolveColumnsByFieldRefs；保留给旧调用方 */
export function ensureFieldRefColumns(columns = [], fieldRefs = [], fieldCatalog = []) {
  return resolveColumnsByFieldRefs(columns, fieldRefs, fieldCatalog)
}

/**
 * 平台后补的流程状态字段不能被应用页面块较早保存的 fieldRefs 快照吞掉。
 * 用户在页面块中显式隐藏该字段时仍尊重隐藏配置。
 */
export function isManagedBusinessFlowField(field = {}) {
  const fieldCode = String(field?.field || field?.fieldCode || field?.prop || field?.key || '').trim()
  const columnName = String(field?.columnName || '').trim()
  const managedBy = String(field?.advancedProps?.managedBy || field?.props?.advancedProps?.managedBy || '').toUpperCase()
  const dictType = String(field?.dictType || field?.props?.dictType || '').trim().toLowerCase()
  if (managedBy === 'BUSINESS_FLOW')
    return true
  if (isFlowStatusCode(fieldCode) || isFlowStatusCode(columnName))
    return true
  return dictType === 'business_flow_status'
}

export function includeManagedRuntimeFieldRefs(fieldRefs = [], fieldCatalog = [], fieldSettings = {}) {
  const refs = Array.isArray(fieldRefs) ? [...fieldRefs] : []
  if (!refs.length)
    return refs
  const seen = new Set(refs.filter(Boolean).map(value => canonicalFlowStatusCode(String(value))))
  ;(Array.isArray(fieldCatalog) ? fieldCatalog : []).forEach((field) => {
    const fieldCode = canonicalFlowStatusCode(String(field?.field || field?.fieldCode || '').trim(), field)
    const active = !['DISABLED', 'HIDDEN'].includes(String(field?.fieldStatus || '').toUpperCase())
    if (!fieldCode || !isManagedBusinessFlowField(field) || !active || field?.listVisible === false)
      return
    if (isFieldExplicitlyHidden(fieldSettings, fieldCode) || seen.has(fieldCode))
      return
    seen.add(fieldCode)
    refs.push(fieldCode)
  })
  return refs
}

/**
 * 当后端旧发布配置的 columnsSchema 漏了 flowStatus，但字段目录里已有时，运行态补一列。
 * 显式隐藏仍尊重 fieldSettings.visible = false。
 * 平台默认列：只要目录里有 flowStatus（按字段名），即使缺 managedBy / listVisible 也会补。
 */
export function ensureManagedFlowStatusColumns(columns = [], fieldCatalog = [], fieldSettings = {}) {
  const list = (Array.isArray(columns) ? columns : []).map((column) => {
    const rawKey = String(column?.prop || column?.key || column?.dataIndex || '').trim()
    const key = canonicalFlowStatusCode(rawKey, column)
    // 历史发布快照可能把数据库列名写进 prop/dataIndex；AiTable 取值按 prop 读取，
    // 因此这里必须把流程状态列统一成业务字段编码，避免“列存在但整列为空”。
    return isFlowStatusCode(key)
      ? { ...column, key: 'flowStatus', prop: 'flowStatus', dataIndex: 'flowStatus' }
      : { ...column }
  })
  const keys = new Set(list
    .map(column => canonicalFlowStatusCode(String(column?.prop || column?.field || column?.key || column?.dataIndex || '').trim(), column))
    .filter(Boolean))
  const managedFields = (Array.isArray(fieldCatalog) ? fieldCatalog : []).filter(field => isManagedBusinessFlowField(field))
  managedFields.forEach((field) => {
    const fieldCode = canonicalFlowStatusCode(String(field?.field || field?.fieldCode || '').trim(), field)
    const active = !['DISABLED', 'HIDDEN'].includes(String(field?.fieldStatus || '').toUpperCase())
    if (!fieldCode || !active || field?.listVisible === false)
      return
    if (isFieldExplicitlyHidden(fieldSettings, fieldCode) || keys.has(fieldCode))
      return
    keys.add(fieldCode)
    const dictType = String(field?.dictType || field?.props?.dictType || 'business_flow_status').trim()
    const column = {
      key: fieldCode,
      prop: fieldCode,
      field: fieldCode,
      title: field.label || field.fieldName || field.title || '流程状态',
      dataIndex: fieldCode,
      render: dictType ? { type: 'dictTag', dictType } : undefined,
    }
    const actionIndex = list.findIndex(item => ['action', 'actions', 'operation', 'operations']
      .includes(String(item?.key || item?.type || item?.prop || item?.field || '').toLowerCase())
      || item?.type === 'action'
      || item?.fixed === 'right')
    if (actionIndex >= 0)
      list.splice(actionIndex, 0, column)
    else
      list.push(column)
  })
  return list
}

function isFieldExplicitlyHidden(fieldSettings = {}, fieldCode = '') {
  if (!fieldSettings || typeof fieldSettings !== 'object')
    return false
  if (fieldSettings[fieldCode]?.visible === false)
    return true
  if (!isFlowStatusCode(fieldCode))
    return false
  return Object.entries(fieldSettings).some(([key, setting]) =>
    isFlowStatusCode(key) && setting?.visible === false)
}

/**
 * 列表设计选出的子表列是 modelCode__field。应用页区块的 fieldRefs 往往还是表单主表字段快照，
 * 会把已经编译进 columns 的子表列滤掉。编译结果里的子表列要保留。
 */
export function includeCompiledChildColumnRefs(fieldRefs = [], columns = []) {
  const refs = Array.isArray(fieldRefs) ? fieldRefs.filter(Boolean).map(String) : []
  if (!refs.length)
    return refs
  const seen = new Set(refs)
  ;(Array.isArray(columns) ? columns : []).forEach((column) => {
    const key = String(column?.prop || column?.field || column?.key || column?.dataIndex || '').trim()
    if (!key || !key.includes('__') || seen.has(key))
      return
    seen.add(key)
    refs.push(key)
  })
  return refs
}

export function resolveCrudSearchFieldCatalog(fields = [], block = {}) {
  const fieldMap = new Map((Array.isArray(fields) ? fields : []).flatMap((field) => {
    const fieldCode = field?.field || field?.fieldCode || field?.prop || field?.key
    return fieldCode ? [[fieldCode, { ...field, field: fieldCode, fieldCode }]] : []
  }))
  const hasSearchFieldRefs = Object.prototype.hasOwnProperty.call(block.props || {}, 'searchFieldRefs')
  const refs = hasSearchFieldRefs
    ? (Array.isArray(block.props?.searchFieldRefs) ? block.props.searchFieldRefs : [])
    : (fields || []).filter(field => field?.field && field.searchable === true).map(field => field.field)
  return (Array.isArray(refs) ? refs : [])
    .map((fieldCode) => {
      const sourceField = fieldMap.get(fieldCode)
      if (!sourceField)
        return null
      const setting = block.props?.searchFieldSettings?.[fieldCode] || {}
      const requestedQueryField = String(setting.queryField || '').trim()
      const queryField = fieldMap.get(requestedQueryField) || sourceField
      const queryFieldCode = queryField.field
      // 设计器可显式覆盖查询组件类型（如改成 dictSelect）；未配置时跟表单字段走
      const resolvedComponentType = setting.componentType
        || setting.type
        || queryField.componentType
        || sourceField.componentType
        || ''
      const optionSource = setting.optionSource
        || setting.props?.optionSource
        || queryField.optionSource
        || queryField.props?.optionSource
        || queryField.basicProps?.optionSource
        || sourceField.optionSource
        || sourceField.props?.optionSource
        || sourceField.basicProps?.optionSource
      return {
        ...sourceField,
        ...queryField,
        ...setting,
        field: queryFieldCode,
        fieldCode: queryFieldCode,
        sourceField: fieldCode,
        label: setting.label || sourceField.label || sourceField.fieldName || fieldCode,
        componentType: resolvedComponentType,
        queryType: setting.queryType || queryField.queryType || sourceField.queryType || 'eq',
        optionSource,
        props: {
          ...(sourceField.props || {}),
          ...(queryField.props || {}),
          ...(setting.props || {}),
          ...(optionSource ? { optionSource } : {}),
        },
      }
    })
    .filter(Boolean)
}

const SUPPORTED_SEARCH_TYPES = new Set([
  'eq',
  'ne',
  'like',
  'left_like',
  'right_like',
  'gt',
  'ge',
  'gte',
  'lt',
  'le',
  'lte',
  'in',
  'between',
  'is_null',
  'is_not_null',
])

/**
 * 页面查询方式属于动态 CRUD 控制信息，和用户输入值分开传输。
 */
export function buildCrudSearchTypeRequestParams(searchSchema = []) {
  const searchTypes = {}
  ;(Array.isArray(searchSchema) ? searchSchema : []).forEach((field) => {
    const fieldCode = String(field?.field || '').trim()
    const queryType = String(field?.queryType || field?.searchType || '').trim().toLowerCase()
    if (fieldCode && SUPPORTED_SEARCH_TYPES.has(queryType))
      searchTypes[fieldCode] = queryType
  })
  return Object.keys(searchTypes).length
    ? { _searchTypes: JSON.stringify(searchTypes) }
    : {}
}

/**
 * 构造真实 CRUD 预览的稳定请求身份。
 *
 * 预览结果状态会写回 block.props，但它不属于请求条件，不能因此再次加载列表。
 */
export function resolveCrudPreviewReloadKey(block = {}, runtimeCrudProps = {}) {
  const sourceBlock = block || {}
  const runtimeProps = runtimeCrudProps || {}
  const blockProps = sourceBlock.props || {}
  const previewLiveData = blockProps.previewLiveData === true
  return JSON.stringify({
    enabled: previewLiveData,
    mode: blockProps.previewMode || (previewLiveData ? 'realList' : 'mock'),
    recordId: String(blockProps.previewRecordId ?? ''),
    listApi: blockProps.listApi
      || blockProps.api
      || runtimeProps.apiConfig?.list
      || runtimeProps.api
      || '',
  })
}

function normalizeFields(fields) {
  return (Array.isArray(fields) ? fields : []).map(field => ({ ...field }))
}

/** 供应用页属性面板使用的统一字段目录，和实际 CRUD 列表/弹窗同源。 */
function buildRuntimeFieldCatalog(config = {}) {
  const fields = new Map()
  const append = (source = [], patch = {}) => {
    ;(Array.isArray(source) ? source : []).forEach((item) => {
      const rawField = item?.field || item?.fieldCode || item?.prop || item?.key || item?.dataIndex
      const field = canonicalFlowStatusCode(rawField, item)
      if (!field || ['action', 'actions', 'operation', 'operations'].includes(field))
        return
      const current = fields.get(field) || {}
      const merged = {
        ...current,
        ...item,
        ...patch,
        field,
        fieldCode: field,
        sourceField: item.sourceField || current.sourceField || field,
        fieldName: item.fieldName || item.label || item.title || current.fieldName || field,
        label: item.label || item.title || item.fieldName || current.label || field,
        fieldStatus: item.fieldStatus || current.fieldStatus || 'ENABLED',
      }
      // 平台流程状态默认列表可见；其它字段仍按显式配置，缺省 false。
      const defaultListVisible = isManagedBusinessFlowField(merged) ? true : false
      fields.set(field, {
        ...merged,
        listVisible: patch.listVisible ?? item.listVisible ?? current.listVisible ?? defaultListVisible,
        formVisible: patch.formVisible ?? item.formVisible ?? current.formVisible ?? false,
      })
    })
  }
  append(config.modelSchema?.fields || [])
  append(config.editSchema, { formVisible: true })
  append(config.columnsSchema, { listVisible: true })
  append(config.searchSchema, { searchable: true })
  return [...fields.values()]
}

/** 从 pageSchema 区块/table zone 读取操作配置列表 */
function resolvePageActionList(pageSchema, propName = 'builtinRowActions') {
  if (!pageSchema || typeof pageSchema !== 'object')
    return []
  const zones = Array.isArray(pageSchema.zones) ? pageSchema.zones : []
  const tableZone = zones.find(zone => String(zone?.zoneKey || '').toLowerCase() === 'table')
  if (Array.isArray(tableZone?.props?.[propName]) && tableZone.props[propName].length)
    return tableZone.props[propName]
  const grids = [
    pageSchema.listGridLayout,
    ...(Array.isArray(pageSchema.pages) ? pageSchema.pages.map(page => page?.gridLayout) : []),
  ]
  for (const grid of grids) {
    const items = Array.isArray(grid?.items) ? grid.items : []
    const hit = items.find(item => ['AiCrudPage', 'data-table', 'AiTable'].includes(item?.blockType)
      && Array.isArray(item?.props?.[propName])
      && item.props[propName].length)
    if (hit)
      return hit.props[propName]
  }
  // 允许显式空数组（全部隐藏）落在 table zone
  if (Array.isArray(tableZone?.props?.[propName]))
    return tableZone.props[propName]
  return []
}

/** 从 pageSchema / options 读取设计器保存的内置行操作覆盖；pageSchema 优先（草稿 SoT） */
export function resolvePageBuiltinRowActions(config = {}) {
  const fromPage = resolvePageActionList(config.pageSchema, 'builtinRowActions')
  if (fromPage.length)
    return fromPage
  const options = config.options || {}
  if (Array.isArray(options.builtinRowActions) && options.builtinRowActions.length)
    return options.builtinRowActions
  return fromPage
}

/** 从 pageSchema 读取自定义按钮（含行内「测试」），补 options.rowActions 落后于草稿的情况 */
export function resolvePageCustomActions(config = {}) {
  return resolvePageActionList(config.pageSchema, 'customActions')
}

/**
 * 按设计器 builtinRowActions 改写操作列中的内置按钮（改名/隐藏）。
 * 未配置时保持 columnsSchema 原样，兼容旧发布包。
 */
export function applyBuiltinRowActionsToColumns(columns = [], builtinRowActions = [], options = {}) {
  const hasOverrides = Array.isArray(builtinRowActions) && builtinRowActions.length > 0
  if (!hasOverrides)
    return Array.isArray(columns) ? columns : []
  const visibleBuiltins = resolveVisibleBuiltinRowActions(builtinRowActions, options)
  const visibleKeys = new Set(visibleBuiltins.map(item => String(item.key).toLowerCase()))
  const labelByKey = new Map(visibleBuiltins.map(item => [String(item.key).toLowerCase(), item]))
  return (Array.isArray(columns) ? columns : []).map((column) => {
    const key = String(column?.prop || column?.key || column?.dataIndex || '').trim().toLowerCase()
    const title = String(column?.label || column?.title || '').trim()
    const isAction = ['action', 'actions', 'operation', 'operations'].includes(key)
      || column?.type === 'action'
      || title === '操作'
    if (!isAction || !Array.isArray(column.actions))
      return column
    const customs = column.actions.filter(action => !isBuiltinRowActionKey(action?.key))
    const builtins = visibleBuiltins.map((item) => {
      const existing = column.actions.find(action => String(action?.key || '').toLowerCase() === String(item.key).toLowerCase())
      return {
        ...(existing || {}),
        key: item.key,
        label: item.label,
        type: item.type || existing?.type || 'default',
        position: 'row',
      }
    }).filter(item => visibleKeys.has(String(item.key).toLowerCase()))
    // labelByKey 仅用于保证覆盖项存在；避免 unused lint
    void labelByKey
    return {
      ...column,
      actions: [...builtins, ...customs],
    }
  })
}

/**
 * 把发布配置里分位置存放的自定义按钮（rowActions 等）合成 AiCrudPage.runtimeActions。
 * 缺 position 的行按钮按 row 处理，与设计器默认一致。
 */
export function mergeConfiguredRuntimeActions(options = {}, extraActions = []) {
  const buckets = [
    [options.runtimeActions, null],
    [options.rowActions, 'row'],
    [options.toolbarActions, 'toolbar'],
    [options.detailActions, 'detail'],
    [options.formActions, 'form'],
    [extraActions, null],
  ]
  const merged = []
  const seen = new Set()
  buckets.forEach(([list, defaultPosition]) => {
    ;(Array.isArray(list) ? list : []).forEach((action) => {
      if (!action || typeof action !== 'object' || action.visible === false)
        return
      const position = String(action.position || defaultPosition || '').trim().toLowerCase() || 'row'
      const key = String(action.key || action.actionCode || action.label || '').trim().toUpperCase()
      const dedupe = `${position}::${key || JSON.stringify(action)}`
      if (key && seen.has(dedupe))
        return
      if (key)
        seen.add(dedupe)
      merged.push({
        ...action,
        position,
      })
    })
  })
  return merged
}

/** 把自定义行按钮补进操作列 actions，避免只靠 runtimeActions 合并时列宽/更多折叠不同步 */
export function enrichActionColumnWithRowActions(columns = [], rowActions = []) {
  const extras = (Array.isArray(rowActions) ? rowActions : [])
    .filter(action => action && typeof action === 'object' && action.visible !== false)
    .map(action => ({
      ...action,
      position: String(action.position || 'row').trim().toLowerCase() || 'row',
    }))
    .filter(action => action.position === 'row')
  if (!extras.length)
    return Array.isArray(columns) ? columns : []
  return (Array.isArray(columns) ? columns : []).map((column) => {
    const key = String(column?.prop || column?.key || column?.dataIndex || '').trim().toLowerCase()
    const title = String(column?.label || column?.title || '').trim()
    const isAction = ['action', 'actions', 'operation', 'operations'].includes(key)
      || column?.type === 'action'
      || title === '操作'
    if (!isAction)
      return column
    const existing = Array.isArray(column.actions) ? column.actions : []
    const existingKeys = new Set(existing.map(item => String(item?.key || item?.actionCode || '').trim().toUpperCase()).filter(Boolean))
    const append = extras.filter((action) => {
      const actionKey = String(action.key || action.actionCode || '').trim().toUpperCase()
      return actionKey ? !existingKeys.has(actionKey) : true
    })
    if (!append.length)
      return column
    return {
      ...column,
      actions: [...existing, ...append],
      maxActionButtons: column.maxActionButtons || Math.min(3, existing.length + append.length),
    }
  })
}

function normalizeColumns(columns, transConfig = {}) {
  return (Array.isArray(columns) ? columns : []).map((column) => {
    const key = canonicalFlowStatusCode(column.prop || column.key || column.dataIndex || '', column)
    const next = isFlowStatusCode(key)
      ? { ...column, key: 'flowStatus', prop: 'flowStatus', dataIndex: 'flowStatus' }
      : { ...column, key, prop: key }
    const transform = transConfig?.[key]
    if (transform?.targetField && !next.render)
      next.renderConfig = { ...(next.renderConfig || {}), targetField: transform.targetField, type: transform.type }
    return next
  })
}

function isFlowStatusCode(value) {
  return String(value || '').replace(/[-_]/g, '').toLowerCase() === 'flowstatus'
}

function canonicalFlowStatusCode(value, field = {}) {
  const candidate = String(value || '').trim()
  const columnName = String(field?.columnName || '').trim()
  const dictType = String(field?.dictType || field?.props?.dictType || '').trim().toLowerCase()
  if (isFlowStatusCode(candidate) || isFlowStatusCode(columnName) || dictType === 'business_flow_status')
    return 'flowStatus'
  return candidate
}

function resolveFormOpenMode(options = {}, config = {}, designerLayout = {}) {
  const value = String(designerLayout.formOpenMode || designerLayout.modalType
    || options.formOpenMode || config.formOpenMode || options.modalType || config.modalType || 'modal').trim()
  return value.toLowerCase() === 'tabworkspace' ? 'tabWorkspace' : (['modal', 'drawer', 'flat'].includes(value.toLowerCase()) ? value.toLowerCase() : 'modal')
}

function resolveModalType(formOpenMode, options = {}, config = {}, designerLayout = {}) {
  if (['modal', 'drawer'].includes(formOpenMode))
    return formOpenMode
  const modalType = String(designerLayout.modalType || options.modalType || config.modalType || '').trim().toLowerCase()
  return ['modal', 'drawer'].includes(modalType) ? modalType : 'modal'
}

/** 提取表单设计器保存的 layout（兼容单表单与多表单结构）。 */
export function resolveDesignerFormLayout(formDesignerSchema) {
  if (!formDesignerSchema || typeof formDesignerSchema !== 'object')
    return {}
  if (Array.isArray(formDesignerSchema.forms) && formDesignerSchema.forms.length) {
    const defaultFormKey = formDesignerSchema.defaultFormKey
      || formDesignerSchema.settings?.defaultFormKey
    const form = formDesignerSchema.forms.find(item => item?.formKey === defaultFormKey)
      || formDesignerSchema.forms[0]
    const layout = (form?.schema || form)?.layout || {}
    return layout
  }
  return formDesignerSchema.layout || {}
}

/** 提取表单设计器保存的 governance（与 layout 取自同一个选中表单，兼容单表单与多表单结构）。 */
export function resolveDesignerFormGovernance(formDesignerSchema) {
  if (!formDesignerSchema || typeof formDesignerSchema !== 'object')
    return {}
  if (Array.isArray(formDesignerSchema.forms) && formDesignerSchema.forms.length) {
    const defaultFormKey = formDesignerSchema.defaultFormKey
      || formDesignerSchema.settings?.defaultFormKey
    const form = formDesignerSchema.forms.find(item => item?.formKey === defaultFormKey)
      || formDesignerSchema.forms[0]
    const schema = form?.schema || form || {}
    return schema.settings?.governance || schema.governance || {}
  }
  return formDesignerSchema.settings?.governance || formDesignerSchema.governance || {}
}

/**
 * 将设计器组件合并进平铺 editSchema，并叠 visibility。
 * 低代码运行若只用发布态 editSchema，设计器新拖入的字段不在 fields 里，
 * 随后 uiDocument 布局解析会因 fieldMap 缺键把整字段静默丢掉，表现为「组件看不见」。
 * 与 views/ai/crud-page.vue#buildRuntimeFormProfile 对齐：以设计器组件为字段事实来源。
 */
export function mergeDesignerEditSchema(fields = [], formDesignerSchema = null) {
  const baseList = Array.isArray(fields)
    ? fields.filter(field => field && typeof field === 'object')
    : []
  const components = flattenDesignerFieldComponents(formDesignerSchema)
  if (!components.length)
    return applyDesignerVisibilityToFields(baseList, formDesignerSchema)

  const baseMap = new Map()
  baseList.forEach((field) => {
    const code = String(field.field || field.fieldCode || '').trim()
    if (code)
      baseMap.set(code, field)
  })

  const merged = []
  const used = new Set()
  const visibilityMap = collectDesignerFieldVisibility(formDesignerSchema)
  components.forEach((component) => {
    const next = buildRuntimeFieldFromDesignerComponent(component, baseMap)
    if (!next?.field)
      return
    used.add(next.field)
    merged.push(next)
  })

  baseList.forEach((field) => {
    const code = String(field.field || field.fieldCode || '').trim()
    if (!code || used.has(code))
      return
    const visibility = visibilityMap.get(code)
    if (visibility?.hidden === true)
      return
    if (!visibility) {
      merged.push({ ...field, props: { ...(field.props || {}) } })
      return
    }
    const next = {
      ...field,
      props: { ...(field.props || {}) },
      visibility: {
        ...(field.visibility || {}),
        ...visibility,
      },
    }
    if (visibility.readonly === true) {
      next.readonly = true
      next.disabled = true
      next.props.readonly = true
      next.props.disabled = true
    }
    merged.push(next)
  })
  return merged
}

function flattenDesignerFieldComponents(formDesignerSchema) {
  const list = []
  if (!formDesignerSchema || typeof formDesignerSchema !== 'object')
    return list

  let schema = formDesignerSchema
  if (Array.isArray(formDesignerSchema.forms) && formDesignerSchema.forms.length) {
    const defaultFormKey = formDesignerSchema.defaultFormKey
      || formDesignerSchema.settings?.defaultFormKey
    const form = formDesignerSchema.forms.find(item => item?.formKey === defaultFormKey)
      || formDesignerSchema.forms[0]
    schema = form?.schema || form || {}
  }

  const walk = (nodes = []) => {
    ;(Array.isArray(nodes) ? nodes : []).forEach((component) => {
      if (!component || typeof component !== 'object')
        return
      const code = String(component.fieldBinding?.fieldCode || component.field || component.fieldCode || '').trim()
      if (code)
        list.push(component)
      if (Array.isArray(component.children) && component.children.length)
        walk(component.children)
    })
  }
  walk(schema.components || schema.settings?.components || [])
  return list
}

function buildRuntimeFieldFromDesignerComponent(component = {}, baseFieldMap = new Map()) {
  const fieldCode = String(component.fieldBinding?.fieldCode || component.field || component.fieldCode || '').trim()
  if (!fieldCode)
    return null
  const visibility = component.visibility && typeof component.visibility === 'object'
    ? component.visibility
    : {}
  const base = baseFieldMap.get(fieldCode) || { field: fieldCode, type: 'input', label: fieldCode }
  const props = { ...(base.props || {}), ...(component.props || {}) }
  const hasVisibilityRules = hasDesignerRuntimeVisibilityRules({ ...component, props })
  // 静态隐藏且无条件规则时不进表单；有条件规则时保留，交给运行态 resolveRuntimeControl
  if (visibility.hidden === true && !hasVisibilityRules)
    return null
  const validation = component.validation || {}
  const generation = props.generation
  const generationEnabled = generation && typeof generation === 'object'
    && generation.enabled !== false
    && Boolean(generation.ruleCode || generation.codeRuleCode)
  // 设计器显式 visibility.readonly 优先于发布态 fields 基座只读；
  // 取消「只读」后必须能录入，不能被 base.readonly / 旧 props 残值钉死。
  const hasExplicitReadonly = Object.prototype.hasOwnProperty.call(visibility, 'readonly')
  const readonly = generationEnabled || (
    hasExplicitReadonly
      ? visibility.readonly === true
      : base.readonly === true
  )
  if (readonly) {
    props.readonly = true
    props.disabled = true
  }
  else {
    // 设计器已取消只读/禁用时，清掉基座与历史 props 残值
    if (hasExplicitReadonly && visibility.readonly === false)
      props.readonly = false
    if (component.props?.readonly === false)
      props.readonly = false
    if (component.props?.disabled === false)
      props.disabled = false
    else if (hasExplicitReadonly && visibility.readonly === false && component.props?.disabled !== true)
      props.disabled = false
  }
  // 自动编号新增态为空；仍显示「请输入」会让客户误以为坏了
  if (generationEnabled) {
    const ph = String(props.placeholder || base.placeholder || '').trim()
    if (!ph || ph.startsWith('请填写') || ph.startsWith('请输入') || ph.startsWith('占位'))
      props.placeholder = '保存后自动生成'
  }
  const designerStyle = props.__designerStyle && typeof props.__designerStyle === 'object'
    ? props.__designerStyle
    : null
  const inlineStyle = designerStyle
    ? {
        ...(designerStyle.customStyle && typeof designerStyle.customStyle === 'object'
          ? designerStyle.customStyle
          : {}),
        ...(designerStyle.width ? { width: designerStyle.width } : {}),
        ...(designerStyle.height ? { height: designerStyle.height } : {}),
        ...(designerStyle.minHeight ? { minHeight: designerStyle.minHeight } : {}),
        ...(designerStyle.backgroundColor ? { backgroundColor: designerStyle.backgroundColor } : {}),
        ...(designerStyle.borderColor ? { borderColor: designerStyle.borderColor } : {}),
        ...(designerStyle.borderStyle ? { borderStyle: designerStyle.borderStyle } : {}),
        ...(designerStyle.borderRadius ? { borderRadius: designerStyle.borderRadius } : {}),
        ...(designerStyle.boxShadow ? { boxShadow: designerStyle.boxShadow } : {}),
        ...(designerStyle.opacity != null && designerStyle.opacity !== ''
          ? { opacity: designerStyle.opacity }
          : {}),
      }
    : {}
  return {
    ...base,
    field: fieldCode,
    label: component.label || base.label || fieldCode,
    type: normalizeDesignerRuntimeFieldType(component.componentKey || base.type),
    required: validation.required ?? base.required,
    readonly,
    // props 已合并 component over base；显式可编辑时不要再被 base.disabled 钉回
    disabled: readonly || props.disabled === true,
    hidden: visibility.hidden === true,
    visibility: {
      ...(base.visibility || {}),
      ...visibility,
    },
    defaultValue: props.defaultValue ?? base.defaultValue,
    dictType: props.dictType || base.dictType,
    validation,
    // AiFormItem.getPlaceholder 优先读顶层 placeholder
    placeholder: props.placeholder ?? base.placeholder,
    // 设计态样式贯通到运行态，避免预览/发布丢字号颜色边距
    style: Object.keys(inlineStyle).length ? { ...(base.style || {}), ...inlineStyle } : base.style,
    formItemStyle: Object.keys(inlineStyle).length
      ? { ...(base.formItemStyle || {}), ...inlineStyle }
      : base.formItemStyle,
    props,
  }
}

function hasDesignerRuntimeVisibilityRules(target = {}) {
  const rules = target.props?.runtimeRules || target.runtimeRules || []
  if (!Array.isArray(rules) || !rules.length)
    return false
  return rules.some((rule) => {
    if (!rule || rule.enabled === false)
      return false
    const effect = rule.effect || rule
    return Object.prototype.hasOwnProperty.call(effect, 'visible')
      || Object.prototype.hasOwnProperty.call(effect, 'hidden')
      || effect.whenUnmatched === 'hidden'
      || effect.whenUnmatched === 'visible'
  })
}

function normalizeDesignerRuntimeFieldType(componentKey = '') {
  const key = String(componentKey || '').trim()
  const map = {
    inputNumber: 'number',
    integer: 'number',
    money: 'number',
    dictSelect: 'select',
    orgTreeSelect: 'treeSelect',
    deptTreeSelect: 'treeSelect',
    departmentTreeSelect: 'treeSelect',
    regionTreeSelect: 'treeSelect',
    userSelect: 'select',
    imageUpload: 'imageUpload',
    fileUpload: 'fileUpload',
  }
  return map[key] || key || 'input'
}

/**
 * 将设计器组件的 visibility.readonly / hidden 叠到平铺 editSchema。
 * 低代码运行页原先只编译 uiDocument 布局，字段定义仍用发布态 editSchema，
 * 导致「只读」等状态有的链路生效、有的完全丢失。
 *
 * 优先使用 mergeDesignerEditSchema（会补齐设计器新增字段）；本函数保留给仅需叠 visibility 的调用方。
 */
export function applyDesignerVisibilityToFields(fields = [], formDesignerSchema = null) {
  const list = Array.isArray(fields) ? fields.map(field => (field && typeof field === 'object' ? { ...field } : field)) : []
  const visibilityMap = collectDesignerFieldVisibility(formDesignerSchema)
  if (!visibilityMap.size)
    return list

  return list
    .map((field) => {
      if (!field || typeof field !== 'object')
        return field
      const code = String(field.field || field.fieldCode || '').trim()
      if (!code || !visibilityMap.has(code))
        return field
      const visibility = visibilityMap.get(code)
      if (visibility.hidden === true)
        return null
      const next = {
        ...field,
        props: { ...(field.props || {}) },
        visibility: {
          ...(field.visibility || {}),
          ...visibility,
        },
      }
      if (visibility.readonly === true) {
        next.readonly = true
        next.disabled = true
        next.props.readonly = true
        next.props.disabled = true
      }
      return next
    })
    .filter(Boolean)
}

function collectDesignerFieldVisibility(formDesignerSchema) {
  const map = new Map()
  if (!formDesignerSchema || typeof formDesignerSchema !== 'object')
    return map

  let schema = formDesignerSchema
  if (Array.isArray(formDesignerSchema.forms) && formDesignerSchema.forms.length) {
    const defaultFormKey = formDesignerSchema.defaultFormKey
      || formDesignerSchema.settings?.defaultFormKey
    const form = formDesignerSchema.forms.find(item => item?.formKey === defaultFormKey)
      || formDesignerSchema.forms[0]
    schema = form?.schema || form || {}
  }

  const walk = (nodes = []) => {
    ;(Array.isArray(nodes) ? nodes : []).forEach((component) => {
      if (!component || typeof component !== 'object')
        return
      const code = String(component.fieldBinding?.fieldCode || component.field || component.fieldCode || '').trim()
      const visibility = component.visibility && typeof component.visibility === 'object'
        ? component.visibility
        : null
      if (code && visibility) {
        map.set(code, {
          hidden: visibility.hidden === true,
          readonly: visibility.readonly === true,
        })
      }
      if (Array.isArray(component.children) && component.children.length)
        walk(component.children)
    })
  }
  walk(schema.components || schema.settings?.components || [])
  return map
}

function numberOption(value, fallback) {
  const number = Number(value)
  return Number.isFinite(number) && number >= 0 ? number : fallback
}

function normalizeAlign(value) {
  const align = String(value || '').trim().toLowerCase()
  return ['left', 'center', 'right'].includes(align) ? align : ''
}
