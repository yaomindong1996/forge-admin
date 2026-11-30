import { computed, onBeforeUnmount, onMounted, ref } from 'vue'

const MARGIN = 16
const MIN_PANEL_W = 320
const MIN_PANEL_H = 560
const DEFAULT_PANEL_W = 380
const MAX_PANEL_W = 480
const MAX_PANEL_H = 900

function clamp(value, min, max) {
  return Math.min(Math.max(value, min), Math.max(min, max))
}

function defaultPanelHeight(viewportHeight) {
  // 默认尽量贴高：矮屏保底 560，常见屏约 82vh，上限 900
  return clamp(Math.round(viewportHeight * 0.82), MIN_PANEL_H, MAX_PANEL_H)
}

export function useAssistantWindow() {
  const viewport = ref({
    width: typeof window !== 'undefined' ? window.innerWidth : 1280,
    height: typeof window !== 'undefined' ? window.innerHeight : 800,
  })
  const maximized = ref(false)
  const dragging = ref(false)
  const launcherPos = ref({ right: MARGIN, bottom: MARGIN })
  const panelBox = ref({
    right: MARGIN,
    bottom: MARGIN,
    width: DEFAULT_PANEL_W,
    height: defaultPanelHeight(viewport.value.height),
  })

  let activeMode = null
  let dragStart = null
  let moved = false

  function handleResize() {
    viewport.value = { width: window.innerWidth, height: window.innerHeight }
  }

  onMounted(() => {
    window.addEventListener('resize', handleResize)
  })

  onBeforeUnmount(() => {
    window.removeEventListener('resize', handleResize)
  })

  function start(mode, event) {
    if (event.button !== 0)
      return
    if (maximized.value && mode !== 'launcher')
      return
    activeMode = mode
    dragStart = {
      x: event.clientX,
      y: event.clientY,
      launcherRight: launcherPos.value.right,
      launcherBottom: launcherPos.value.bottom,
      right: panelBox.value.right,
      bottom: panelBox.value.bottom,
      width: panelBox.value.width,
      height: panelBox.value.height,
    }
    moved = false
    dragging.value = true
    event.currentTarget?.setPointerCapture?.(event.pointerId)
  }

  function move(event) {
    if (!dragStart || !activeMode)
      return
    const dx = event.clientX - dragStart.x
    const dy = event.clientY - dragStart.y
    // 未超过阈值前不改坐标，避免「点击打开」时轻微抖动把悬浮球甩到屏幕顶部盖住导航
    if (!moved) {
      if (Math.abs(dx) <= 4 && Math.abs(dy) <= 4)
        return
      moved = true
    }

    const vw = viewport.value.width
    const vh = viewport.value.height

    if (activeMode === 'launcher') {
      launcherPos.value = {
        right: clamp(dragStart.launcherRight - dx, 12, vw - 96),
        // 预留顶栏高度，避免悬浮球拖进导航区域（头像+文案约 88px）
        bottom: clamp(dragStart.launcherBottom - dy, 12, vh - 160),
      }
      return
    }

    if (activeMode === 'panel') {
      const w = Math.min(panelBox.value.width, vw - 24)
      const h = Math.min(panelBox.value.height, vh - 24)
      panelBox.value = {
        ...panelBox.value,
        right: clamp(dragStart.right - dx, 12, vw - w - 12),
        bottom: clamp(dragStart.bottom - dy, 12, vh - h - 12),
      }
      return
    }

    if (activeMode === 'resize-w') {
      const maxW = Math.min(MAX_PANEL_W, vw - dragStart.right - 12)
      panelBox.value = {
        ...panelBox.value,
        width: clamp(dragStart.width - dx, MIN_PANEL_W, maxW),
      }
      return
    }

    if (activeMode === 'resize') {
      const maxW = Math.min(MAX_PANEL_W, vw - 24)
      const maxH = Math.min(MAX_PANEL_H, vh - 24)
      panelBox.value = {
        ...panelBox.value,
        width: clamp(dragStart.width + dx, MIN_PANEL_W, maxW),
        height: clamp(dragStart.height + dy, MIN_PANEL_H, maxH),
      }
    }
  }

  function end(event) {
    if (event?.currentTarget?.hasPointerCapture?.(event.pointerId))
      event.currentTarget.releasePointerCapture(event.pointerId)
    activeMode = null
    dragStart = null
    dragging.value = false
  }

  /** 打开面板前强制收口拖拽，防止隐藏 launcher 后仍持有 pointer capture 把位置甩飞 */
  function cancelInteraction() {
    activeMode = null
    dragStart = null
    dragging.value = false
  }

  /** 关闭后若悬浮球盖住顶栏，收回右下角安全区 */
  function clampLauncherAwayFromHeader() {
    const vh = viewport.value.height
    const minBottomFromTop = 72
    const maxBottom = Math.max(MARGIN, vh - minBottomFromTop - 88)
    if (launcherPos.value.bottom > maxBottom) {
      launcherPos.value = {
        right: Math.min(launcherPos.value.right, Math.max(MARGIN, viewport.value.width - 96)),
        bottom: MARGIN,
      }
    }
  }

  function shouldAllowClick() {
    if (moved) {
      moved = false
      return false
    }
    return true
  }

  // Backward-compatible aliases
  function startDrag(event) {
    start('launcher', event)
  }

  const launcherStyle = computed(() => ({
    right: `${launcherPos.value.right}px`,
    bottom: `${launcherPos.value.bottom}px`,
  }))

  const panelStyle = computed(() => {
    if (maximized.value) {
      return {
        right: '16px',
        bottom: '16px',
        width: 'min(420px, calc(100vw - 32px))',
        height: 'min(900px, calc(100vh - 32px))',
      }
    }
    return {
      right: `${clamp(panelBox.value.right, 12, viewport.value.width - 280)}px`,
      bottom: `${clamp(panelBox.value.bottom, 12, viewport.value.height - 280)}px`,
      width: `min(${panelBox.value.width}px, calc(100vw - 24px))`,
      height: `min(${panelBox.value.height}px, calc(100vh - 24px))`,
    }
  })

  return {
    maximized,
    dragging,
    launcherStyle,
    panelStyle,
    start,
    move,
    end,
    cancelInteraction,
    clampLauncherAwayFromHeader,
    startDrag,
    moveDrag: move,
    endDrag: end,
    shouldAllowClick,
  }
}
