import { create } from 'zustand'
import { createId } from '../../utils/id.js'
import { analyzeSessionContext, planRequestContext } from '../../context/budget.js'
import { summarizeContext } from '../../context/summarize.js'
import { ApiError, streamMessage } from '../api/client.js'
import type { ChatModel, CreateMessageRequest } from '../api/types.js'
import { buildMessageRequest } from '../api/request.js'
import { extractFileIds, getFileErrorCode, isRetryableApiError } from '../api/errors.js'
import { cancelUpload, describeUploadError, uploadAttachment, useUploads } from '../attachments.js'
import { useSettings } from '../settings.js'
import {
  EXPERT_WEB_SEARCH_MAX_USES,
  profileSupportsSearch,
  resolveSessionProfile,
  type ModeId,
} from '../../modes/modes.js'
import {
  clampCreateTemperature,
  resetWelcomeMode,
  welcomeSessionMode,
} from '../../modes/welcomeMode.js'
import type { GenreId } from './genres.js'
import { findPreset } from './presets.js'
import { appendBranch, getVisibleMessages, normalizeSession, selectVersion } from './branches.js'
import * as db from './db.js'
import {
  clearAllDrafts,
  clearDraft,
  clearSentDraft,
  getDraft,
  prepareDraftMessage,
} from './drafts.js'
import { createLatestReminder } from './latestReminder.js'
import {
  applyEvent,
  canContinueReply,
  getContextRounds,
  settleReply,
  toRequestMessages,
} from './reply.js'
import { buildSystemPrompt } from './system.js'
import { generateSessionTitle } from './title.js'
import {
  toSessionSummary,
  type AssistantMessage,
  type FileAttachment,
  type Message,
  type Session,
  type SessionSummary,
  type UserMessage,
} from './types.js'

/** 会话绑定模式的请求模型；极速/专家取能力表默认，创作按建会话时确定的档位 */
const resolveSessionModel = (session: Session | undefined): ChatModel => {
  const createModel = session?.createModel
  return resolveSessionProfile(session?.modeId ?? 'chat', createModel).model
}

/** 保留最近打开的详情；当前会话、生成中及尚未成功保存的会话不淘汰。 */
const SESSION_CACHE_LIMIT = 5
/** 服务端判定 file_id 失效后，重新补传并重发的最多次数（不含首次请求） */
const FILE_RETRY_LIMIT = 2
/** 退避基数，第 n 次重试等待 2^n 倍；连续失败达到上限就放弃，把原始报错展示出来 */
const FILE_RETRY_BASE_DELAY = 1000

/** 模式能力表决定可声明的工具；智能搜索开关再控制 web_search（极速扩展工具 / 专家标准工具）。 */
const serverTools = (mode: ModeId, search: boolean): NonNullable<CreateMessageRequest['tools']> => {
  if (mode === 'chat') {
    const tools: NonNullable<CreateMessageRequest['tools']> = [
      { type: 'deepseek_read_url', name: 'deepseek_read_url' },
    ]
    if (search) {
      tools.push({ type: 'deepseek_web_search', name: 'deepseek_web_search' })
    }
    return tools
  }
  if (mode === 'expert' && search) {
    return [
      {
        type: 'web_search_20250305',
        name: 'web_search',
        max_uses: EXPERT_WEB_SEARCH_MAX_USES,
      },
    ]
  }
  // 创作无检索；专家关闭搜索时不声明任何工具。
  return []
}

/** 允许自动补标题的请求；手动重命名后取消本轮标题写入，包含主动清空标题的情况。 */
const titleRequests = new Set<AbortController>()

/** 自动整理记忆：同一会话同时只跑一个摘要，冷却 5 分钟 */
const autoMemoryTasks = new Set<string>()
const autoMemoryState = new Map<string, { at: number; rounds: number }>()
const AUTO_MEMORY_COOLDOWN = 5 * 60_000
const AUTO_MEMORY_ROUND_GAP = 8

type ChatState = {
  ready: boolean
  initError: boolean
  /** 历史导入或全部删除期间锁定交互，提交成功前仍展示原有记录。 */
  importingHistory: boolean
  /** 仅列表元数据，按 updatedAt 降序；流式消息更新不会改变此数组。 */
  sessions: SessionSummary[]
  sessionCache: Record<string, Session>
  sessionLoadErrors: Record<string, boolean>
  sessionSaveErrors: Record<string, boolean>
  /** null 表示新对话（欢迎页） */
  activeId: string | null
  /** 搜索跳转等待定位的消息；MessageList 消费后清空 */
  focusMessageId: string | null
  /** 正在生成回复的会话 */
  streaming: Record<string, AbortController>
}

export const useChatStore = create<ChatState>(() => ({
  ready: false,
  initError: false,
  importingHistory: false,
  sessions: [],
  sessionCache: {},
  sessionLoadErrors: {},
  sessionSaveErrors: {},
  activeId: null,
  focusMessageId: null,
  streaming: {},
}))

const { getState: get, setState: set } = useChatStore

const sortSessions = (sessions: SessionSummary[]) =>
  [...sessions].sort((a, b) => b.updatedAt - a.updatedAt)

const getSession = (id: string) => {
  const cache = get().sessionCache
  return Object.hasOwn(cache, id) ? cache[id] : undefined
}

const getStreamController = (id: string) => {
  const streams = get().streaming
  return Object.hasOwn(streams, id) ? streams[id] : undefined
}

const sameSummary = (a: SessionSummary, b: SessionSummary) =>
  a.title === b.title &&
  a.createdAt === b.createdAt &&
  a.updatedAt === b.updatedAt &&
  a.pinned === b.pinned

const sessionAccess = new Map<string, number>()
const unsavedSessions = new Set<string>()
/** 保存失败时保留原件，重试成功后才释放。 */
const pendingFiles = new Map<string, db.StoredFile[]>()
const deletingSessions = new Set<string>()
const deletionTasks = new Set<Promise<boolean>>()
const streamFlushes = new Map<string, () => void>()
let accessSequence = 0
let historyEpoch = 0
let initTask: Promise<void> | undefined
const sessionLoads = new Map<string, { promise: Promise<void> }>()

const touchSession = (id: string) => sessionAccess.set(id, ++accessSequence)

