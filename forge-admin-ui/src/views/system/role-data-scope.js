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
