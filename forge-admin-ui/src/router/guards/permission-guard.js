import api from '@/api'
import { WHITE_LIST } from '@/config/whitelist.config.js'
import { useAppStore, useAuthStore, usePermissionStore, useTenantStore, useUserStore } from '@/store'
import { getPermissions, getUserInfo } from '@/store/helper'
import { lStorage, request } from '@/utils'
import { initWebSocketClient } from '@/utils/websocket'
import { initKeyExchange } from '@/utils/crypto/key-exchange'
import { ensureClientHomeUrlsLoaded, SSO_BRIDGE_ROUTE } from '@/utils/sso-target'
import { applyTenantConfig, ensureTenantBranding } from '@/utils/tenant-config'
import { canAccessHiddenOpenPlatformTool, normalizeOpenPlatformPath } from '../open-platform-routes'
import {
  isApplicationPortalPath,
  isApplicationRuntimePath,
} from '../shell-layout'
import { recoverFromAuthBootstrapFailure } from './auth-bootstrap-recovery'

export { isApplicationPortalPath }

const AUTH_ROUTE_ALLOWLIST = new Set([
  '/',
  '/home',
  '/profile',
  '/system/notice-list',
  '/mcp-authorize',
  '/403',
  // 外链本站嵌入：菜单 path 是 https://…，实际跳 /iframe?page=…，不能按菜单 accessRoutes 校验
  '/iframe',
  // SSO 桥接页：菜单 path 是子系统目标（如 /project/items），实际跳转到此路由，不能按菜单 accessRoutes 校验
  SSO_BRIDGE_ROUTE,
])

const AUTH_ROUTE_PREFIX_ALLOWLIST = [
  '/workspace',
]

const PASSWORD_CHANGE_ROUTE = '/profile'

function normalizeRoutePath(path) {
  const value = String(path || '').trim()
  if (!value)
    return ''
  const [pathWithoutHash] = value.split('#')
  const [pathname] = pathWithoutHash.split('?')
  const normalized = String(pathname || '').replace(/\/+/g, '/')
  if (!normalized || normalized === '/')
    return normalized
  return normalized.startsWith('/') ? normalized : `/${normalized}`
}

/** 打印工作台合并后菜单仅保留 /print；旧深链仍指向同页组件。 */
const PRINT_WORKSPACE_ALIASES = new Set([
  '/print/templates',
  '/print/sources',
  '/print/bindings',
])

function normalizePrintWorkspacePath(path) {
  const normalized = normalizeRoutePath(path)
  if (PRINT_WORKSPACE_ALIASES.has(normalized))
    return '/print'
  return normalized
}

/** 按路径段匹配，支持菜单里的 :param；不用动态 RegExp，避免路径被当成正则扫描。 */
function isSameRoutePath(routePath, targetPath) {
  const normalizedRoutePath = normalizePrintWorkspacePath(normalizeOpenPlatformPath(normalizeRoutePath(routePath)))
  const normalizedTargetPath = normalizePrintWorkspacePath(normalizeOpenPlatformPath(normalizeRoutePath(targetPath)))
  if (!normalizedRoutePath || !normalizedTargetPath)
    return false
  if (normalizedRoutePath === normalizedTargetPath)
    return true
  if (!normalizedRoutePath.includes(':'))
    return false
  const routeSegments = normalizedRoutePath.split('/')
  const targetSegments = normalizedTargetPath.split('/')
  if (routeSegments.length !== targetSegments.length)
    return false
  return routeSegments.every((segment, index) => {
    const targetSegment = targetSegments[index]
    if (segment.startsWith(':'))
      return Boolean(targetSegment)
    return segment === targetSegment
  })
}

export function canAccessRoute(to, permissionStore, userStore) {
  const targetPath = normalizeRoutePath(to.path)
  if (!targetPath)
    return true
  if (WHITE_LIST.includes(targetPath)
    || AUTH_ROUTE_ALLOWLIST.has(targetPath)
    || isApplicationPortalPath(targetPath)
    // 设计运行页不走后台侧栏菜单鉴权，应用内权限由运行页自行校验
    || isApplicationRuntimePath(targetPath)
    || AUTH_ROUTE_PREFIX_ALLOWLIST.some(prefix => targetPath === prefix || targetPath.startsWith(`${prefix}/`))) {
    return true
  }
  return (permissionStore.accessRoutes || []).some(route => isSameRoutePath(route.path, targetPath))
    || canAccessHiddenOpenPlatformTool(targetPath, userStore)
}

