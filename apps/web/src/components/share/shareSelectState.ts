import { create } from 'zustand'
import { getVisibleMessages } from '../../services/chat/branches.js'
import { useChatStore } from '../../services/chat/store.js'
import type { AssistantMessage, Session, UserMessage } from '../../services/chat/types.js'

export type Round = { user: UserMessage | null; assistant: AssistantMessage | null }

export const buildRounds = (session: Session): Round[] => {
  const rounds: Round[] = []
  for (const message of getVisibleMessages(session)) {
    if (message.role === 'user') {
      rounds.push({ user: message, assistant: null })
    } else {
      const last = rounds.at(-1)
      if (last && !last.assistant) {
        last.assistant = message
      } else {
        rounds.push({ user: null, assistant: message })
      }
    }
  }
  return rounds
}

export type ShareRoundRole = 'user' | 'assistant'

type ShareSelectState = {
  sessionId: string | null
  /** 从消息分享键进入时预选该消息所在轮 */
  messageId: string | null
  /** 勾选状态放在 store：设置页往返、组件重挂载都不丢失 */
  selected: Record<number, ShareRoundRole>
}

export const useShareSelect = create<ShareSelectState>(() => ({
  sessionId: null,
  messageId: null,
  selected: {},
}))

const initialSelection = (sessionId: string, messageId?: string) => {
  if (!messageId) {
    return {}
  }
  const session = useChatStore.getState().sessionCache[sessionId]
  if (!session) {
    return {}
  }
  const rounds = buildRounds(session)
  const index = rounds.findIndex(
    (round) => round.user?.id === messageId || round.assistant?.id === messageId
  )
  if (index < 0) {
    return {}
  }
  const role: ShareRoundRole = rounds[index].user?.id === messageId ? 'user' : 'assistant'
  return { [index]: role }
}

export const openShareSelect = (sessionId: string, messageId?: string) =>
  useShareSelect.setState({
    sessionId,
    messageId: messageId ?? null,
    selected: initialSelection(sessionId, messageId),
  })

export const closeShareSelect = () =>
  useShareSelect.setState({ sessionId: null, messageId: null, selected: {} })

export const toggleShareRound = (index: number, role: ShareRoundRole) =>
  useShareSelect.setState((state) => {
    if (state.selected[index]) {
      return {
        selected: Object.fromEntries(
          Object.entries(state.selected).filter(([key]) => Number(key) !== index)
        ),
      }
    }
    return { selected: { ...state.selected, [index]: role } }
  })

export const toggleAllShareRounds = (session: Session) =>
  useShareSelect.setState((state) => {
    const rounds = buildRounds(session)
    if (rounds.length > 0 && Object.keys(state.selected).length === rounds.length) {
      return { selected: {} }
    }
    return {
      selected: Object.fromEntries(
        rounds.map((round, index) => [index, round.user ? 'user' : 'assistant'])
      ),
    }
  })