const trimSessionCache = () => {
  const state = get()
  const ids = Object.keys(state.sessionCache)
  if (ids.length <= SESSION_CACHE_LIMIT) {
    return
  }
  const removable = ids
    .filter(
      (id) =>
        id !== state.activeId &&
        !Object.hasOwn(state.streaming, id) &&
        !unsavedSessions.has(id) &&
        !deletingSessions.has(id)
    )
    .sort((a, b) => (sessionAccess.get(a) ?? 0) - (sessionAccess.get(b) ?? 0))
  const evicted = new Set(removable.slice(0, ids.length - SESSION_CACHE_LIMIT))
  for (const id of evicted) {
    sessionAccess.delete(id)
  }
  if (evicted.size > 0) {
    set({
      sessionCache: Object.fromEntries(
        Object.entries(state.sessionCache).filter(([id]) => !evicted.has(id))
      ),
    })
  }
}

const updateSession = (id: string, update: (session: Session) => Session) =>
  set((state) => {
    const previous = Object.hasOwn(state.sessionCache, id) ? state.sessionCache[id] : undefined
    if (!previous) {
      return state
    }
    const session = update(previous)
    if (session === previous) {
      return state
    }
    return {
      sessionCache: { ...state.sessionCache, [id]: session },
      sessions: sameSummary(previous, session)
        ? state.sessions
        : sortSessions(
            state.sessions.map((summary) =>
              summary.id === id ? toSessionSummary(session) : summary
            )
          ),
    }
  })

const updateReply = (sessionId: string, reply: AssistantMessage) =>
  updateSession(sessionId, (session) => ({
    ...session,
    messages: session.messages.map((message) =>
      message.id === reply.id
        ? { ...reply, parentId: message.parentId, selectedChildId: message.selectedChildId }
        : message
    ),
  }))

const persist = (sessionId: string) => {
  const session = getSession(sessionId)
  if (session) {
    unsavedSessions.add(sessionId)
    if (deletingSessions.has(sessionId)) {
      return
    }
    const epoch = historyEpoch
    const files = pendingFiles.get(sessionId)
    void db
      .saveSession(session, files)
      .then(() => {
        if (epoch !== historyEpoch || !getSession(sessionId)) {
          return
        }
        if (pendingFiles.get(sessionId) === files) {
          pendingFiles.delete(sessionId)
        }
        if (getSession(sessionId) === session) {
          unsavedSessions.delete(sessionId)
          set((state) => ({
            sessionSaveErrors: Object.fromEntries(
              Object.entries(state.sessionSaveErrors).filter(([id]) => id !== sessionId)
            ),
          }))
          trimSessionCache()
        }
      })
      .catch((error: unknown) => {
        db.reportStorageError('save session')(error)
        if (epoch === historyEpoch && getSession(sessionId)) {
          set((state) => ({
            sessionSaveErrors: { ...state.sessionSaveErrors, [sessionId]: true },
          }))
        }
      })
  }
}

export const retrySaveSessions = () => {
  if (!get().importingHistory) {
    unsavedSessions.forEach(persist)
  }
}

/** 离开前先合并尚未绘制的增量；隐藏期间浏览器可能暂停动画帧。 */
export const bindChatPersistence = () => {
  const save = () => {
    if (get().importingHistory) {
      return
    }
    for (const [id, flush] of streamFlushes) {
      flush()
      persist(id)
    }
    for (const id of unsavedSessions) {
      if (!streamFlushes.has(id)) {
        persist(id)
      }
    }
  }
  const onVisibilityChange = () => {
    if (document.visibilityState === 'hidden') {
      save()
    }
  }
  document.addEventListener('visibilitychange', onVisibilityChange)
  window.addEventListener('pagehide', save)
  return () => {
    document.removeEventListener('visibilitychange', onVisibilityChange)
    window.removeEventListener('pagehide', save)
  }
}

/** 单轮请求覆盖项（语音通话用）：不修改会话绑定与全局设置。 */
export type MessageOverrides = {
  /** 覆盖深度思考开关；创作模式始终强制关 */
  thinking?: boolean
  /** 覆盖智能搜索；极速/专家生效 */
  search?: boolean
  /** 追加到 system 末尾（语音情景提示） */
  systemSuffix?: string
}

/** 按会话模式创建回复：思考/搜索开关随模式收放，模型按档位解析。 */
const createReply = (
  session: Session | undefined,
  overrides?: MessageOverrides
): AssistantMessage => {
  const modeId = session?.modeId ?? 'chat'
  const { thinking, search } = useSettings.getState()
  return {
    id: createId(),
    role: 'assistant',
    createdAt: Date.now(),
    model: resolveSessionModel(session),
    // 极速/专家随开关；创作强制关（decisions §2 + 2026-11-17 反馈）
    thinking: modeId === 'create' ? false : (overrides?.thinking ?? thinking),
    // 服务端搜索：极速走扩展工具，专家走标准工具
    search: profileSupportsSearch(resolveSessionProfile(modeId, session?.createModel))
      ? (overrides?.search ?? search)
      : false,
    prefix: true,
    status: 'pending',
    blocks: [],
  }
}

/** 仍在生成中的回复（页面关闭或导出时未结束）按「已停止」处理 */
const settleInterrupted = (session: Session): Session => {
  if (
    !session.messages.some(
      (m) => m.role === 'assistant' && (m.status === 'pending' || m.status === 'streaming')
    )
  ) {
    return session
  }
  return {
    ...session,
    messages: session.messages.map((m) =>
      m.role === 'assistant' && (m.status === 'pending' || m.status === 'streaming')
        ? settleReply(m, 'stopped', session.updatedAt)
        : m
    ),
  }
}

export const initChat = (): Promise<void> => {
  if (get().ready) {
    return Promise.resolve()
  }
  if (initTask) {
    return initTask
  }
  const epoch = historyEpoch
  set({ initError: false })
  initTask = (async () => {
    try {
      const summaries = await db.loadSessionSummaries()
      if (epoch === historyEpoch) {
        set({ ready: true, sessions: sortSessions(summaries) })
      }
    } catch (error) {
      if (epoch === historyEpoch) {
        set({ initError: true })
        db.reportStorageError('read local sessions')(error)
      }
    } finally {
      if (epoch === historyEpoch) {
        initTask = undefined
      }
    }
  })()
  return initTask
}

