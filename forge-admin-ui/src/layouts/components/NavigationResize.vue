<template>
  <!-- 绝对定位命中区，菜单与正文的宽度计算包含同一条边框 -->
  <div
    ref="handle" class="navigation-resize" :class="{ 'is-inset': inset, 'is-dragging': dragging }"
    role="separator" tabindex="0" aria-orientation="vertical" :aria-label="`调整${label}宽度`"
    :aria-valuemin="limits?.[0]" :aria-valuemax="limits?.[1]" :aria-valuenow="accessibleWidth"
    :aria-valuetext="`${width} 像素`" title="拖动调整宽度，双击恢复默认宽度"
    @pointerdown="start" @pointermove="move" @pointerup="finish"
    @pointercancel="cancelPointer" @lostpointercapture="cancelPointer"
    @keydown="onKeydown" @dblclick.stop.prevent="widths.saveWidth(kind, null)"
  />
</template>

<script setup>
import { useEventListener, useResizeObserver } from '@vueuse/core'
import { computed, onBeforeUnmount, ref, useTemplateRef, watch } from 'vue'
import { clampNavigationWidth } from '@/layouts/navigation-widths'
import { useNavigationWidthsStore } from '@/stores/layout/navigationWidths'

const props = defineProps({
  kind: { type: String, required: true },
  label: { type: String, required: true },
  inset: Boolean,
  measure: String,
})
const widths = useNavigationWidthsStore()
const handle = useTemplateRef('handle')
const frame = computed(() => handle.value?.closest(props.measure || '.navigation-resize-frame')
  || handle.value?.parentElement)
const limits = computed(() => widths.limitsFor(props.kind))
const width = ref(0)
const dragging = ref(false)
const accessibleWidth = computed(() => limits.value ? clampNavigationWidth(width.value, limits.value) : undefined)
let gesture

function measureWidth() {
  return Math.round(frame.value?.getBoundingClientRect().width || 0)
}

useResizeObserver(frame, () => {
  width.value = measureWidth()
})
watch(frame, () => {
  width.value = measureWidth()
}, { flush: 'post' })

function start(event) {
  if (gesture || !limits.value || !event.isPrimary || event.button !== 0)
    return
  const target = event.currentTarget
  target.setPointerCapture(event.pointerId)
  target.focus({ preventScroll: true })
  gesture = { target, pointerId: event.pointerId, x: event.clientX, width: measureWidth() }
  dragging.value = true
  event.preventDefault()
}

function widthAt(x) {
  const offset = x - gesture.x
  return offset === 0 ? gesture.width : clampNavigationWidth(gesture.width + offset, limits.value)
}

function move(event) {
  if (gesture?.pointerId !== event.pointerId || !limits.value)
    return
  if (event.clientX === gesture.x)
    widths.clearPreview(props.kind)
  else
    widths.previewWidth(props.kind, widthAt(event.clientX))
}

function stopGesture() {
  if (!gesture)
    return
  const { target, pointerId } = gesture
  gesture = null
  dragging.value = false
  widths.clearPreview(props.kind)
  if (target.hasPointerCapture(pointerId))
    target.releasePointerCapture(pointerId)
}

function finish(event) {
  if (gesture?.pointerId !== event.pointerId || !limits.value)
    return
  const next = widthAt(event.clientX)
  const changed = next !== gesture.width
  stopGesture()
  if (changed)
    widths.saveWidth(props.kind, next)
}

function cancelPointer(event) {
  if (gesture?.pointerId === event.pointerId)
    stopGesture()
}

function onKeydown(event) {
  if (!limits.value || gesture)
    return
  const [min, max] = limits.value
  const step = event.shiftKey ? 32 : 8
  const current = measureWidth()
  const values = { ArrowLeft: current - step, ArrowRight: current + step, Home: min, End: max, Enter: null }
  if (!Object.hasOwn(values, event.key))
    return
  event.stopPropagation()
  event.preventDefault()
  const next = values[event.key]
  if (next === null || clampNavigationWidth(next, limits.value) !== current)
    widths.saveWidth(props.kind, next)
}

// 捕获阶段消费拖动中的 Esc，抽屉和弹出层继续显示。
useEventListener('keydown', (event) => {
  if (!gesture || event.key !== 'Escape')
    return
  event.preventDefault()
  event.stopImmediatePropagation()
  stopGesture()
}, { capture: true })
useEventListener('blur', stopGesture)
watch([() => widths.identityKey, () => widths.isNarrow, () => props.kind], stopGesture, { flush: 'sync' })
onBeforeUnmount(stopGesture)
</script>

<style scoped>
.navigation-resize {
  position: absolute;
  z-index: 3;
  inset-block: 0;
  inset-inline-end: -4px;
  width: 9px;
  cursor: col-resize;
  touch-action: none;
  user-select: none;
  color: var(--side-menu-focus-color, var(--primary-color));
}
.navigation-resize.is-inset {
  inset-inline-end: 0;
  width: 8px;
}
.navigation-resize::after {
  content: '';
  position: absolute;
  left: 50%;
  top: 50%;
  width: 2px;
  height: 30px;
  border-radius: 2px;
  transform: translate(-50%, -50%);
  background: currentColor;
  opacity: 0.2;
  pointer-events: none;
}
.navigation-resize:hover::after,
.navigation-resize:focus-visible::after,
.navigation-resize.is-dragging::after {
  opacity: 1;
}
.navigation-resize:focus-visible {
  outline: 2px solid currentColor;
  outline-offset: -2px;
}
</style>
