import { useWindowSize } from '@vueuse/core'
import { defineStore } from 'pinia'
import { computed, ref, watch } from 'vue'
import {
  clampNavigationWidth,
  getNavigationWidthLimits,
  navigationMobileWidth,
  navigationWidthStorageKey,
  parseNavigationWidths,
} from '@/layouts/navigation-widths'
import { useAuthStore } from '@/store/modules/auth'
import { useUserStore } from '@/store/modules/user'

export const useNavigationWidthsStore = defineStore('navigation-widths', () => {
  const authStore = useAuthStore()
  const userStore = useUserStore()
  const { width: viewport } = useWindowSize()
  const identityKey = computed(() => authStore.accessToken
    ? navigationWidthStorageKey(userStore.tenantId, userStore.userId)
    : '')
  const isNarrow = computed(() => viewport.value <= navigationMobileWidth)
  const saved = ref({})
  const preview = ref(null)

  watch(identityKey, (key) => {
    preview.value = null
    try {
      saved.value = key ? parseNavigationWidths(window.localStorage.getItem(key)) : {}
    }
    catch {
      saved.value = {}
    }
  }, { immediate: true, flush: 'sync' })

  function limitsFor(kind) {
    const rail = kind === 'panel' ? displayWidth('rail') ?? 84 : 84
    return getNavigationWidthLimits(kind, viewport.value, rail)
  }

  function displayWidth(kind) {
    const width = preview.value?.kind === kind ? preview.value.width : saved.value[kind]
    const limits = limitsFor(kind)
    return limits && width !== undefined ? clampNavigationWidth(width, limits) : null
  }

  function previewWidth(kind, width) {
    preview.value = { kind, width }
  }

  function clearPreview(kind) {
    if (preview.value?.kind === kind)
      preview.value = null
  }

  function saveWidth(kind, width) {
    clearPreview(kind)
    const limits = limitsFor(kind)
    if (!limits)
      return
    const next = { ...saved.value }
    if (width === null)
      delete next[kind]
    else
      next[kind] = clampNavigationWidth(width, limits)
    if (next[kind] === saved.value[kind])
      return
    saved.value = next
    if (!identityKey.value)
      return
    try {
      // 合并其它标签页已经保存的字段，当前手柄只负责自己的宽度。
      const stored = parseNavigationWidths(window.localStorage.getItem(identityKey.value))
      if (width === null)
        delete stored[kind]
      else
        stored[kind] = next[kind]
      window.localStorage.setItem(identityKey.value, JSON.stringify(stored))
      saved.value = stored
    }
    catch {
      // 浏览器禁用存储时，本次会话仍可继续调整。
    }
  }

  const sidebarStyle = computed(() => {
    const width = displayWidth('sidebar')
    return width === null ? undefined : { '--nav-width': `${width}px` }
  })

  return {
    identityKey,
    isNarrow,
    preview,
    sidebarStyle,
    limitsFor,
    displayWidth,
    previewWidth,
    clearPreview,
    saveWidth,
  }
})