/** 同一会话合并并发读取；切换只改变 activeId，旧请求不会把界面切回去。 */
const ensureSessionLoaded = (id: string): Promise<void> => {
  if (getSession(id)) {
    return Promise.resolve()
  }
  const pending = sessionLoads.get(id)
  if (pending) {
    return pending.promise
  }
  const epoch = historyEpoch
  set((state) => ({ sessionLoadErrors: { ...state.sessionLoadErrors, [id]: false } }))
  const load = { promise: Promise.resolve() }
  sessionLoads.set(id, load)
  load.promise = (async () => {
    try {
      const stored = await db.loadSession(id)
      if (epoch !== historyEpoch || sessionLoads.get(id) !== load) {
        return
      }
      const summary = get().sessions.find((session) => session.id === id)
      if (!summary) {
        return
      }
      if (!stored) {
        throw new Error(`Session ${id} is missing from local storage`)
      }
      const settled = settleInterrupted(normalizeSession(stored))
      // 读取期间可能已在列表重命名，保留最新元数据，不能让旧读取覆盖它。
      const session = sameSummary(settled, summary) ? settled : { ...settled, ...summary }
      touchSession(id)
      set((state) => ({ sessionCache: { ...state.sessionCache, [id]: session } }))
      if (session !== stored) {
        persist(id)
      }
      trimSessionCache()
    } catch (error) {
      if (epoch === historyEpoch && sessionLoads.get(id) === load) {
        set((state) => ({ sessionLoadErrors: { ...state.sessionLoadErrors, [id]: true } }))
        db.reportStorageError('read session')(error)
      }
    } finally {
      if (sessionLoads.get(id) === load) {
        sessionLoads.delete(id)
      }
    }
  })()
  return load.promise
}

/** 等所有回复的收尾（落盘）完成 */
const waitForIdle = (sessionId?: string) =>
  new Promise<void>((resolve) => {
    const isIdle = (state: ChatState) =>
      sessionId === undefined
        ? Object.keys(state.streaming).length === 0
        : !Object.hasOwn(state.streaming, sessionId)
    if (isIdle(get())) {
      resolve()
      return
    }
    const unsubscribe = useChatStore.subscribe((state) => {
      if (isIdle(state)) {
        unsubscribe()
        resolve()
      }
    })
  })

/**
 * 替换历史对话：先写入暂存，成功后原子替换旧记录；写入为空即删除全部会话与附件。
 * 期间停止生成并禁止修改会话；失败时清除暂存，保留原有记录。
 */
export const replaceHistory = async (write: () => Promise<void>): Promise<number> => {
  if (get().importingHistory) {
    throw new Error('History replacement is already in progress')
  }
  set({ importingHistory: true })
  try {
    for (const controller of Object.values(get().streaming)) {
      controller.abort()
    }
    // 已开始的单条删除先同步到内存，避免本次替换失败后列表残留已被删除的记录。
    await Promise.all(deletionTasks)
    historyEpoch += 1
    initTask = undefined
    sessionLoads.clear()
    await waitForIdle()
    await db.clearStaging()
    let summaries: SessionSummary[]
    try {
      await write()
      summaries = await db.commitStaging()
    } catch (error) {
      await db.clearStaging().catch(db.reportStorageError('clear unfinished history replacement'))
      throw error
    }
    sessionAccess.clear()
    unsavedSessions.clear()
    pendingFiles.clear()
    clearAllDrafts()
    set({
      ready: true,
      initError: false,
      sessions: sortSessions(summaries),
      sessionCache: {},
      sessionLoadErrors: {},
      sessionSaveErrors: {},
      activeId: null,
    })
    return summaries.length
  } finally {
    set({ importingHistory: false })
    retrySaveSessions()
    const { activeId, ready } = get()
    // 替换失败时恢复被取消的详情读取，原有记录继续可用。
    if (activeId !== null) {
      void ensureSessionLoaded(activeId)
    } else if (!ready) {
      void initChat()
    }
  }
}

/**
 * 合并导入历史：与 replaceHistory 相同的串行/中止/暂存保护，但不清空本地数据。
 * 已存在的会话 id 跳过，新会话追加到列表；当前会话、草稿与附件保持不变。
 * 返回新增/跳过数量，供界面提示「已导入 N 个」或「没有新增会话」。
 */
export const mergeHistory = async (
  write: () => Promise<void>
): Promise<{ imported: number; skipped: number }> => {
  if (get().importingHistory) {
    throw new Error('History merge is already in progress')
  }
  set({ importingHistory: true })
  try {
    for (const controller of Object.values(get().streaming)) {
      controller.abort()
    }
    await Promise.all(deletionTasks)
    historyEpoch += 1
    initTask = undefined
    sessionLoads.clear()
    await waitForIdle()
    await db.clearStaging()
    let result: db.MergeResult
    try {
      await write()
      result = await db.mergeStaging()
    } catch (error) {
      await db.clearStaging().catch(db.reportStorageError('clear unfinished history merge'))
      throw error
    }
    const added = result.summaries
    set((state) => ({
      ready: true,
      initError: false,
      // 新会话按原有排序规则并入，已加载的会话缓存与当前选择保持不动
      sessions: sortSessions([...state.sessions, ...added]),
    }))
    return { imported: result.imported, skipped: result.skipped }
  } finally {
    set({ importingHistory: false })
    retrySaveSessions()
    const { activeId, ready } = get()
    if (activeId !== null) {
      void ensureSessionLoaded(activeId)
    } else if (!ready) {
      void initChat()
    }
  }
}

export const newChat = () => {
  if (!get().importingHistory) {
    // 每个新对话从设置的默认模式开始（欢迎页胶囊的临时选择不跨新对话保留）
    resetWelcomeMode()
    set({ activeId: null })
    trimSessionCache()
  }
}

export const selectSession = (id: string) => {
  if (!get().importingHistory && get().sessions.some((session) => session.id === id)) {
    touchSession(id)
    set({ activeId: id })
    void ensureSessionLoaded(id)
    trimSessionCache()
  }
}

/** 搜索命中后跳转会话并请求定位到该消息。 */
export const openMessage = (sessionId: string, messageId: string) => {
  selectSession(sessionId)
  set({ focusMessageId: messageId })
}

export const renameSession = (id: string, title: string) => {
  if (get().importingHistory || deletingSessions.has(id)) {
    return
  }
  const controller = getStreamController(id)
  if (controller) {
    titleRequests.delete(controller)
  }
  if (getSession(id)) {
    updateSession(id, (session) => ({ ...session, title }))
    persist(id)
  } else {
    set((state) => ({
      sessions: state.sessions.map((session) =>
        session.id === id ? { ...session, title } : session
      ),
    }))
    void db.renameSession(id, title).catch(db.reportStorageError('rename session'))
  }
}

