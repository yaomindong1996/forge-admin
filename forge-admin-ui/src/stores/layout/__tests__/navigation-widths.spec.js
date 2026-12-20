import { createPinia, disposePinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { getNavigationWidthLimits, navigationWidthStorageKey, parseNavigationWidths } from '@/layouts/navigation-widths'
import { useAuthStore } from '@/store/modules/auth'
import { useUserStore } from '@/store/modules/user'
import { useNavigationWidthsStore } from '../navigationWidths'

let pinia

function viewport(width) {
  vi.stubGlobal('innerWidth', width)
  window.dispatchEvent(new Event('resize'))
}

function changeIdentity(tenantId, userId) {
  useAuthStore().setToken({ accessToken: 'test-session' })
  useUserStore().setUser({ userId, tenantId })
}

beforeEach(() => {
  viewport(1366)
  localStorage.clear()
  pinia = createPinia()
  setActivePinia(pinia)
})

afterEach(() => {
  disposePinia(pinia)
  vi.restoreAllMocks()
  vi.unstubAllGlobals()
})

describe('个人导航宽度', () => {
  it('窄屏只回退显示值，放大时恢复原偏好', () => {
    changeIdentity('11', '32')
    const store = useNavigationWidthsStore()
    store.saveWidth('sidebar', 372)
    expect(store.sidebarStyle).toEqual({ '--nav-width': '372px' })
    viewport(900)
    expect(store.displayWidth('sidebar')).toBe(360)
    viewport(390)
    expect(store.sidebarStyle).toBeUndefined()
    expect(store.limitsFor('drawer')).toBeNull()
    viewport(1366)
    expect(store.displayWidth('sidebar')).toBe(372)
    expect(JSON.parse(localStorage.getItem(store.identityKey))).toEqual({ sidebar: 372 })
  })

  it('不同账号或租户分别加载，切换时取消预览，未登录不写入', () => {
    const store = useNavigationWidthsStore()
    store.saveWidth('sidebar', 284)
    expect(localStorage.length).toBe(0)
    changeIdentity('11', '32')
    store.saveWidth('sidebar', 372)
    store.previewWidth('sidebar', 400)
    expect(store.displayWidth('sidebar')).toBe(400)
    changeIdentity('11', '33')
    expect(store.preview).toBeNull()
    expect(store.displayWidth('sidebar')).toBeNull()
    store.saveWidth('sidebar', 310)
    changeIdentity('12', '32')
    store.saveWidth('sidebar', 330)
    changeIdentity('11', '32')
    expect(store.displayWidth('sidebar')).toBe(372)
    expect(JSON.parse(localStorage.getItem(navigationWidthStorageKey('11', '33')))).toEqual({ sidebar: 310 })
    expect(JSON.parse(localStorage.getItem(navigationWidthStorageKey('12', '32')))).toEqual({ sidebar: 330 })
  })

  it('读取独立字段，重置单列只清除单列，双列上限使用一级栏实际宽度', () => {
    localStorage.setItem('forge.navigation.widths.11.32', '{"rail":114,"direct":332,"panel":648,"drawer":402}')
    changeIdentity('11', '32')
    const store = useNavigationWidthsStore()
    expect(store.displayWidth('direct')).toBe(332)
    store.saveWidth('direct', null)
    expect(store.displayWidth('direct')).toBeNull()
    expect(JSON.parse(localStorage.getItem(store.identityKey))).toEqual({ rail: 114, panel: 648, drawer: 402 })
    viewport(769)
    expect(store.limitsFor('panel')).toEqual([530, 631])
    expect(store.displayWidth('panel')).toBe(631)
  })

  it('浏览器禁用存储时可继续预览、保存到会话并重置', () => {
    const blocked = () => {
      throw new DOMException('Storage disabled', 'SecurityError')
    }
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(blocked)
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(blocked)
    changeIdentity('11', '32')
    const store = useNavigationWidthsStore()
    store.previewWidth('drawer', 442)
    expect(store.displayWidth('drawer')).toBe(442)
    store.saveWidth('drawer', 450)
    expect(store.displayWidth('drawer')).toBe(450)
    store.saveWidth('drawer', null)
    expect(store.displayWidth('drawer')).toBeNull()
  })

  it('只接受已知的正整数存储值，宽度限制与指南一致', () => {
    expect(parseNavigationWidths('{"sidebar":372,"rail":-1,"direct":1.5,"drawer":"360","unknown":7}'))
      .toEqual({ sidebar: 372 })
    expect(parseNavigationWidths('broken')).toEqual({})
    expect(getNavigationWidthLimits('sidebar', 900)).toEqual([200, 360])
    expect(getNavigationWidthLimits('rail', 1366)).toEqual([80, 180])
    expect(getNavigationWidthLimits('direct', 1366)).toEqual([220, 480])
    expect(getNavigationWidthLimits('drawer', 1366)).toEqual([260, 560])
  })
})
