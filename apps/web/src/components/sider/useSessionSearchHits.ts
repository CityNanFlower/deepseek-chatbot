import { useEffect, useState } from 'react'
import { searchSessionMessages, type SessionSearchHit } from '../../services/chat/search.js'
import { useChatStore } from '../../services/chat/store.js'
import { useSessionSearch } from './sessionSearchState.js'

/** 跨会话内容搜索：输入防抖 200ms，会话列表变化时重搜 */
export const useSessionSearchHits = (enabled = true) => {
  const sessions = useChatStore((state) => state.sessions)
  const query = useSessionSearch((state) => state.query)
  const needle = query.trim()
  const [hits, setHits] = useState<SessionSearchHit[]>([])
  const [searching, setSearching] = useState(false)

  useEffect(() => {
    if (!enabled || !needle) {
      setHits([])
      setSearching(false)
      return
    }
    setSearching(true)
    let cancelled = false
    const timer = setTimeout(() => {
      void searchSessionMessages(sessions, needle)
        .then((result) => {
          if (!cancelled) {
            setHits(result)
            setSearching(false)
          }
        })
        .catch(() => {
          if (!cancelled) {
            setHits([])
            setSearching(false)
          }
        })
    }, 200)
    return () => {
      cancelled = true
      clearTimeout(timer)
    }
  }, [needle, sessions, enabled])

  return { needle, hits, searching }
}