/** 置顶/取消置顶；与重命名一样，未打开的会话只改列表元数据。 */
export const setSessionPinned = (id: string, pinned: boolean) => {
  if (get().importingHistory || deletingSessions.has(id)) {
    return
  }
  if (getSession(id)) {
    updateSession(id, (session) => ({ ...session, pinned }))
    persist(id)
  } else {
    set((state) => ({
      sessions: state.sessions.map((session) =>
        session.id === id ? { ...session, pinned } : session
      ),
    }))
    void db.setSessionPinned(id, pinned).catch(db.reportStorageError('pin session'))
  }
}

/**
 * 删除会话；本地原件仅在没有其他会话引用时清理。远端文件不删：导入、编辑、重新生成都会复用同一个附件，
 * 同一服务端文件可能被多个会话引用，不维护引用计数。
 */
export const removeSession = (id: string): Promise<boolean> => {
  const task = removeSessionData(id).finally(() => deletionTasks.delete(task))
  deletionTasks.add(task)
  return task
}

const removeSessionData = async (id: string): Promise<boolean> => {
  if (get().importingHistory || deletingSessions.has(id)) {
    return false
  }
  const epoch = historyEpoch
  deletingSessions.add(id)
  try {
    getStreamController(id)?.abort()
    // 等本会话的流收尾，避免删除之后又被收尾保存写回来。
    await waitForIdle(id)
    if (epoch !== historyEpoch) {
      return false
    }
    await db.deleteSession(id)
    if (epoch !== historyEpoch) {
      return true
    }
    sessionLoads.delete(id)
    sessionAccess.delete(id)
    unsavedSessions.delete(id)
    pendingFiles.delete(id)
    clearDraft(id)
    set((state) => ({
      sessions: state.sessions.filter((session) => session.id !== id),
      sessionCache: Object.fromEntries(
        Object.entries(state.sessionCache).filter(([key]) => key !== id)
      ),
      sessionLoadErrors: Object.fromEntries(
        Object.entries(state.sessionLoadErrors).filter(([key]) => key !== id)
      ),
      sessionSaveErrors: Object.fromEntries(
        Object.entries(state.sessionSaveErrors).filter(([key]) => key !== id)
      ),
      activeId: state.activeId === id ? null : state.activeId,
    }))
    return true
  } catch (error) {
    db.reportStorageError('delete session')(error)
    return false
  } finally {
    deletingSessions.delete(id)
    // 删除失败时保留会话，并保存停止生成后的最新状态。
    if (getSession(id)) {
      if (get().importingHistory) {
        unsavedSessions.add(id)
      } else {
        persist(id)
      }
    }
  }
}

export const stopReply = (sessionId: string) => getStreamController(sessionId)?.abort()

type PreparedMessage = {
  text: string
  files: (FileAttachment & { serverId: string; blob: Blob })[]
}

/**
 * 提交一条消息（草稿或语音通话转写）：建会话、写入用户消息与占位回复、发起流。
 * 同步返回会话 id；失败返回 null。附件由调用方准备。
 */
const submitMessage = (
  targetSessionId: string | null,
  prepared: PreparedMessage,
  overrides?: MessageOverrides
): string | null => {
  if (get().importingHistory || !get().ready) {
    return null
  }
  const { text, files } = prepared
  const now = Date.now()
  let sessionId = targetSessionId
  if (
    sessionId !== null &&
    (deletingSessions.has(sessionId) || getStreamController(sessionId) || !getSession(sessionId))
  ) {
    return null
  }
  if (sessionId === null) {
    // 欢迎页胶囊选定的模式在建会话时绑定，之后只读（decisions §5）。
    const mode = welcomeSessionMode()
    const preset =
      mode.modeId === 'create' && mode.presetId && mode.presetId !== 'none'
        ? findPreset(mode.presetId)
        : undefined
    const session: Session = {
      id: createId(),
      title: '',
      createdAt: now,
      updatedAt: now,
      messages: [],
      rootMessageId: null,
      modeId: mode.modeId,
      ...(mode.createModel ? { createModel: mode.createModel } : {}),
      // 预设写入会话快照：之后编辑预设不影响本会话（decisions §4）
      ...(preset && mode.modeId === 'create'
        ? { preset: { id: preset.id, name: preset.name, system: preset.system } }
        : {}),
      ...(mode.modeId === 'create' && mode.genreId ? { genreId: mode.genreId } : {}),
      ...(mode.modeId === 'create' && mode.temperature !== undefined
        ? { temperature: mode.temperature }
        : {}),
    }
    sessionId = session.id
    touchSession(session.id)
    set((state) => ({
      sessions: [toSessionSummary(session), ...state.sessions],
      sessionCache: { ...state.sessionCache, [session.id]: session },
      activeId: session.id,
    }))
  }
  const current = getSession(sessionId)
  if (!current) {
    return null
  }
  const history = getVisibleMessages(current)
  const question: UserMessage = {
    id: createId(),
    role: 'user',
    content: text,
    files: files.map(({ id, serverId, name, size, isImage, mimeType }) => ({
      id,
      serverId,
      name,
      size,
      isImage,
      mimeType,
    })),
    createdAt: now,
  }
  const reply = createReply(current, overrides)
  updateSession(sessionId, (session) => ({
    ...appendBranch(session, history.at(-1)?.id ?? null, [question, reply]),
    updatedAt: now,
  }))
  if (files.length > 0) {
    pendingFiles.set(sessionId, [
      ...(pendingFiles.get(sessionId) ?? []),
      ...files.map(({ id, blob }) => ({ id, blob })),
    ])
  }
  persist(sessionId)
  void streamReply(sessionId, reply, { history, question }, overrides)
  return sessionId
}

/**
 * 提交指定会话的最新草稿；null 表示新建会话。
 * 同步接收成功才清空草稿，附件原件由会话接管；保存失败仍通过保存入口重试。
 */
export const sendMessage = (targetSessionId: string | null) => {
  if (get().importingHistory || !get().ready) {
    return false
  }
  const prepared = prepareDraftMessage(getDraft(targetSessionId), useUploads.getState().tasks)
  if (!prepared) {
    return false
  }
  const sessionId = submitMessage(targetSessionId, prepared)
  if (sessionId === null) {
    return false
  }
  clearSentDraft(targetSessionId)
  return true
}

/**
 * 语音通话：直接用转写文本提交一轮，不读写输入框草稿。
 * 返回新建/目标会话 id；生成中、导入中或数据未就绪时返回 null。
 */
