import { showToast } from '../../components/base/toastState.js'
import { getVisibleMessages } from '../chat/branches.js'
import { getReplyText } from '../chat/reply.js'
import { useChatStore } from '../chat/store.js'
import { useSettings } from '../settings.js'
import { describeReadAloudError, startReadAloud } from './readAloud.js'

/**
 * 自动朗读：监听流式结束，开关打开时朗读该会话最新一条完成回复。
 * 模块被 App 引入即生效；只读新生成的回复，不读历史。
 */
let streamingIds = new Set(Object.keys(useChatStore.getState().streaming))
let lastAutoId: string | null = null

useChatStore.subscribe((state) => {
  const next = new Set(Object.keys(state.streaming))
  const ended = [...streamingIds].filter((id) => !next.has(id))
  streamingIds = next
  if (ended.length === 0 || !useSettings.getState().autoReadAloud) {
    return
  }
  for (const id of ended) {
    const session = Object.hasOwn(state.sessionCache, id) ? state.sessionCache[id] : undefined
    if (!session) {
      continue
    }
    const last = getVisibleMessages(session)
      .filter((message) => message.role === 'assistant')
      .at(-1)
    if (!last || last.status !== 'done' || last.id === lastAutoId) {
      continue
    }
    const text = getReplyText(last)
    if (!text) {
      continue
    }
    lastAutoId = last.id
    startReadAloud(last.id, text, (error) => showToast(describeReadAloudError(error)))
  }
})
