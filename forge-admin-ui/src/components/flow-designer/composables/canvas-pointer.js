/** 同一手势最多每个动画帧更新一次，松手时同步应用最后一个位置。 */
export function trackCanvasPointer(event, { move, end, cancel }) {
  const id = event.pointerId
  let frame = null
  let next = null

  function flush() {
    frame = null
    const position = next
    next = null
    if (position)
      move(position)
  }

  function handleMove(current) {
    if (current.pointerId !== id)
      return
    next = current
    frame ??= window.requestAnimationFrame(flush)
  }

  function stop() {
    if (frame !== null)
      window.cancelAnimationFrame(frame)
    frame = null
    next = null
    window.removeEventListener('pointermove', handleMove, true)
    window.removeEventListener('pointerup', handleEnd, true)
    window.removeEventListener('pointercancel', handleCancel, true)
    window.removeEventListener('blur', handleCancel)
  }

  function handleEnd(current) {
    if (current.pointerId !== id)
      return
    if (frame !== null)
      window.cancelAnimationFrame(frame)
    next = current
    flush()
    stop()
    end?.(current)
  }

  function handleCancel(current) {
    if (current.type !== 'blur' && current.pointerId !== id)
      return
    stop()
    cancel?.()
  }

  window.addEventListener('pointermove', handleMove, true)
  window.addEventListener('pointerup', handleEnd, true)
  window.addEventListener('pointercancel', handleCancel, true)
  window.addEventListener('blur', handleCancel)
  return stop
}
