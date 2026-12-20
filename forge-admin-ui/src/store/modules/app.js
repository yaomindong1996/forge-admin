import { generate } from '@arco-design/color'
import { useDark } from '@vueuse/core'
import { defineStore } from 'pinia'
import { applyThemeConfig, defaultThemeConfig } from '@/config/theme.config'
import { defaultLayout, defaultPrimaryColor, naiveThemeOverrides, normalizeLayout } from '@/settings'
import { solidColor } from '@/utils/navigation-theme'
import { getDefaultPageTitle } from '@/utils/page-title'
import { readTenantAppearance } from '@/utils/tenant-appearance'

function cloneConfig(config) {
  return JSON.parse(JSON.stringify(config))
}

export const useAppStore = defineStore('app', {
  state: () => ({
    collapsed: false,
    appearanceOpen: false, // 跨布局切换时保留设置面板，不写入会话缓存。
    isDark: useDark(),
    layout: normalizeLayout(import.meta.env.VITE_DEFAULT_LAYOUT || defaultLayout),
    // 个人在布局面板里改过布局后，刷新仍保留；恢复租户外观或重新登录时清掉。
    layoutSessionOverride: false,
    primaryColor: defaultPrimaryColor,
    naiveThemeOverrides: cloneConfig(naiveThemeOverrides),
    selectedTopMenuId: null, // 当前选中的顶部菜单ID
    themeConfig: cloneConfig(defaultThemeConfig), // 主题配置
    routeGuardCompleted: null,
  }),
  actions: {
    switchCollapsed() {
      this.collapsed = !this.collapsed
    },
    setCollapsed(b) {
      this.collapsed = b
    },
    toggleDark() {
      this.isDark = !this.isDark
    },
    setLayout(v) {
      this.layout = normalizeLayout(v)
    },
    chooseLayout(v) {
      this.setLayout(v)
      this.layoutSessionOverride = true
    },
    setPrimaryColor(color) {
      this.primaryColor = color
    },
    setThemeColor(color = this.primaryColor, isDark = this.isDark) {
      document.body.style.setProperty('--primary-color', color)
      const colors = generate(color, {
        list: true,
        dark: isDark,
      })
      this.naiveThemeOverrides.common = {
        ...this.naiveThemeOverrides.common,
        primaryColor: colors[5],
        primaryColorHover: colors[4],
        primaryColorSuppl: colors[4],
        primaryColorPressed: colors[6],
      }
    },
    setSelectedTopMenuId(id) {
      this.selectedTopMenuId = id
    },
    restoreTenantAppearance(config, options = {}) {
      // 仅恢复本会话外观，不调用租户切换，不触碰权限或保存配置。
      // 刷新时若用户已选过布局，只回租户配色，不把会话布局盖回租户默认。
      if (options.applyLayout !== false) {
        this.setLayout(config?.systemLayout || defaultLayout)
        this.layoutSessionOverride = false
      }
      this.themeConfig = readTenantAppearance(config)
      this.setThemeConfig(this.themeConfig)
    },
    restoreSystemTheme() {
      this.themeConfig = cloneConfig(defaultThemeConfig)
      this.setThemeConfig(this.themeConfig)
    },
    resetAccountState(options = {}) {
      const preserveAppearance = options?.preserveAppearance === true
      this.appearanceOpen = false
      this.selectedTopMenuId = null
      this.layoutSessionOverride = false
      // 登录成功清理会话时保留登录页已套好的租户色，避免按钮先闪默认蓝再跳回主题色。
      if (preserveAppearance)
        return
      this.layout = normalizeLayout(import.meta.env.VITE_DEFAULT_LAYOUT || defaultLayout)
      this.primaryColor = defaultPrimaryColor
      this.naiveThemeOverrides = cloneConfig(naiveThemeOverrides)
      this.themeConfig = cloneConfig(defaultThemeConfig)
      this.setThemeColor(defaultPrimaryColor)
      applyThemeConfig(this.themeConfig, this.isDark)
      document.title = getDefaultPageTitle()
    },
    setThemeConfig(config) {
      this.themeConfig = { ...this.themeConfig, ...config }
      // 同步外层的 primaryColor 和 themeConfig.primaryColor
      if (config.primaryColor) {
        const primary = solidColor(config.primaryColor, defaultPrimaryColor)
        this.themeConfig.primaryColor = primary
        this.primaryColor = primary
        this.setThemeColor(primary)
      }
      applyThemeConfig(this.themeConfig, this.isDark)
    },
    updateHeaderConfig(headerConfig) {
      this.themeConfig.header = { ...this.themeConfig.header, ...headerConfig }
      applyThemeConfig(this.themeConfig, this.isDark)
    },
    updateTopMenuConfig(topMenuConfig) {
      this.themeConfig.topMenu = { ...this.themeConfig.topMenu, ...topMenuConfig }
      applyThemeConfig(this.themeConfig, this.isDark)
    },
    updateSideMenuConfig(sideMenuConfig) {
      this.themeConfig.sideMenu = { ...this.themeConfig.sideMenu, ...sideMenuConfig }
      applyThemeConfig(this.themeConfig, this.isDark)
    },
    applyCurrentTheme() {
      applyThemeConfig(this.themeConfig, this.isDark)
    },
    // 添加设置路由守卫完成状态的方法
    setRouteGuardCompleted(completed) {
      this.routeGuardCompleted = completed
    },
    updateNaiveThemeOverrides(common) {
      this.naiveThemeOverrides.common = {
        ...this.naiveThemeOverrides.common,
        ...common,
      }
    },
  },
  persist: {
    key: `${import.meta.env.VITE_TENANT || 'default'}_app`,
    // 配色不落会话：永久以租户管理为准；布局抽屉内改色只作用于当前内存，刷新后回租户默认。
    pick: ['collapsed', 'layout', 'layoutSessionOverride'],
    storage: sessionStorage,
  },
})
