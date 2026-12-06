import { readDataAuditMeta } from '../../data-audit/data-audit-submit'

const standardOperations = {
  detail: { method: 'get', suffix: '/:id' },
  export: { method: 'post', suffix: '/export' },
  create: { method: 'post', suffix: '' },
  update: { method: 'put', suffix: '' },
  delete: { method: 'delete', suffix: '/:id' },
  batchDelete: { method: 'delete', suffix: '/:id' },
  auditRemove: { method: 'delete', suffix: '/:id' },
}

// 权限属于当前对象的标准接口。自定义接口继续使用它自己的权限和按钮规则。
export function allowsRuntimeCrudOperation(access, operation, endpoint) {
  if (!access?.configKey || access[operation] !== false)
    return true
  if (!endpoint)
    return false

  const { method, suffix } = standardOperations[operation]
  const api = String(endpoint).trim()
  const separator = api.indexOf('@')
  const configuredMethod = separator < 0 ? method : api.slice(0, separator).toLowerCase()
  const path = api.slice(separator + 1).split('?')[0].replace('/{id}', '/:id')
  const httpMethod = configuredMethod === 'postencrypt' ? 'post' : configuredMethod
  return httpMethod !== method || path !== `/ai/crud/${access.configKey}${suffix}`
}

export function canCreateRuntimeRecord(props) {
  return allowsRuntimeCrudOperation(props.operationAccess, 'create', props.apiConfig?.create || props.apiConfig?.add)
}

export function canEditRuntimeRecord(props) {
  return allowsRuntimeCrudOperation(props.operationAccess, 'update', props.apiConfig?.update)
    && (!props.loadDetailOnEdit || allowsRuntimeCrudOperation(props.operationAccess, 'detail', props.apiConfig?.detail))
}

export function canDeleteRuntimeRecord(props, row, batch = false) {
  const endpoint = props.apiConfig?.delete
  const meta = readDataAuditMeta(row)
  const operation = batch ? 'batchDelete' : 'delete'
  if (meta?.enabled === true)
    return allowsRuntimeCrudOperation(props.operationAccess, 'auditRemove', endpoint)
  return allowsRuntimeCrudOperation(props.operationAccess, operation, endpoint)
    || (meta == null && !!props.dataAuditObjectId
      && allowsRuntimeCrudOperation(props.operationAccess, 'auditRemove', endpoint))
}

export function isRuntimeCrudRowActionAllowed(props, action, row) {
  switch (action.key) {
    case 'detail': return allowsRuntimeCrudOperation(props.operationAccess, 'detail', props.apiConfig?.detail)
    case 'addChild': return canCreateRuntimeRecord(props)
    case 'edit': return canEditRuntimeRecord(props)
    case 'delete': return canDeleteRuntimeRecord(props, row)
    default: return allowsRuntimeFlowAction(props.operationAccess, action)
  }
}

export function allowsRuntimeFlowAction(access, action) {
  const type = String(action?.actionType || action?.key || '').toUpperCase()
  if (type === 'START_FLOW')
    return access?.flowActions?.startFlow !== false
  if (type === 'RESUBMIT_FLOW')
    return access?.flowActions?.resubmitFlow !== false
  return access?.flowActions?.[action?.key] !== false
}