export const sendTextMessage = (
  targetSessionId: string | null,
  text: string,
  overrides?: MessageOverrides
): string | null => {
  const content = text.trim()
  if (!content) {
    return null
  }
  return submitMessage(targetSessionId, { text: content, files: [] }, overrides)
}

/** 重新生成当前路径上的回答：在原问题下新增版本，不覆盖旧回答和后续对话。 */
export const regenerateReply = (sessionId: string, messageId?: string) => {
  if (get().importingHistory || deletingSessions.has(sessionId)) {
    return
  }
  const session = getSession(sessionId)
  if (!session || getStreamController(sessionId)) {
    return
  }
  const path = getVisibleMessages(session)
  const index =
    messageId === undefined ? path.length - 1 : path.findIndex((m) => m.id === messageId)
  const question = path[index - 1]
  if (question?.role !== 'user' || path[index]?.role !== 'assistant') {
    return
  }
  const history = path.slice(0, index - 1)
  const reply = createReply(session)
  updateSession(sessionId, (s) => ({
    ...appendBranch(s, question.id, [reply]),
    updatedAt: Date.now(),
  }))
  persist(sessionId)
  void streamReply(sessionId, reply, { history, question })
}

/** 编辑提问后新增同父版本，保留原文件；旧问题的所有回答与后续对话仍可切回。 */
export const editMessage = (sessionId: string, messageId: string, content: string): boolean => {
  if (get().importingHistory || deletingSessions.has(sessionId)) {
    return false
  }
  const session = getSession(sessionId)
  if (!session || getStreamController(sessionId)) {
    return false
  }
  const path = getVisibleMessages(session)
  const index = path.findIndex((message) => message.id === messageId)
  const previous = path[index]
  const text = content.trim()
  if (previous?.role !== 'user' || (!text && previous.files.length === 0)) {
    return false
  }
  const question: UserMessage = {
    id: createId(),
    role: 'user',
    content: text,
    files: previous.files,
    createdAt: Date.now(),
  }
  const reply = createReply(session)
  updateSession(sessionId, (s) => ({
    ...appendBranch(s, path[index - 1]?.id ?? null, [question, reply]),
    updatedAt: Date.now(),
  }))
  persist(sessionId)
  void streamReply(sessionId, reply, { history: path.slice(0, index), question })
  return true
}

/** 创作模式选项：切换预设（写快照）/体裁/温度/模型档；生成中与导入期间禁用 */
export const setSessionCreateOptions = (
  sessionId: string,
  patch: {
    presetId?: string
    genreId?: GenreId
    temperature?: number
    /** 创作模型档：标准 flash / 强化 v4-pro（输入区开关行切换，逐轮生效） */
    createModel?: ChatModel
  }
) => {
  const session = getSession(sessionId)
  if (
    !session ||
    session.modeId !== 'create' ||
    get().importingHistory ||
    getStreamController(sessionId)
  ) {
    return
  }
  updateSession(sessionId, (current) => {
    const next: Session = { ...current }
    if (patch.presetId !== undefined) {
      const preset = patch.presetId === 'none' ? undefined : findPreset(patch.presetId)
      if (preset) {
        next.preset = { id: preset.id, name: preset.name, system: preset.system }
      } else {
        delete next.preset
      }
    }
    if (patch.genreId !== undefined) {
      next.genreId = patch.genreId
    }
    if (patch.temperature !== undefined) {
      next.temperature = clampCreateTemperature(patch.temperature)
    }
    if (patch.createModel !== undefined) {
      next.createModel = patch.createModel
    }
    return next
  })
  persist(sessionId)
}

/**
 * 写入/清除长期记忆（#5）：摘要由 context/summarize 生成，原始消息不动。
 * 生成中禁止改写，避免与流式落盘交错。
 */
export const setSessionMemory = (sessionId: string, memory: string | null) => {
  const session = getSession(sessionId)
  if (!session || get().importingHistory || getStreamController(sessionId)) {
    return false
  }
  const text = memory?.trim()
  updateSession(sessionId, (current) => {
    const next: Session = { ...current }
    if (text) {
      next.memory = text
    } else {
      delete next.memory
    }
    return next
  })
  persist(sessionId)
  return true
}

/**
 * 自动整理记忆（上下文与记忆开启后的固有行为）：
 * 历史开始被裁剪或接近压缩阈值时触发；
 * 回答完成且流已释放后执行，同一会话同时只跑一个，5 分钟冷却、至少间隔 8 轮。
 * 失败静默，不打断对话。
 */
const maybeAutoSummarize = (sessionId: string) => {
  const settings = useSettings.getState()
  if (!settings.contextManagerEnabled) {
    return
  }
  if (
    get().importingHistory ||
    getStreamController(sessionId) ||
    autoMemoryTasks.has(sessionId) ||
    deletingSessions.has(sessionId)
  ) {
    return
  }
  const session = getSession(sessionId)
  if (!session) {
    return
  }
  const last = getVisibleMessages(session)
    .filter((message) => message.role === 'assistant')
    .at(-1)
  if (!last || last.status !== 'done' || last.stopReason === 'refusal') {
    return
  }
  const apiKey = settings.apiKey
  if (!apiKey) {
    return
  }
  const usage = analyzeSessionContext(session, settings.contextBudget, settings.contextBudgetCustomK)
  const rounds = usage.plan.totalRounds
  const previous = autoMemoryState.get(sessionId)
  const now = Date.now()
  const cooled = !previous || now - previous.at >= AUTO_MEMORY_COOLDOWN
  const gap = !previous || rounds - previous.rounds >= AUTO_MEMORY_ROUND_GAP
  const needed = usage.plan.droppedRounds > 0 || usage.shouldCompact
  if (!cooled || !gap || !needed || rounds < 3) {
    return
  }
  autoMemoryTasks.add(sessionId)
  const controller = new AbortController()
  void summarizeContext(apiKey, getVisibleMessages(session), session.memory, controller.signal)
    .then((summary) => {
      if (
        getSession(sessionId) &&
        !getStreamController(sessionId) &&
        !get().importingHistory &&
        !deletingSessions.has(sessionId)
      ) {
        setSessionMemory(sessionId, summary)
        autoMemoryState.set(sessionId, { at: Date.now(), rounds })
      }
    })
    .catch(() => {
      // 自动整理失败不提示；下次满足条件时再试。
    })
    .finally(() => autoMemoryTasks.delete(sessionId))
}

