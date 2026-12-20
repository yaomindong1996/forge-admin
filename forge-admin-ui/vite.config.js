import path from 'node:path'
import Vue from '@vitejs/plugin-vue'
import VueJsx from '@vitejs/plugin-vue-jsx'
import Unocss from 'unocss/vite'
import AutoImport from 'unplugin-auto-import/vite'
import { NaiveUiResolver } from 'unplugin-vue-components/resolvers'
import Components from 'unplugin-vue-components/vite'
import VueRouter from 'unplugin-vue-router/vite'
import { defineConfig, loadEnv } from 'vite'
import removeNoMatch from 'vite-plugin-router-warn'
import VueDevTools from 'vite-plugin-vue-devtools'
import { pluginReleaseInfo } from '../scripts/forge-shared/release-info.mjs'
import { pluginBuildProgress } from './build/plugin-build-progress.js'
import { pluginIcons, pluginPagePathes } from './build/plugin-isme/index.js'
import { pluginUiManifest } from './build/plugin-ui-manifest.js'

/** 原地改 UnoCSS 插件，避免复制对象后 Rolldown 仍调用原始 renderChunk。 */
function patchUnocssGenerateOnce(plugins) {
  const list = [plugins].flat(Infinity).filter(Boolean)
  for (const plugin of list) {
    if (plugin.name !== 'unocss:global:build:generate')
      continue
    const hook = plugin.renderChunk
    const original = typeof hook === 'function' ? hook : hook?.handler
    if (typeof original !== 'function')
      continue
    const seen = new Set()
    const wrapped = async function renderChunk(code, chunk, options) {
      const unoIds = Object.keys(chunk.modules || {})
        .filter(id => id.includes('__uno'))
        .sort()
      if (!unoIds.length)
        return original.call(this, code, chunk, options)
      const key = unoIds.join('|')
      if (seen.has(key))
        return null
      seen.add(key)
      return original.call(this, code, chunk, options)
    }
    if (typeof hook === 'function')
      plugin.renderChunk = wrapped
    else
      plugin.renderChunk.handler = wrapped
  }
  return list
}

