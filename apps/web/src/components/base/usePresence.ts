import { useEffect, useState } from 'react'

/** 开合过渡：open=false 后保持挂载 ms 毫秒供退出动画播放，再卸载 */
export const usePresence = (open: boolean, ms = 180) => {
  const [mounted, setMounted] = useState(open)
  const [exiting, setExiting] = useState(false)
  useEffect(() => {
    if (open) {
      setMounted(true)
      setExiting(false)
      return
    }
    if (!mounted) {
      return
    }
    setExiting(true)
    const timer = setTimeout(() => {
      setMounted(false)
      setExiting(false)
    }, ms)
    return () => clearTimeout(timer)
  }, [open, ms, mounted])
  return { mounted, exiting }
}