export const selectMessageVersion = (sessionId: string, messageId: string) => {
  if (get().importingHistory || deletingSessions.has(sessionId)) {
    return
  }
  if (getStreamController(sessionId)) {
    return
  }
  updateSession(sessionId, (session) => selectVersion(session, messageId))
  persist(sessionId)
}

/** 继续最后一条未完成的回答：保留原消息与开关，仅将新流的内容追加到原块之后。 */
export const continueReply = (sessionId: string, messageId: string) => {
  if (get().importingHistory || deletingSessions.has(sessionId)) {
    return
  }
  const session = getSession(sessionId)
  if (!session || getStreamController(sessionId)) {
    return
  }
  const path = getVisibleMessages(session)
  const question = path.at(-2)
  const previous = path.at(-1)
  if (
    question?.role !== 'user' ||
    previous?.role !== 'assistant' ||
    previous.id !== messageId ||
    !canContinueReply(previous)
  ) {
    return
  }
  const { thinking, search } = useSettings.getState()
  const modeId = session.modeId ?? 'chat'
  const reply: AssistantMessage = {
    ...previous,
    // 未记录请求配置的回复，续写时使用会话绑定的模型和当前开关。
    model: previous.model ?? resolveSessionModel(session),
    thinking: previous.thinking ?? (modeId === 'create' ? false : thinking),
    search: previous.search ?? (
      profileSupportsSearch(resolveSessionProfile(modeId, session.createModel)) ? search : false
    ),
    status: 'pending',
    stopReason: undefined,
    stopDetails: undefined,
    error: undefined,
  }
  updateReply(sessionId, reply)
  updateSession(sessionId, (s) => ({ ...s, updatedAt: Date.now() }))
  persist(sessionId)
  void streamReply(sessionId, reply, { history: path.slice(0, -2), question, prefix: previous })
}

/** 附件补传失败后重试：保留原回答位置，重新补传并请求 */
export const retryUpload = (sessionId: string, messageId: string) => {
  if (get().importingHistory || deletingSessions.has(sessionId)) {
    return
  }
  const session = getSession(sessionId)
  if (!session || getStreamController(sessionId)) {
    return
  }
  const path = getVisibleMessages(session)
  const index = path.findIndex((message) => message.id === messageId)
  const question = path[index - 1]
  const previous = path[index]
  if (
    question?.role !== 'user' ||
    previous?.role !== 'assistant' ||
    previous.error?.kind !== 'upload'
  ) {
    return
  }
  const reply: AssistantMessage = { ...previous, status: 'pending', error: undefined }
  updateReply(sessionId, reply)
  persist(sessionId)
  void streamReply(sessionId, reply, { history: path.slice(0, index - 1), question })
}

type Request = { history: Message[]; question: UserMessage; prefix?: AssistantMessage }

/** 把补传得到的 serverId 写回会话里所有引用同一附件的消息（编辑、重新生成会共用附件） */
const saveServerIds = (sessionId: string, serverIds: Map<string, string>) => {
  if (serverIds.size === 0) {
    return
  }
  updateSession(sessionId, (session) => ({
    ...session,
    messages: session.messages.map((message) =>
      message.role === 'user' && message.files.some((file) => serverIds.has(file.id))
        ? {
            ...message,
            files: message.files.map((file) =>
              serverIds.has(file.id) ? { ...file, serverId: serverIds.get(file.id) ?? null } : file
            ),
          }
        : message
    ),
  }))
  persist(sessionId)
}

/**
 * 附件的服务端 id：已有直接用；正在上传的等待同一任务；否则读取本地原件补传。
 * 本地也没有原件（导入的文档附件只有元数据）时返回 null，该附件只展示、不进入请求。
 */
const ensureServerId = async (apiKey: string, file: FileAttachment): Promise<string | null> => {
  if (file.serverId) {
    return file.serverId
  }
  const task = useUploads.getState().tasks[file.id]
  if (task?.status === 'done') {
    return task.serverId
  }
  const blob = await db.loadFile(file.id)
  if (!blob) {
    return null
  }
  return uploadAttachment(apiKey, file.id, blob, file.name, file.isImage)
}

/** 用会话里的最新消息替换请求快照：重传前会重置附件的 serverId，快照必须跟着更新 */
const refreshRequest = (sessionId: string, request: Request): Request => {
  const session = getSession(sessionId)
  if (!session) {
    return request
  }
  const byId = new Map(session.messages.map((message) => [message.id, message]))
  const pick = <T extends Message>(message: T): T =>
    (byId.get(message.id) as T | undefined) ?? message
  return {
    history: request.history.map(pick),
    question: pick(request.question),
    prefix: request.prefix,
  }
}

/**
 * 发送前补齐附件的 serverId。
 * - 本轮提问的附件并行补齐，任一失败则整体失败，已成功的照常写回，重试时复用成功结果；
 * - 历史轮次（仅进入上下文的）中没有 serverId 的附件，多为导入的图片：从最新的消息往前逐张补传，
 *   失败静默跳过，该附件不进入本次请求，下次发送时再试。
 */
const prepareFiles = async (sessionId: string, request: Request, signal: AbortSignal) => {
  const epoch = historyEpoch
  // 服务端判定 file_id 失效时会清掉会话里的 serverId，先用最新消息替换请求快照，
  // 否则快照里仍是旧 id，补传会直接复用它。
  request = refreshRequest(sessionId, request)
  const apiKey = useSettings.getState().apiKey ?? ''
  const serverIds = new Map<string, string>()
  // 停止生成立即生效；上传本身不取消（输入框与其他消息可能共用同一任务），完成后照常写回 serverId
  const aborted = new Promise<never>((_, reject) => {
    signal.addEventListener('abort', () => reject(signal.reason), { once: true })
  })
  const uploads = Promise.allSettled(
    request.question.files.map(async (file) => {
      const serverId = await ensureServerId(apiKey, file)
      if (serverId) {
        serverIds.set(file.id, serverId)
      }
    })
  )
  void uploads.then(() => {
    if (epoch === historyEpoch) {
      saveServerIds(sessionId, serverIds)
    }
  })
  const results = await Promise.race([uploads, aborted])
  const failed = results.find((result) => result.status === 'rejected')
  if (failed) {
    throw failed.reason
  }

  const pending = new Map<string, FileAttachment>()
  const rounds = getContextRounds(request.history)
  for (const [user] of rounds) {
    for (const file of user.files) {
      if (!file.serverId && !serverIds.has(file.id) && !pending.has(file.id)) {
        pending.set(file.id, file)
      }
    }
  }
  for (const file of pending.values()) {
    signal.throwIfAborted()
    try {
      const serverId = await Promise.race([ensureServerId(apiKey, file), aborted])
      if (serverId) {
        serverIds.set(file.id, serverId)
        saveServerIds(sessionId, new Map([[file.id, serverId]]))
      }
    } catch {
      signal.throwIfAborted()
    }
  }

  // 用补齐后的会话重新取历史与提问，保证请求里都是 serverId
  const session = getSession(sessionId)
  const resolve = <T extends Message>(message: T): T =>
    (session?.messages.find((m) => m.id === message.id) as T | undefined) ?? message
  return {
    history: request.history.map(resolve),
    question: resolve(request.question),
    prefix: request.prefix,
  }
}

