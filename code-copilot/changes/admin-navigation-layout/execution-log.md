# 后台布局与导航验收记录

2026-12-13 至 2026-12-14，Forge Admin 1.2.1 工作区。本次改动归入 `CHANGELOG.md` 的 Unreleased。

## 改动文件

以下路径相对 `forge-admin-ui/src`。11 种现有布局的对应关系见 [实施规格](spec.md)。

| 范围 | 文件 |
| --- | --- |
| 常驻侧栏与动效 | `layouts/components/SidebarNavigation.vue`、`SideLogo.vue`、`SideMenu.vue`、`SideMenuNode.vue`、`CollapsedSideMenuGroup.vue`、`MenuCollapse.vue`、`side-menu.css`、`composables/useSideMenuPosition.js`、`styles/layout-chrome.css` |
| 布局接入与恢复 | `App.vue`，`layouts/{normal,simple,full,top-side-menu,nexus,side-flyout}/index.vue`，默认布局顶栏、简洁布局工具区、顶部菜单与混合布局菜单组件；移除默认、全屏、Nexus 的重复侧栏壳及混合布局的独立侧栏菜单 |
| 个人宽度 | `stores/layout/navigationWidths.js`、`layouts/navigation-widths.js`、`layouts/components/NavigationResize.vue` |
| 授权树与路由 | `composables/useMenu.js`、`utils/menu-utils.js`、`layouts/navigation-menu.js`、`layouts/sidebar-menu-context.js`、`layouts/composables/useSidebarVisibility.js`、`stores/layout/navigationMenuStore.js` |
| 弹出面板、抽屉和顶栏 | `layouts/side-flyout/components/{SideFlyoutRail,SideFlyoutDirectPanel}.vue`、`side-flyout.css`、`layouts/business-workbench/components/{WorkbenchHeader,WorkbenchMegaPanel}.vue`、`menu-model.js`、`workbench.css`、`layouts/immersive/components/DrawerMenu.vue`、`layouts/bento/components/BentoRail.vue`、`layouts/components/{TopMenuBar,TopMenuDropdown}.vue` |
| 品牌与外观 | `components/common/{TheLogo,AuthImage}.vue`、`components/common/appearance/{LayoutPicker,AppearanceThemeEditor,TopMenuIndicatorControl}.vue`、`utils/navigation-theme.js`、`config/theme.config.js` |
| 回归测试 | `layouts/__tests__/{layout-theme-surfaces,navigation-menu}.spec.js`、`stores/layout/__tests__/navigation-widths.spec.js`、`utils/__tests__/navigation-theme.spec.js` |

## 指南第 8 节实测

Chromium 158.0.8127.109，设备缩放 1，生产构建加载真实 App、布局、用户列表和路由守卫。使用隔离的授权树、账号、租户和查询响应。主要窗口 1366 × 900，另覆盖 1024 × 900、900 × 900 和 390 × 844，表中单位为 CSS px。

| 场景 | 结果 | 实测 |
| --- | --- | --- |
| 首次打开 | 通过 | 默认和简洁在 1366 宽时同为 240，1024 宽时同为 216，正文横向起点相同。两种布局的一级行分别同为 219、195，所选二级行同为 199、175。Logo 和一级图标中心为 32，文字起点为 54。选择器容器为 339、340、579、580 时分别为 1、2、2、3 列，缩略图高度 56。 |
| 拖动和刷新 | 通过 | 默认从 240 拉到 372，个人偏好在放开后保存。简洁为 372。刷新按模拟租户配置恢复顶部加侧面，侧栏仍为 372。顶栏品牌从 16 起、宽 356、右缘与侧栏同为 372。 |
| 折叠与切换 | 通过 | 简洁折叠后宽 64，移除手柄。折叠组可按向下键打开、上下键选择、Esc 关闭并归还焦点。重新展开为 372，调至 306 后默认、全屏、Nexus 均为 306，Nexus 内框从 8 起，折叠移除侧栏。全屏和顶部加侧面在首页收回侧栏。 |
| 窗口变化 | 通过 | 从 1366 缩至 900、390，再恢复时，分别为 372、360、无桌面侧栏、372。390 宽抽屉为 360，文档宽为 390，未出现外层横向滚动。 |
| 分别记忆 | 通过 | 一级栏从 84 拉至 114，单列从 260 拉至 332，双列从 540 拉至 648。刷新后各自恢复。搜索保留面板形态，面板打开时只显示面板手柄。双击单列恢复 260，一级栏和双列仍为 114、648。 |
| 抽屉共用 | 通过 | 便当盒固定栏 56。前 8 个快捷入口及第 9 个当前模块均可见，打开的是所选授权分组。抽屉从 360 调至 450，切沉浸式为 450，再拉至 402，刷新回便当盒仍为 402。 |
| 长目录 | 通过 | 横拖前后菜单滚动位置均为 232。收起当前组时父级承接选中，展开后叶子承接。真实徽标仓库重新读取模拟计数后保持手动收起状态。浏览器前进、后退和标签页切换均更新选中项。 |
| 取消与复位 | 通过 | Esc 取消拖动，侧出面板和抽屉继续打开。窗口失焦撤回临时宽度。方向键为 8，Shift 为 32，Home 与 End 到 200、480；Enter 或双击回到 240，刷新后保持默认。 |
| 身份与权限 | 通过（模拟） | 租户 11 的两个测试账号分别保存 372、310，同一账号在租户 12 保存 330。模拟受限岗位抽屉无权菜单无结果。隐藏详情页定位到可见父菜单，非法显式键依路径回退。 |
| 兼容性 | 通过（Chromium） | 浅灰蓝顶栏标签白字，业务主按钮保持 Forge 主色。长菜单名 240 宽时省略，372 宽时完整显示。键盘轮廓为 2，减少动态效果时选中底色动画为 0，浏览器拒绝写入导航存储键时仍可调宽。 |

