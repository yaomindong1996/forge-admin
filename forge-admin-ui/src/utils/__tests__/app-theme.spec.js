import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import { defaultThemeConfig } from '@/config/theme.config'
import { useAppStore } from '@/store/modules/app'
import { solidColor } from '@/utils/navigation-theme'

describe('外观会话状态', () => {
  beforeEach(() => setActivePinia(createPinia()))

  it('租户历史非法主色不会打断主题加载', () => {
    const store = useAppStore()
    expect(() => store.setThemeConfig({ primaryColor: 'light' })).not.toThrow()
    expect(store.primaryColor).toBe(defaultThemeConfig.primaryColor.toLowerCase())
    expect(store.themeConfig.primaryColor).toBe(store.primaryColor)
  })

  it('账号重置关闭跨布局设置面板，恢复默认而非残留上一租户主题', () => {
    const store = useAppStore()
    store.appearanceOpen = true
    store.setThemeConfig({ primaryColor: '#b91c1c' })
    store.chooseLayout('normal')
    store.resetAccountState()
    expect(store.appearanceOpen).toBe(false)
    expect(store.themeConfig).toEqual(defaultThemeConfig)
    expect(store.layoutSessionOverride).toBe(false)
  })

  it('兼容旧租户 8 位和短写透明色主色，传调色板前规范为实色', () => {
    expect(solidColor('#4266F7FF')).toBe('#4266f7')
    expect(solidColor('#fff8')).toBe('#ffffff')
  })

  it('个人切换布局后，刷新套用租户配置不覆盖会话布局', () => {
    const store = useAppStore()
    store.restoreTenantAppearance({ systemLayout: 'side-flyout', systemTheme: '#0f766e' })
    store.chooseLayout('business-workbench')
    store.restoreTenantAppearance(
      { systemLayout: 'side-flyout', systemTheme: '#b91c1c' },
      { applyLayout: false },
    )
    expect(store.layout).toBe('business-workbench')
    expect(store.layoutSessionOverride).toBe(true)
    expect(store.primaryColor).toBe('#b91c1c')
    store.restoreTenantAppearance({ systemLayout: 'side-flyout', systemTheme: '#0f766e' })
    expect(store.layout).toBe('side-flyout')
    expect(store.layoutSessionOverride).toBe(false)
  })

  it('恢复租户外观同时恢复布局，保留原配置及身份相关会话状态', () => {
    const store = useAppStore()
    const config = {
      systemLayout: 'immersive',
      systemTheme: '#0f766e',
      themeConfig: JSON.stringify({
        headerDark: { backgroundColor: '#061917' },
        extension: { density: 'compact' },
      }),
    }
    const original = JSON.stringify(config)
    store.appearanceOpen = true
    store.selectedTopMenuId = 'business'
    store.isDark = true
    store.restoreTenantAppearance(config)
    expect(store.layout).toBe('immersive')
    expect(store.primaryColor).toBe('#0f766e')
    expect(store.themeConfig.headerDark.backgroundColor).toBe('#061917')
    expect(store.themeConfig.extension).toEqual({ density: 'compact' })
    expect(store.selectedTopMenuId).toBe('business')
    expect(store.appearanceOpen).toBe(true)
    expect(store.isDark).toBe(true)
    expect(JSON.stringify(config)).toBe(original)
  })

  it('恢复系统配色只清除外观覆盖，不改布局或深浅模式', () => {
    const store = useAppStore()
    store.layout = 'nexus'
    store.isDark = true
    store.setThemeConfig({ primaryColor: '#0f766e', extension: { density: 'compact' } })
    store.restoreSystemTheme()
    expect(store.themeConfig).toEqual({
      ...defaultThemeConfig,
      primaryColor: defaultThemeConfig.primaryColor.toLowerCase(),
    })
    expect(store.layout).toBe('nexus')
    expect(store.isDark).toBe(true)
    expect(store.themeConfig).not.toHaveProperty('extension')
  })

  it('无租户配置时可安全恢复系统基线', () => {
    const store = useAppStore()
    expect(() => store.restoreTenantAppearance(null)).not.toThrow()
    expect(store.primaryColor).toBe(defaultThemeConfig.primaryColor.toLowerCase())
  })

  it('应用和恢复租户主题保留独立横条设置，不污染来源', () => {
    const store = useAppStore()
    store.isDark = false
    const source = {
      ...defaultThemeConfig,
      topMenu: { activeBarColor: '#FF7D00' },
      topMenuDark: { activeBarColor: '#7DB7FF' },
      extension: { version: 3 },
    }
    const original = JSON.stringify(source)
    store.setThemeConfig(source)
    expect(document.documentElement.style.getPropertyValue('--top-menu-active-bar-color')).toBe('#ff7d00')
    store.restoreTenantAppearance({ themeConfig: original, systemTheme: '#2F6FED' })
    expect(store.themeConfig.topMenu.activeBarColor).toBe('#FF7D00')
    expect(store.themeConfig.topMenuDark.activeBarColor).toBe('#7DB7FF')
    expect(store.themeConfig.extension).toEqual(source.extension)
    expect(JSON.stringify(source)).toBe(original)
  })

  it('非法 RGB 数字或透明度降级，不生成 NaN CSS 颜色', () => {
    for (const color of ['rgb(.,0,0)', 'rgb(999,0,0)', 'rgba(0,0,0,2)']) {
      expect(solidColor(color, '#2f6fed')).toBe('#2f6fed')
    }
    expect(solidColor('invalid', 'invalid')).toBe('#ffffff')
  })
})
