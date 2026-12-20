import { usePreferredReducedMotion, useResizeObserver } from '@vueuse/core'
import { nextTick, onBeforeUnmount, watch } from 'vue'

const menuPadding = 8
const rowPitch = 40
const easing = 'cubic-bezier(0.22, 1, 0.36, 1)'

export function revealNavigationRows(scroll, first, last = first) {
  if (!scroll || !first || !last)
    return
  const box = scroll.getBoundingClientRect()
  const start = first.getBoundingClientRect().top
  const end = last.getBoundingClientRect().bottom
  const top = box.top + menuPadding
  const bottom = box.top + scroll.clientHeight - menuPadding
  // 长分组只滚动本菜单。空间不够时从第一项开始显示完整行。
  if (start < top || end - start > bottom - top)
    scroll.scrollTop += start - top
  else if (end > bottom)
    scroll.scrollTop += end - bottom
}

export function getSelectionOffset(before, after) {
  if (!before || !after || before.clipped || after.clipped || Math.abs(before.width - after.width) > 1)
    return 0
  const offset = before.top - after.top
  return Math.abs(offset) <= rowPitch * 6 ? offset : 0
}

export function useNavigationListReveal(scroll, sources, currentSelector = '[aria-current]') {
  let height
  const revealCurrent = () => {
    const el = scroll.value
    revealNavigationRows(el, el?.querySelector(currentSelector))
  }
  useResizeObserver(scroll, () => {
    const nextHeight = scroll.value?.clientHeight
    if (height !== nextHeight) {
      height = nextHeight
      revealCurrent()
    }
  })
  watch(sources, revealCurrent, { flush: 'post' })
}

export function useSideMenuPosition({ scroll, currentKey, routePath, collapsed, isResizing }) {
  const motion = usePreferredReducedMotion()
  let animation
  let revealTimer
  let height
  let update = 0

  function currentRow() {
    return scroll.value?.querySelector('[data-menu-current]:not([inert] *)')
  }

  function selectionRect(element) {
    if (!element || !scroll.value)
      return null
    const { top, bottom } = element.getBoundingClientRect()
    const boundary = scroll.value.getBoundingClientRect()
    return { top, width: scroll.value.clientWidth, clipped: top < boundary.top || bottom > boundary.bottom }
  }

  function cancelReveal() {
    window.clearTimeout(revealTimer)
  }

  function reveal(rows = () => [currentRow()], waitForGroup = false) {
    cancelReveal()
    const run = () => {
      if (isResizing() || !scroll.value)
        return
      const [first, ...rest] = rows()
      revealNavigationRows(scroll.value, first, rest.at(-1) || first)
    }
    if (waitForGroup && motion.value !== 'reduce')
      revealTimer = window.setTimeout(run, 210)
    else
      run()
  }

  watch([currentKey, routePath, collapsed], async ([key, , iconOnly], [oldKey, , oldIconOnly]) => {
    const revision = ++update
    // 动画进行中读取正在显示的底色位置，快速切换时从该帧续接。
    const before = selectionRect(currentRow()?.querySelector('.forge-side-menu-selection'))
    animation?.cancel()
    await nextTick()
    if (revision !== update)
      return
    const selection = currentRow()?.querySelector('.forge-side-menu-selection')
    if (key !== oldKey && iconOnly === oldIconOnly && motion.value !== 'reduce' && !isResizing()) {
      const offset = getSelectionOffset(before, selectionRect(selection))
      if (offset && selection.animate) {
        animation = selection.animate([
          { transform: `translateY(${offset}px)`, opacity: 0.62 },
          { transform: 'translateY(0)', opacity: 1 },
        ], { duration: 220, easing })
      }
    }
    reveal()
    if (key !== oldKey && scroll.value?.querySelector('.forge-side-menu-children.is-expanded')) {
      // 新展开的网格实际高度在过渡结束后才稳定。
      reveal(undefined, true)
    }
  })

  useResizeObserver(scroll, () => {
    const nextHeight = scroll.value?.clientHeight
    if (height !== nextHeight) {
      height = nextHeight
      reveal()
    }
  })
  onBeforeUnmount(() => {
    update++
    cancelReveal()
    animation?.cancel()
  })

  return { reveal, cancelReveal }
}