业务工作台在 1024 宽时，顶栏轨道可视宽 383、内容宽 955，滚动按钮可正常移动。顶部菜单下拉可导航到子项。空布局仍能打开设置并恢复，切换布局期间路由和已打开的标签列表保持。

未覆盖真实租户主题保存、线上岗位和账号切换、实际业务写入、实体触屏操作，以及 Safari、Firefox 和其他设备或浏览器。截图及测试账号均来自隔离环境。

## 截图

- 默认布局，拖动前 240 px，`01-default-240.png`
- 默认布局，拖动后 372 px，`02-dragged-372.png`
- 刷新后，顶部加侧面布局 372 px，`03-reloaded-top-side-372.png`

## 验证命令与环境

前端目录，Node 20.19.0。Vitest 的 25 个文件、226 项测试通过。复用了布局、外观、路由和系统菜单基线，新增宽度与授权路径回归。

```bash
node node_modules/vitest/vitest.mjs run src/layouts src/stores/layout \
  src/utils/__tests__/{navigation-theme,app-theme,tenant-config-appearance}.spec.js \
  src/components/common/appearance/__tests__ \
  src/components/common/__tests__/{system-navigation,AuthImage}.spec.js \
  src/router/__tests__/shell-layout.spec.js src/router/guards/__tests__/permission-guard.spec.js \
  src/views/system/__tests__/tenant-workspace-ux.spec.js
node --max-old-space-size=8192 node_modules/vite/bin/vite.js build \
  --outDir /private/tmp/forge-admin-navigation-final.JPwdeR/site
git diff --check
```

- ESLint 检查本轮 JS、Vue 和新侧栏 CSS，通过。最终构建退出 0，用时 38.57 秒。构建日志含插件耗时提示，Vitest 有既有组件重复注册提示。
- 开发服务器因本机监听限制无法启动。浏览器通过 Playwright 拦截请求并加载本地编译产物，避免依赖监听端口或真实后端。首测坐标脚本在页面加载遮罩离场前触发拖动，复测等待控件可交互。浏览器记录有 Chromium unload 策略提示，验收断言全部通过。
- 浏览器进程在脚本结束时关闭。没有本轮遗留监听服务。复跑脚本与浏览器输出分别保存在
  [/private/tmp 浏览器脚本](/private/tmp/forge-admin-navigation-build.jiSZ62/browser-preview.mjs) 和
  [浏览器运行记录](/private/tmp/forge-admin-navigation-final.JPwdeR/browser-results.log)。

## 2026-12-14 主线合入复验

- 基于 Gitee `origin/main` 的 `8f63fbe01` 合并导航改造。保留主线异步加载客户端地址和自定义主题的行为，在个人空布局提供恢复入口，顶部菜单和顶部加侧面复用导航样式。
- Vitest 共 26 个文件、245 项相关测试通过，涵盖布局、外观、宽度、授权菜单、路由、租户界面及客户端目标地址。差异 ESLint、生产构建、开源边界检查、文档检查和差异质量门禁通过。
- 用 Chromium 加载合并后的生产构建，9 组场景全部通过。覆盖键盘操作、浏览器后退和标签切换、空布局恢复、不同租户和账号的宽度隔离、受限菜单、主题及工作台横向滚动。账号、租户和接口响应均为模拟。
- 完整质量门禁的两处已有复杂度告警，在原主线和提交候选中一致（`LowcodeOnlineDdlPolicy::isSafeOnlineDdl`、`useRoleAuthorization.js::loadAuthorization`）。扩大工具测试范围时，数据集列表的字典断言在原主线和提交候选中均失败。

## 2026-12-14 最近下载入口修复复验

- 在 `db8aac4e3` 的顶部加侧面布局访问带有效子菜单 `menuKey` 的首页，复现了两个“最近下载”。悬浮按钮位于左下角，36 × 36 px 的点击区完全落入折叠按钮。新增的 `sidebar-menu-context.spec.js` 用例在修复前失败。
- 顶侧布局与全局下载入口共用 `useSidebarVisibility` 的授权子菜单判断。修复后 Chromium 158 加载生产构建，使用模拟账号、菜单及下载记录接口，21 个场景通过。展开和折叠时分别测得 11 px 和 4 px 的按钮间距。点击下载只打开一个面板，关闭后收起和展开可用。另覆盖刷新、布局切换、普通首页、768 和 769 px 分界。验证结束时已关闭浏览器。
- 前端 Node 20.19.0，以下 Vitest 命令通过 30 个文件、285 项测试。本轮文件 ESLint、Vite 生产构建和 `git diff --check` 均通过。仓库根执行 `python3 scripts/quality-gate.py check --changed-only` 通过。全库检查仍报告原有 2 处复杂度告警和 452 个过期基线条目。

```bash
node node_modules/vitest/vitest.mjs run src/layouts src/stores/layout \
  src/stores/system/__tests__/recentDownloads{Store,Utils}.spec.js src/api/system/__tests__/downloads.spec.js \
  src/utils/__tests__/{file-download,navigation-theme,app-theme,tenant-config-appearance,sso-target}.spec.js \
  src/components/common/appearance/__tests__ src/components/common/__tests__/{system-navigation,AuthImage}.spec.js \
  src/router/__tests__/shell-layout.spec.js src/router/guards/__tests__/permission-guard.spec.js \
  src/views/system/__tests__/tenant-workspace-ux.spec.js
```
