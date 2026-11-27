import { useEffect } from 'react'
import { closeMobileSider, openMobileSider, useMobileSider } from './mobileSiderState.js'

/** 起点落在输入区（composer 含展开面板）时不接管手势：左右滑动输入框不展开侧边栏 */
const inSwipeIgnored = (target: EventTarget | null) =>
  target instanceof Element && !!target.closest('[data-swipe-ignore]')

/** 起点落在可横向滚动的容器里时不接管手势，避免与代码块/表格横滑冲突 */
const inHorizontalScroller = (target: EventTarget | null) => {
  for (let el = target instanceof Element ? target : null; el; el = el.parentElement) {
    const { overflowX } = getComputedStyle(el)
    if ((overflowX === 'auto' || overflowX === 'scroll') && el.scrollWidth > el.clientWidth) {
      return true
    }
  }
  return false
}

/** 移动端单指横滑：右滑拉出边栏、左滑收起；纵向滚动不受影响 */
export const useSiderSwipe = (enabled: boolean) => {
  useEffect(() => {
    if (!enabled) {
      return
    }
    let startX = 0
    let startY = 0
    let tracking = false
    const onStart = (event: TouchEvent) => {
      if (
        event.touches.length !== 1 ||
        inHorizontalScroller(event.target) ||
        inSwipeIgnored(event.target)
      ) {
        tracking = false
        return
      }
      tracking = true
      startX = event.touches[0].clientX
      startY = event.touches[0].clientY
    }
    const onEnd = (event: TouchEvent) => {
      if (!tracking) {
        return
      }
      tracking = false
      const touch = event.changedTouches[0]
      const dx = touch.clientX - startX
      const dy = touch.clientY - startY
      if (Math.abs(dx) < 60 || Math.abs(dx) < Math.abs(dy) * 1.5) {
        return
      }
      const open = useMobileSider.getState().open
      if (dx > 0 && !open) {
        openMobileSider()
      } else if (dx < 0 && open) {
        closeMobileSider()
      }
    }
    document.addEventListener('touchstart', onStart, { passive: true })
    document.addEventListener('touchend', onEnd, { passive: true })
    return () => {
      document.removeEventListener('touchstart', onStart)
      document.removeEventListener('touchend', onEnd)
    }
  }, [enabled])
}