/** 本次请求实际会用到的服务端 file_id */
const collectServerFileIds = (request: Request): Set<string> => {
  const ids = new Set<string>()
  const add = (files: FileAttachment[]) => {
    for (const file of files) {
      if (file.serverId) {
        ids.add(file.serverId)
      }
    }
  }
  add(request.question.files)
  for (const [user] of getContextRounds(request.history)) {
    add(user.files)
  }
  return ids
}

/**
 * 服务端判定 file_id 失效时，清掉对应附件的 serverId 并丢弃旧的上传任务，
 * 下一次补齐会重新读取本地原件上传。报错里点名了 file_id 就只重置这些，
 * 没点名（如 invalid file_id）则重置本次请求用到的全部附件。
 */
const reuploadInvalidatedFiles = (sessionId: string, request: Request, error: unknown): boolean => {
  if (!(error instanceof ApiError) || !getFileErrorCode(error)) {
    return false
  }
  const mentioned = extractFileIds(error.message)
  // 重试时原始快照里还是上一轮已被清掉的 serverId，先换成会话里的最新消息
  const targets =
    mentioned.length > 0
      ? new Set(mentioned)
      : collectServerFileIds(refreshRequest(sessionId, request))
  const session = getSession(sessionId)
  if (targets.size === 0 || !session) {
    return false
  }
  const localIds: string[] = []
  const messages = session.messages.map((message) => {
    if (message.role !== 'user') {
      return message
    }
    let changed = false
    const files = message.files.map((file) => {
      if (!file.serverId || !targets.has(file.serverId)) {
        return file
      }
      localIds.push(file.id)
      changed = true
      return { ...file, serverId: null }
    })
    return changed ? { ...message, files } : message
  })
  if (localIds.length === 0) {
    return false
  }
  updateSession(sessionId, (current) => ({ ...current, messages }))
  // 上传任务里可能还留着同一个失效的 serverId，清掉后 ensureServerId 才会重新上传
  localIds.forEach(cancelUpload)
  persist(sessionId)
  return true
}

/** 重传前的退避等待；停止生成时立即返回，由调用方按已停止收尾 */
const waitForRetry = (attempt: number, signal: AbortSignal) =>
  new Promise<void>((resolve) => {
    function onAbort() {
      clearTimeout(timer)
      resolve()
    }
    const timer = setTimeout(
      () => {
        signal.removeEventListener('abort', onAbort)
        resolve()
      },
      FILE_RETRY_BASE_DELAY * 2 ** attempt
    )
    signal.addEventListener('abort', onAbort, { once: true })
  })

/**
 * 专家/创作的独立标题请求（flash 非思考，成本低）。
 * 会话已有标题（含生成期间用户手动重命名）则跳过写入；删除/替换历史期间不发起。
 */
const requestSessionTitle = async (sessionId: string, question: string) => {
  if (!question.trim() || getSession(sessionId)?.title || get().importingHistory) {
    return
  }
  const controller = new AbortController()
  titleRequests.add(controller)
  try {
    const title = await generateSessionTitle(
      useSettings.getState().apiKey ?? '',
      question,
      controller.signal
    )
    if (
      title &&
      titleRequests.has(controller) &&
      !controller.signal.aborted &&
      !get().importingHistory &&
      !getSession(sessionId)?.title
    ) {
      updateSession(sessionId, (session) => ({ ...session, title }))
      // 独立请求在 streamReply 收尾落盘之后才返回，标题需要单独落盘。
      persist(sessionId)
    }
  } catch {
    // 标题生成失败保持现状；回答不受影响。
  } finally {
    titleRequests.delete(controller)
  }
}

/**
 * 流式输出计时：相邻 content_block_delta 间隔 ≤2s 才计入活跃生成时间
 * （与服务端工具往返/长停顿区分开，口径同 Android ReplyAccumulator）。
 */
type StreamTiming = {
  firstDeltaAt: number | null
  lastDeltaAt: number | null
  genActiveMillis: number
}

const createStreamTiming = (): StreamTiming => ({
  firstDeltaAt: null,
  lastDeltaAt: null,
  genActiveMillis: 0,
})

const noteOutputDelta = (timing: StreamTiming, at: number) => {
  timing.firstDeltaAt ??= at
  if (timing.lastDeltaAt !== null) {
    const gap = at - timing.lastDeltaAt
    if (gap >= 0 && gap <= 2000) {
      timing.genActiveMillis += gap
    }
  }
  timing.lastDeltaAt = at
}

/** 流结束时的纯生成耗时；续写段累加到已有值上。 */
const applyNetGenMillis = (
  reply: AssistantMessage,
  timing: StreamTiming,
  now: number
): AssistantMessage => {
  const current =
    timing.genActiveMillis > 0
      ? timing.genActiveMillis
      : timing.firstDeltaAt === null
        ? 0
        : Math.max(0, now - timing.firstDeltaAt)
  if (current <= 0) {
    return reply
  }
  return { ...reply, netGenMillis: (reply.netGenMillis ?? 0) + current }
}

/**
 * 请求并消费流：先补齐附件的 serverId，再发请求；流式增量按动画帧刷新内存，完成、失败或停止后落盘。
 * 补传失败时回复记为 upload 错误，可重试。
 * 服务端判定 file_id 失效时重新补传后重发，退避重试且次数有上限，超过则按原始报错收尾。
 */
