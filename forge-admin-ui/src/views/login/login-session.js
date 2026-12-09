import { lStorage } from '@/utils'
import { initKeyExchange } from '@/utils/crypto/key-exchange'
import { request } from '@/utils/http'

export function normalizeTenantId(value) {
  if (Array.isArray(value)) {
    const first = value.find(item => item !== null && item !== undefined && item !== '')
    return normalizeTenantId(first)
  }
  if (value === null || value === undefined || value === '')
    return null
  const parsed = Number(value)
  return Number.isNaN(parsed) ? null : parsed
}

export async function hydrateLoginSession(data, authStore, userStore, { trackPasswordChange = false } = {}) {
  authStore.resetLoginState({ resetAuth: false })
  const accessToken = data.accessToken || data.token

  if (accessToken) {
    authStore.setToken({
      accessToken,
      tokenType: data.tokenType || 'Bearer',
      expiresIn: data.expiresIn,
    })

    try {
      await initKeyExchange(request, accessToken)
    }
    catch (error) {
      console.warn('密钥交换失败，将使用降级方案:', error)
    }
  }

  if (data.userInfo) {
    const loginUser = data.userInfo
    if (trackPasswordChange)
      loginUser.forcePasswordChange = data.forcePasswordChange === true || loginUser.forcePasswordChange === true
    userStore.setUser(resolveLoginUser(loginUser, trackPasswordChange))
    lStorage.set('userInfo', loginUser)
  }
  return accessToken
}

function resolveLoginUser(loginUser, trackPasswordChange) {
  return {
    id: loginUser.userId,
    username: loginUser.username,
    nickName: loginUser.realName || loginUser.username,
    email: loginUser.email,
    phone: loginUser.phone,
    avatar: loginUser.avatar,
    userType: loginUser.userType,
    userStatus: loginUser.userStatus,
    ...(trackPasswordChange ? { forcePasswordChange: loginUser.forcePasswordChange } : {}),
    tenantId: loginUser.tenantId,
    tenantName: loginUser.tenantName,
    tenantIds: loginUser.tenantIds || [],
    roleIds: loginUser.roleIds || [],
    roleKeys: loginUser.roleKeys || [],
    permissions: loginUser.permissions || [],
    apiPermissions: loginUser.apiPermissions || [],
    orgIds: loginUser.orgIds || [],
    mainOrgId: loginUser.mainOrgId,
    roles: loginUser.roleKeys ? Array.from(loginUser.roleKeys) : [],
    userInfo: loginUser,
  }
}
