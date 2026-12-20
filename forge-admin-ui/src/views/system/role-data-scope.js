// 与后端 SystemConstants.UserType 和 RoleDataScope 的取值一致。
const ROLE_USER_TYPE = Object.freeze({ SYSTEM_ADMIN: 0, TENANT_ADMIN: 1, NORMAL_USER: 2 })
export const ROLE_DATA_SCOPE = Object.freeze({ ALL: 1, TENANT: 2, ORG: 3, ORG_AND_CHILD: 4, SELF: 5, LEGACY_TENANT: 6, REGION: 7, CUSTOM: 8 })

export function isLegacyTenantScope(value) {
  return Number(value) === ROLE_DATA_SCOPE.LEGACY_TENANT
}

function requiredUserType(dataScope) {
  switch (Number(dataScope)) {
    case ROLE_DATA_SCOPE.ALL: return ROLE_USER_TYPE.SYSTEM_ADMIN
    case ROLE_DATA_SCOPE.TENANT:
    case ROLE_DATA_SCOPE.LEGACY_TENANT: return ROLE_USER_TYPE.TENANT_ADMIN
    default: return ROLE_USER_TYPE.NORMAL_USER
  }
}

export function canBindRoleDataScope(dataScope, userType) {
  const type = typeof userType === 'string' && userType.trim() ? Number(userType) : userType
  const normalizedType = Object.values(ROLE_USER_TYPE).includes(type) ? type : ROLE_USER_TYPE.NORMAL_USER
  return normalizedType <= requiredUserType(dataScope)
}

export function roleAssignmentUserType(userStore, formData) {
  return userStore?.isAdmin && formData?.userType != null ? formData.userType : ROLE_USER_TYPE.NORMAL_USER
}

function canSetRoleDataScope(dataScope, userStore, targetUserType) {
  const operatorType = userStore?.isAdmin
    ? ROLE_USER_TYPE.SYSTEM_ADMIN
    : Number(userStore?.userType) === ROLE_USER_TYPE.TENANT_ADMIN ? ROLE_USER_TYPE.TENANT_ADMIN : ROLE_USER_TYPE.NORMAL_USER
  return canBindRoleDataScope(dataScope, operatorType)
    && (targetUserType == null || canBindRoleDataScope(dataScope, targetUserType))
}

export function resolveManageableDataScopeOptions(dataScopeOptions = [], userStore, targetUserType) {
  return dataScopeOptions.filter(option => !isLegacyTenantScope(option.value) && canSetRoleDataScope(option.value, userStore, targetUserType))
}

function moduleDeclaresCapabilities(module) {
  return module != null && ['supportSelf', 'supportOrg', 'supportRegion', 'supportTenant']
    .some(key => Object.prototype.hasOwnProperty.call(module, key))
}

/**
 * 页面级数据范围选项：仅展示该页「数据权限配置」已接入的限制能力（与角色默认全集选项区分）。
 * ALL 不是配置页上的「限制范围」开关，页面覆盖列表不展示。
 * 旧后端未下发 support* 时保持原全集，避免误滤空。
 */
export function isPageDataScopeSupportedByModule(dataScope, module) {
  if (!moduleDeclaresCapabilities(module) || dataScope == null || dataScope === '')
    return true
  switch (Number(dataScope)) {
    case ROLE_DATA_SCOPE.SELF:
      return Boolean(module.supportSelf)
    case ROLE_DATA_SCOPE.ORG:
    case ROLE_DATA_SCOPE.ORG_AND_CHILD:
    case ROLE_DATA_SCOPE.CUSTOM:
      return Boolean(module.supportOrg)
    case ROLE_DATA_SCOPE.REGION:
      return Boolean(module.supportRegion)
    case ROLE_DATA_SCOPE.TENANT:
    case ROLE_DATA_SCOPE.LEGACY_TENANT:
      return Boolean(module.supportTenant)
    case ROLE_DATA_SCOPE.ALL:
      return false
    default:
      return false
  }
}