function buildUnauthorizedRouteTarget(from) {
  const fromPath = normalizeRoutePath(from?.path)
  if (!fromPath || fromPath === '/login')
    return { path: window.$homePath || '/home', replace: true }
  const back = from?.fullPath && fromPath !== '/403' ? from.fullPath : undefined
  return {
    path: '/403',
    replace: true,
    state: {
      from: 'permission-guard',
      ...(back ? { back } : {}),
    },
  }
}

function shouldForcePasswordChange(userStore, to) {
  return userStore.forcePasswordChange && normalizeRoutePath(to.path) !== PASSWORD_CHANGE_ROUTE
}

function prefetchPortalAdminSession(permissionStore) {
  return getPermissions()
    .then((permissions) => {
      permissionStore.setPermissions(permissions)
      return api.getMenu(1)
    })
    .then((res) => {
      if (res.code === 200 && res.data)
        permissionStore.setMenuData(res.data)
    })
    .catch((error) => {
      console.error('运行页后台会话预取失败:', error)
    })
}

export function createPermissionGuard(router) {
  router.beforeEach(async (to, from, next) => {
    const authStore = useAuthStore()
    const appStore = useAppStore()
    const token = authStore.accessToken

    try {
      /** 没有token */
      if (!token) {
        appStore.setRouteGuardCompleted(true)
        if (WHITE_LIST.includes(to.path)) {
          next()
          return
        }
        // 如果目标路径是登录页，不需要设置 redirect
        if (to.path === '/login') {
          next({ path: '/login' })
        }
        else {
          next({ path: '/login', query: { ...to.query, redirect: to.path } })
        }
        return
      }

      // 有token的情况
      if (to.path === '/login') {
        // 访问登录页面时，先尝试验证 token 是否有效
        // 如果 token 无效，允许继续访问登录页面
        try {
          // 先进行密钥交换
          await initKeyExchange(request)
          // 尝试获取用户信息来验证 token
          const userStore = useUserStore()
          if (!userStore.userInfo) {
            await getUserInfo()
          }
          // token 有效，重定向到首页
          appStore.setRouteGuardCompleted(true)
          next({ path: '/' })
          return
        }
        catch {
          // token 无效，清除 token 并允许访问登录页面
          console.warn('Token 验证失败，允许访问登录页面')
          authStore.resetToken()
          appStore.setRouteGuardCompleted(true)
          next()
          return
        }
      }

      if (WHITE_LIST.includes(to.path)) {
        appStore.setRouteGuardCompleted(true)
        next()
        return
      }

      const userStore = useUserStore()
      const permissionStore = usePermissionStore()
      // 门户 / 应用设计态不依赖后台侧栏菜单，先放行再后台预取，缩短空壳等待
      const deferAdminMenu = isApplicationPortalPath(to.path) || isApplicationRuntimePath(to.path)

      // 【关键修复】确保在请求任何加密接口前完成密钥交换
      await initKeyExchange(request)

      // 如果没有用户信息，获取用户信息和基础权限
      if (!userStore.userInfo) {
        try {
          const tenantStore = useTenantStore()
          // 先获取用户信息和权限
          const [user, permissions] = await Promise.all([
            getUserInfo(),
            getPermissions(),
          ])
          userStore.setUser(user)
          // 同时存储到localStorage用于持久化
          const { userInfo, staffInfo, dataPermission } = user
          lStorage.set('userInfo', userInfo || {})
          lStorage.set('staffInfo', staffInfo || {})
          lStorage.set('dataPermission', dataPermission || [])

          if (shouldForcePasswordChange(userStore, to)) {
            appStore.setRouteGuardCompleted(true)
            next({ path: PASSWORD_CHANGE_ROUTE, replace: true })
            return
          }

          permissionStore.setPermissions(permissions)

          // 租户配置与菜单互不依赖：并行拉，缩短刷新空白（H1）
          const tenantTask = (async () => {
            const tenantConfig = await tenantStore.loadTenantConfig(userInfo?.tenantId)
            if (tenantConfig)
              await applyTenantConfig(tenantConfig, appStore)
          })()
          const menuTask = deferAdminMenu
            ? Promise.resolve()
            : (async () => {
                const res = await api.getMenu(1)
                if (res.code === 200 && res.data) {
                  permissionStore.setMenuData(res.data)
                }
                else {
                  console.error('菜单数据获取失败或格式不正确:', res)
                }
                void ensureClientHomeUrlsLoaded()
              })()
          await Promise.all([tenantTask, menuTask])

          // 在成功获取用户信息和权限后初始化 WebSocket 客户端
          initWebSocketClient()
        }
        catch (error) {
          console.error('获取用户信息或菜单数据失败:', error)
          if (!userStore.userInfo) {
            recoverFromAuthBootstrapFailure({ authStore, appStore, to, next })
            return
          }
        }

        // unplugin-vue-router 自动处理路由，无需手动注册
        appStore.setRouteGuardCompleted(true)
        next({ ...to, replace: true })
        return
      }

      if (shouldForcePasswordChange(userStore, to)) {
        appStore.setRouteGuardCompleted(true)
        next({ path: PASSWORD_CHANGE_ROUTE, replace: true })
        return
      }

      // 用户信息已从 localStorage 恢复时（新开运行标签最常见），仍要补租户图标/外观。
      // 门户/运行页 defer 菜单不会走进下面的 loadTenantConfig 分支。
      try {
        await ensureTenantBranding(appStore, {
          tenantId: userStore.userInfo?.tenantId,
        })
      }
      catch (error) {
        console.warn('补齐租户浏览器图标失败:', error)
      }

      // 已登录进发布运行页时不要卡住等后台菜单；菜单不参与门户导航。
      if (!permissionStore.menuDataLoaded && !deferAdminMenu) {
        try {
          const tenantStore = useTenantStore()
          // 重新获取用户信息和权限
          const [user, permissions] = await Promise.all([
            getUserInfo(),
            getPermissions(),
          ])
          userStore.setUser(user)
          // 同时存储到localStorage用于持久化
          const { userInfo, staffInfo, dataPermission } = user
          lStorage.set('userInfo', userInfo || {})
          lStorage.set('staffInfo', staffInfo || {})
          lStorage.set('dataPermission', dataPermission || [])

          if (shouldForcePasswordChange(userStore, to)) {
            appStore.setRouteGuardCompleted(true)
            next({ path: PASSWORD_CHANGE_ROUTE, replace: true })
            return
          }

          permissionStore.setPermissions(permissions)

          // 租户与菜单并行（H1）
          const tenantReloadTask = (async () => {
            const tenantConfig = await tenantStore.loadTenantConfig(userInfo?.tenantId)
            if (tenantConfig)
              await applyTenantConfig(tenantConfig, appStore)
          })()
          const menuReloadTask = (async () => {
            const res = await api.getMenu(1)
            if (res.code === 200 && res.data) {
              permissionStore.setMenuData(res.data)
            }
            else {
              console.error('重新获取菜单数据失败或格式不正确:', res)
            }
            void ensureClientHomeUrlsLoaded()
          })()
          await Promise.all([tenantReloadTask, menuReloadTask])
        }
        catch (error) {
          console.error('重新获取用户信息或菜单数据失败:', error)
        }
      }

      if (permissionStore.menuDataLoaded && !canAccessRoute(to, permissionStore, userStore)) {
        appStore.setRouteGuardCompleted(true)
        next(buildUnauthorizedRouteTarget(from))
        return
      }

      if (deferAdminMenu && !permissionStore.menuDataLoaded)
        void prefetchPortalAdminSession(permissionStore)

      // unplugin-vue-router 自动处理路由，直接放行
      appStore.setRouteGuardCompleted(true)
      next()
    }
    catch (error) {
      console.error('路由守卫发生错误:', error)
      appStore.setRouteGuardCompleted(true)
      next({ name: '404', query: { path: to.fullPath } })
    }
  })
}