export default defineConfig(({ mode, command }) => {
  const viteEnv = loadEnv(mode, process.cwd())
  const { VITE_HTTP_PORT, VITE_REQUEST_PREFIX, VITE_PUBLIC_PATH, VITE_HTTP_PROXY_TARGET, VITE_FLOW_PROXY_TARGET, VITE_OUT_DIR } = viteEnv
  const isServe = command === 'serve'

  return {
    base: VITE_PUBLIC_PATH || '/',
    plugins: [
      // unplugin-vue-router 必须在 Vue 之前
      VueRouter({
        routesFolder: [
          {
            src: 'src/views',
            path: '',
            // 排除不需要生成路由的文件
            exclude: ['**/components/**', '**/api/**', '**/workspace/**'],
          },
        ],
        dts: false,
        watch: isServe,
      }),
      Vue(),
      VueJsx(),
      // Vue DevTools 会显著抬高长期 HMR 内存；默认关闭，需要时：VITE_DEVTOOLS=1 pnpm dev
      ...(isServe && viteEnv.VITE_DEVTOOLS === '1' ? [VueDevTools()] : []),
      ...patchUnocssGenerateOnce(Unocss({
        inspector: false,
      })),
      AutoImport({
        imports: ['vue', 'vue-router'],
        dts: false,
      }),
      Components({
        resolvers: [NaiveUiResolver()],
        dts: false,
      }),
      // 自定义插件，用于生成页面文件的path，并添加到虚拟模块
      pluginPagePathes(),
      pluginUiManifest(),
      pluginReleaseInfo(path.resolve(process.cwd(), '..'), 'admin-ui'),
      // 自定义插件，用于生成自定义icon，并添加到虚拟模块
      pluginIcons(),
      // 打包进度：transform / render 阶段在终端打出进度条
      pluginBuildProgress(),
      // 移除非必要的vue-router动态路由警告: No match found for location with path
      removeNoMatch(),
    ],
    resolve: {
      alias: {
        '@': path.resolve(process.cwd(), 'src'),
        '~': path.resolve(process.cwd()),
      },
    },
    define: {
      // 为某些依赖（例如 browser-crypto）提供全局对象
      // globalThis 同时兼容主页面、Web Worker 和 SSR 构建；window 会让 module Worker
      // 在 Vite 注入 env.mjs 时直接抛出 ReferenceError。
      global: 'globalThis',
    },
    optimizeDeps: {
      include: [
        '@arco-design/color',
        '@codemirror/lang-java',
        '@codemirror/lang-javascript',
        'codemirror',
        '@codemirror/lang-sql',
        '@codemirror/lang-xml',
        '@codemirror/theme-one-dark',
        '@form-create/designer',
        // 表单设计器通过懒加载页面引入该语言包；显式预构建，避免首次进入设计页时
        // Vite 二次优化依赖并使浏览器中的 element-plus 旧 hash 返回 504。
        '@form-create/designer/locale/zh-cn.es',
        '@form-create/element-ui',
        '@stomp/stompjs',
        // '@vicons/ionicons5' 勿整包预构建：否则任意 named import 都会拉 ~5MB deps chunk
        '@vicons/utils',
        '@vueuse/core',
        'axios',
        'bpmn-js/lib/Modeler',
        'bpmn-js/lib/NavigatedViewer',
        'crypto-js',
        'dagre',
        'dayjs',
        'diagram-js/lib/draw/BaseRenderer',
        'echarts',
        'element-plus',
        'highlight.js',
        'inherits-browser',
        'jsencrypt-ext',
        'lodash-es',
        'marked',
        'md5',
        'naive-ui',
        'pinia',
        'pinia-plugin-persistedstate',
        'sm-crypto',
        'sockjs-client',
        'tiny-svg',
        'vuedraggable',
        'vue3-slide-verify',
      ],
    },
    css: {
      postcss: {
        plugins: [],
      },
      preprocessorOptions: {
        scss: {
          additionalData: `@use "@/styles/variables.scss";`,
        },
      },
    },
    server: {
      port: VITE_HTTP_PORT,
      open: false,
      // Pre-transform critical entry graph so first hard-refresh spends less time in /src transform queue
      warmup: {
        clientFiles: [
          './index.html',
          './src/main.js',
          './src/App.vue',
          './src/router/index.js',
          './src/router/guards/permission-guard.js',
          './src/utils/http/interceptors.js',
          './src/utils/crypto/crypto-config.js',
          './src/utils/crypto/key-exchange.js',
          './src/store/index.js',
        ],
      },
      proxy: {
        // 流程服务代理 - 必须在主代理之前，匹配更具体的路径
        [`${VITE_REQUEST_PREFIX}/api/flow`]: {
          target: VITE_FLOW_PROXY_TARGET || 'http://localhost:8081',
          changeOrigin: true,
          secure: false,
          rewrite: path => path.replace(/^\/[^/]+/, ''),
        },
        // 主代理 - 匹配所有其他请求
        [VITE_REQUEST_PREFIX]: {
          secure: false,
          target: VITE_HTTP_PROXY_TARGET,
          changeOrigin: true,
          rewrite: (path) => {
            const stripped = path.replace(new RegExp(`^${VITE_REQUEST_PREFIX}`), '')
            // 公网社区 API 前缀（.env.development.local 可设 VITE_HTTP_PROXY_API_PREFIX=/forge-api）
            const apiPrefix = String(viteEnv.VITE_HTTP_PROXY_API_PREFIX || '').replace(/\/$/, '')
            return apiPrefix ? `${apiPrefix}${stripped}` : stripped
          },
          configure: (proxy, options) => {
            // 配置此项可在响应头中看到请求的真实地址
            proxy.on('proxyRes', (proxyRes, req) => {
              proxyRes.headers['x-real-url'] = new URL(req.url || '', options.target)?.href || ''
            })
          },
        },
        // WebSocket 代理到后端同一服务
        '/ws': {
          target: VITE_HTTP_PROXY_TARGET,
          changeOrigin: true,
          ws: true,
          secure: false,
        },
      },
    },
    build: {
      // 关闭源码映射（大幅降低内存）
      sourcemap: false,
      // 分包优化
      chunkSizeWarningLimit: 2000, // chunk 大小警告的限制（单位kb）
      // 输出目录（.env 里 VITE_OUT_DIR 控制，如 dist/prod）
      outDir: VITE_OUT_DIR || 'dist',
      // 关闭 gzip 体积上报（大幅降低构建内存，与 report-ui 一致）
      reportCompressedSize: false,
      // oxc 压缩器：Rust 原生，内存占用远低于 esbuild（与 shenshuo 管理端一致）
      minify: 'oxc',
      // CSS 压缩用 esbuild（vite 8 默认 lightningcss 对源码中 // 注释更严格会报错）
      cssMinify: 'esbuild',
      // 关闭 CSS 拆包：UnoCSS 会对每个 CSS chunk 再生成一遍，900+ chunk 时能省大半构建时间
      cssCodeSplit: false,
      // 合并高频公共依赖，避免公网环境下路由切换触发数十个碎片 chunk 排队卡顿
      rollupOptions: {
        output: {
          manualChunks(id) {
            if (id.includes('node_modules')) {
              if (/[\\/]node_modules[\\/](vue|@vue|vue-router|pinia|pinia-plugin-persistedstate|@vueuse)[\\/]/.test(id))
                return 'vendor-vue'
              if (/[\\/]node_modules[\\/](naive-ui|vueuc|seemly|vooks|evtd|treemate|css-render|@css-render)[\\/]/.test(id))
                return 'vendor-naive'
              if (/[\\/]node_modules[\\/]@vicons[\\/]/.test(id))
                return 'vendor-icons'
              if (/[\\/]node_modules[\\/](echarts|zrender)[\\/]/.test(id))
                return 'vendor-echarts'
              if (/[\\/]node_modules[\\/](axios|dayjs|lodash-es|crypto-js|sm-crypto|md5)[\\/]/.test(id))
                return 'vendor-utils'
            }
            return undefined
          },
        },
      },
    },
  }
})