const streamReply = async (
  sessionId: string,
  initial: AssistantMessage,
  request: Request,
  overrides?: MessageOverrides
) => {
  const controller = new AbortController()
  // 会话级模式只读：生成期间以会话绑定为准；同流标题仅极速，专家/创作走独立请求。
  const session = getSession(sessionId)
  const modeId = session?.modeId ?? 'chat'
  const profile = resolveSessionProfile(modeId, session?.createModel)
  // 标准 web_search 与 safety_check / title 互斥；仅专家开启搜索时触发独立标题。
  const proWebSearch = modeId === 'expert' && (initial.search ?? false)
  const sameStreamTitle = profile.sameStreamTitle && !getSession(sessionId)?.title
  if (sameStreamTitle) {
    titleRequests.add(controller)
  }
  set((state) => ({ streaming: { ...state.streaming, [sessionId]: controller } }))
  let reply = initial
  let frame = 0
  const flush = () => {
    cancelAnimationFrame(frame)
    frame = 0
    updateReply(sessionId, reply)
  }
  streamFlushes.set(sessionId, flush)

  try {
    for (let attempt = 0; ; attempt += 1) {
      const timing = createStreamTiming()
      /** 收尾统一写入本次尝试的纯生成耗时（续写会累加到已有值上） */
      const finish = (
        status: 'done' | 'stopped' | 'error',
        error?: AssistantMessage['error']
      ) => {
        const at = Date.now()
        reply = settleReply(applyNetGenMillis(reply, timing, at), status, at, error)
      }
      /** 附件补齐前出错属于上传失败，请求还没有发出 */
      let preparing = true
      let receivedContent = false
      try {
        const prepared = await prepareFiles(sessionId, request, controller.signal)
        preparing = false
        // 附件就绪后获取本轮信息；续写沿用原回答快照，重新生成的快照独立保存。
        const latestReminder = prepared.prefix
          ? prepared.prefix.latestReminder
          : createLatestReminder(useSettings.getState())
        reply = { ...reply, latestReminder }
        updateReply(sessionId, reply)
        persist(sessionId)
        const requestModel = initial.model ?? resolveSessionModel(getSession(sessionId))
        const settings = useSettings.getState()
        const managerEnabled = settings.contextManagerEnabled
        const baseSystem = buildSystemPrompt(getSession(sessionId), {
          includeMemory: managerEnabled,
        })
        // 语音通话的情景提示只影响本轮，不写入会话快照
        const system = overrides?.systemSuffix
          ? `${baseSystem}\n\n${overrides.systemSuffix}`
          : baseSystem
        // 上下文与记忆开启时才做预算裁剪；关闭时恢复原始全量历史行为。
        const context = managerEnabled
          ? planRequestContext(prepared.history, {
              system,
              model: requestModel,
              budgetSetting: settings.contextBudget,
              modeId,
              customK: settings.contextBudgetCustomK,
            })
          : undefined
        const messages = toRequestMessages(
          prepared.history,
          prepared.question,
          prepared.prefix,
          initial.thinking ?? false,
          latestReminder,
          requestModel,
          context?.rounds
        )
        const events = streamMessage(
          useSettings.getState().apiKey ?? '',
          buildMessageRequest({
            model: requestModel,
            // 创作模式 = 基础身份 + 预设快照 + 体裁尾注；长期记忆统一注入 system
            system,
            messages,
            thinking: initial.thinking ?? false,
            // 思考开启时带上模式档位（专家默认 high；创作强制关不发送）
            effort: initial.thinking ? profile.effort : undefined,
            maxTokens: profile.maxTokens,
            // 创作采样温度随会话可调（0.85–1.0）；其余模式无采样
            temperature: profile.sampling
              ? clampCreateTemperature(
                  getSession(sessionId)?.temperature ?? profile.sampling.temperature
                )
              : undefined,
            tools: serverTools(modeId, initial.search ?? false),
            // 标准 web_search 不能与 safety_check / title 同请求（服务端限制）
            safetyCheck: profile.safetyCheck && !proWebSearch,
            title: sameStreamTitle && titleRequests.has(controller),
          }),
          controller.signal
        )
        const blockIndexes = new Map<number, number>()
        for await (const event of events) {
          receivedContent ||= event.type === 'content_block_start'
          if (
            event.type === 'message_delta' &&
            (event.delta.stop_reason === 'end_turn' || event.delta.stop_reason === 'max_tokens') &&
            event.delta.title?.trim() &&
            titleRequests.has(controller) &&
            !controller.signal.aborted &&
            !get().importingHistory
          ) {
            const title = event.delta.title.trim()
            updateSession(sessionId, (session) => (session.title ? session : { ...session, title }))
            titleRequests.delete(controller)
          }
          const at = Date.now()
          if (event.type === 'content_block_delta') {
            noteOutputDelta(timing, at)
          }
          reply = applyEvent(reply, event, at, blockIndexes)
          if (document.visibilityState === 'hidden') {
            flush()
          } else {
            frame ||= requestAnimationFrame(flush)
          }
        }
        finish('done')
        // 专家/创作：回答完成后另发独立标题请求（pro 不支持同流 title）。
        if ((modeId === 'create' || modeId === 'expert') && !controller.signal.aborted) {
          void requestSessionTitle(sessionId, request.question.content)
        }
        break
      } catch (error) {
        if (controller.signal.aborted) {
          finish('stopped')
          break
        }
        if (preparing) {
          finish('error', {
            kind: 'upload',
            message: '',
            localMessage: describeUploadError(error),
            retryable: isRetryableApiError(error),
          })
          break
        }
        // 附件失效：重新补传后重发。收到过内容块（含丢弃的客户端工具）后不自动重发。
        if (
          attempt < FILE_RETRY_LIMIT &&
          !receivedContent &&
          reuploadInvalidatedFiles(sessionId, request, error)
        ) {
          await waitForRetry(attempt, controller.signal)
          if (controller.signal.aborted) {
            finish('stopped')
            break
          }
          continue
        }
        if (error instanceof ApiError && error.kind === 'interrupted' && reply.stopReason) {
          // 已收到 message_delta 的结束原因，只是缺了结尾的 message_stop
          finish('done')
        } else if (error instanceof ApiError) {
          finish('error', {
            kind: error.kind,
            message: error.message,
            status: error.status,
            localMessage: error.localMessage,
          })
        } else {
          finish('error', {
            kind: 'protocol',
            message: error instanceof Error ? error.message : String(error),
          })
        }
        break
      }
    }
  } finally {
    titleRequests.delete(controller)
    streamFlushes.delete(sessionId)
    cancelAnimationFrame(frame)
    updateReply(sessionId, reply)
    set((state) => ({
      streaming: Object.fromEntries(
        Object.entries(state.streaming).filter(([id]) => id !== sessionId)
      ),
    }))
    persist(sessionId)
    maybeAutoSummarize(sessionId)
  }
}