export function resolvePageDataScopeOptions(dataScopeOptions = [], module, labels = []) {
  const options = [...(dataScopeOptions || [])]
  if (!moduleDeclaresCapabilities(module))
    return options
  if (module.supportSelf && !options.some(option => Number(option.value) === ROLE_DATA_SCOPE.SELF)) {
    const selfLabel = (labels || []).find(option => Number(option.value) === ROLE_DATA_SCOPE.SELF)?.label
    options.push({ value: ROLE_DATA_SCOPE.SELF, label: selfLabel || '本人数据' })
  }
  return options.filter(option => isPageDataScopeSupportedByModule(option.value, module))
}

function hasScopeColumn(value) {
  return String(value || '').trim() !== ''
}

export function buildDataScopeCapabilityMap(configs = []) {
  const map = new Map()
  for (const config of configs || []) {
    if (Number(config?.enabled) === 0)
      continue
    const code = String(config?.resourceCode || '').trim()
    if (!code)
      continue
    const prev = map.get(code) || {
      supportSelf: false,
      supportOrg: false,
      supportRegion: false,
      supportTenant: false,
      flowRelatedVisible: false,
    }
    map.set(code, {
      supportSelf: prev.supportSelf || hasScopeColumn(config.userIdColumn),
      supportOrg: prev.supportOrg || hasScopeColumn(config.orgIdColumn),
      supportRegion: prev.supportRegion || hasScopeColumn(config.regionCodeColumn),
      supportTenant: prev.supportTenant || hasScopeColumn(config.tenantIdColumn),
      flowRelatedVisible: prev.flowRelatedVisible || Number(config.flowRelatedVisible) === 1,
    })
  }
  return map
}

export function mergeModuleDataScopeCapabilities(modules = [], capabilityMap) {
  if (!capabilityMap || capabilityMap.size === 0)
    return modules || []
  return (modules || []).map((module) => {
    const caps = capabilityMap.get(module.moduleCode)
    return caps ? { ...module, ...caps } : module
  })
}

export function roleDataScopeLabel(value, options = []) {
  if (value == null || value === '')
    return '未设置'
  const legacy = isLegacyTenantScope(value)
  const code = legacy ? ROLE_DATA_SCOPE.TENANT : Number(value)
  const label = options.find(option => Number(option.value) === code)?.label
  if (legacy)
    return `${label || '本租户数据'}（历史配置）`
  return label || (code === ROLE_DATA_SCOPE.CUSTOM ? '自定义组织' : `范围 ${value}`)
}

const scopeIcons = {
  [ROLE_DATA_SCOPE.ALL]: 'i-material-symbols:public',
  [ROLE_DATA_SCOPE.TENANT]: 'i-material-symbols:domain',
  [ROLE_DATA_SCOPE.ORG]: 'i-material-symbols:groups',
  [ROLE_DATA_SCOPE.ORG_AND_CHILD]: 'i-material-symbols:hub',
  [ROLE_DATA_SCOPE.SELF]: 'i-material-symbols:person',
  [ROLE_DATA_SCOPE.LEGACY_TENANT]: 'i-material-symbols:domain',
  [ROLE_DATA_SCOPE.REGION]: 'i-material-symbols:map',
  [ROLE_DATA_SCOPE.CUSTOM]: 'i-material-symbols:account-tree-outline',
}

/** 动态 :class / 下拉 options 用到的图标，必须进 Uno safelist */
export const ROLE_DATA_SCOPE_ICONS = Object.freeze([
  ...new Set([
    ...Object.values(scopeIcons),
    'i-material-symbols:account-tree',
    'i-material-symbols:database',
  ]),
])

export function roleDataScopeIcon(value) {
  return value == null ? 'i-material-symbols:account-tree' : scopeIcons[Number(value)] || 'i-material-symbols:database'
}

export function roleDataScopeBindingHint(dataScope) {
  switch (requiredUserType(dataScope)) {
    case ROLE_USER_TYPE.SYSTEM_ADMIN: return '仅系统管理员可绑定'
    case ROLE_USER_TYPE.TENANT_ADMIN: return '租户管理员或系统管理员可绑定'
    default: return ''
  }
}

export function roleDataScopeOptionLabel(label, dataScope) {
  const hint = roleDataScopeBindingHint(dataScope)
  return hint ? `${label}（${hint}）` : label
}
