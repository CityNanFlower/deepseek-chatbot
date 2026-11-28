import { FLUKE, WAVE } from '../../components/brand/WhaleMark.js'
import { createId } from '../../utils/id.js'

/** 一次分享生成的卡片记录；仅存本机，供数据管理查看与再次分享 */
export type ShareEntry = {
  id: string
  sessionId: string
  title: string
  excerpt: string
  /** 分享的最后一轮锚点消息：查看会话时定位到该组（多组分享落到最后一组） */
  lastMessageId?: string
  at: number
}

const STORAGE_KEY = 'chat-demo:shared-sessions'
const MAX_ENTRIES = 50

export const listShares = (): ShareEntry[] => {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    const parsed: unknown = raw ? JSON.parse(raw) : []
    return Array.isArray(parsed) ? (parsed as ShareEntry[]) : []
  } catch {
    return []
  }
}

const writeShares = (entries: ShareEntry[]) => {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(entries))
  } catch {
    // 存储不可用时分享本身仍应成功
  }
}

export const recordShare = (entry: Omit<ShareEntry, 'id' | 'at'>): ShareEntry => {
  const saved = { ...entry, id: createId(), at: Date.now() }
  writeShares([saved, ...listShares()].slice(0, MAX_ENTRIES))
  return saved
}

export const removeShare = (id: string) => {
  writeShares(listShares().filter((entry) => entry.id !== id))
}

const WIDTH = 750
const PAD = 56
const BRAND = '#3964fe'
const TEXT = '#1f2329'
const SECONDARY = '#4b5563'
const CAPTION = '#9ca3af'
const FONT = "system-ui, -apple-system, 'Segoe UI', 'PingFang SC', 'Microsoft YaHei', sans-serif"

const wrapText = (
  ctx: CanvasRenderingContext2D,
  text: string,
  maxWidth: number,
  maxLines: number
) => {
  const lines: string[] = []
  let line = ''
  for (const char of text) {
    if (ctx.measureText(line + char).width > maxWidth && line) {
      lines.push(line)
      line = char
      if (lines.length === maxLines) {
        break
      }
    } else {
      line += char
    }
  }
  if (lines.length < maxLines && line) {
    lines.push(line)
  }
  if (lines.length === maxLines && line && lines[maxLines - 1] !== line) {
    lines[maxLines - 1] = `${lines[maxLines - 1].slice(0, -1)}…`
  }
  return lines
}

/** 分享卡片里的对话轮次正文 */
export type ShareRound = { role: 'user' | 'assistant'; text: string }

const drawBrand = (ctx: CanvasRenderingContext2D) => {
  ctx.save()
  ctx.translate(PAD, PAD)
  ctx.scale(44 / 64, 44 / 64)
  ctx.fillStyle = BRAND
  ctx.fill(new Path2D(FLUKE))
  ctx.strokeStyle = BRAND
  ctx.lineWidth = 2.6
  ctx.lineCap = 'round'
  ctx.stroke(new Path2D(WAVE))
  ctx.restore()
  ctx.fillStyle = BRAND
  ctx.font = `600 26px ${FONT}`
  ctx.textBaseline = 'middle'
  ctx.fillText('ChatBot for DeepSeek', PAD + 56, PAD + 22)
  ctx.textBaseline = 'top'
}

const drawFooter = (ctx: CanvasRenderingContext2D, y: number, at?: number) => {
  ctx.fillStyle = '#e5e7eb'
  ctx.fillRect(PAD, y, WIDTH - PAD * 2, 1)
  y += 24
  ctx.fillStyle = CAPTION
  ctx.font = `400 18px ${FONT}`
  ctx.fillText('内容由 AI 生成，请仔细甄别', PAD, y)
  ctx.textAlign = 'right'
  ctx.fillText(new Date(at ?? Date.now()).toLocaleString(), WIDTH - PAD, y)
  ctx.textAlign = 'left'
}

const toBlob = (canvas: HTMLCanvasElement): Promise<Blob> =>
  new Promise((resolve, reject) => {
    canvas.toBlob(
      (blob) => (blob ? resolve(blob) : reject(new Error('canvas toBlob failed'))),
      'image/png'
    )
  })

/** 分享卡片 PNG：品牌标记 + 标题 + 回答摘要 + 免责声明，2x 分辨率 */
export const renderShareCard = (entry: {
  title: string
  excerpt: string
  at?: number
}): Promise<Blob> => {
  const canvas = document.createElement('canvas')
  const ctx = canvas.getContext('2d')
  if (!ctx) {
    return Promise.reject(new Error('canvas unavailable'))
  }
  const inner = WIDTH - PAD * 2
  ctx.font = `600 32px ${FONT}`
  const titleLines = wrapText(ctx, entry.title, inner, 2)
  const excerpt = entry.excerpt.replace(/\s+/g, ' ').trim()
  ctx.font = `400 22px ${FONT}`
  const excerptLines = excerpt ? wrapText(ctx, excerpt, inner, 7) : []
  const height =
    PAD +
    44 +
    40 +
    titleLines.length * 44 +
    (excerptLines.length ? 20 + excerptLines.length * 34 : 0) +
    32 +
    1 +
    24 +
    26 +
    PAD
  canvas.width = WIDTH * 2
  canvas.height = height * 2
  ctx.scale(2, 2)
  ctx.fillStyle = '#ffffff'
  ctx.fillRect(0, 0, WIDTH, height)

  drawBrand(ctx)

  let y = PAD + 44 + 40
  ctx.fillStyle = TEXT
  ctx.font = `600 32px ${FONT}`
  for (const line of titleLines) {
    ctx.fillText(line, PAD, y)
    y += 44
  }
  if (excerptLines.length) {
    y += 20
    ctx.fillStyle = SECONDARY
    ctx.font = `400 22px ${FONT}`
    for (const line of excerptLines) {
      ctx.fillText(line, PAD, y)
      y += 34
    }
  }
  y += 32
  drawFooter(ctx, y, entry.at)

  return toBlob(canvas)
}

/** 多轮对话长图卡片：用户气泡右对齐 + 回答正文左对齐，2x 分辨率 */
export const renderConversationCard = (entry: {
  title: string
  rounds: ShareRound[]
  at?: number
}): Promise<Blob> => {
  const canvas = document.createElement('canvas')
  const ctx = canvas.getContext('2d')
  if (!ctx) {
    return Promise.reject(new Error('canvas unavailable'))
  }
  const inner = WIDTH - PAD * 2
  ctx.font = `600 32px ${FONT}`
  const titleLines = wrapText(ctx, entry.title, inner, 2)

  type Op = { role: 'user' | 'assistant'; lines: string[]; width: number }
  const ops: Op[] = []
  ctx.font = `400 22px ${FONT}`
  for (const round of entry.rounds) {
    const text = round.text.replace(/\s+/g, ' ').trim()
    if (!text) {
      continue
    }
    if (round.role === 'user') {
      const lines = wrapText(ctx, text, inner * 0.78 - 40, 12)
      const width = Math.max(...lines.map((line) => ctx.measureText(line).width)) + 40
      ops.push({ role: 'user', lines, width })
    } else {
      ops.push({ role: 'assistant', lines: wrapText(ctx, text, inner, 60), width: inner })
    }
  }
  const bodyHeight = ops.reduce(
    (sum, op) => sum + op.lines.length * 34 + (op.role === 'user' ? 48 : 24),
    0
  )
  const height = PAD + 44 + 40 + titleLines.length * 44 + 28 + bodyHeight + 32 + 1 + 24 + 26 + PAD
  canvas.width = WIDTH * 2
  canvas.height = height * 2
  ctx.scale(2, 2)
  ctx.fillStyle = '#ffffff'
  ctx.fillRect(0, 0, WIDTH, height)

  drawBrand(ctx)
  let y = PAD + 44 + 40
  ctx.fillStyle = TEXT
  ctx.font = `600 32px ${FONT}`
  for (const line of titleLines) {
    ctx.fillText(line, PAD, y)
    y += 44
  }
  y += 28
  ctx.font = `400 22px ${FONT}`
  for (const op of ops) {
    if (op.role === 'user') {
      const x = WIDTH - PAD - op.width
      const boxHeight = op.lines.length * 34 + 28
      ctx.fillStyle = '#dbe7fb'
      ctx.beginPath()
      ctx.roundRect(x, y, op.width, boxHeight, 16)
      ctx.fill()
      ctx.fillStyle = TEXT
      let ty = y + 14
      for (const line of op.lines) {
        ctx.fillText(line, x + 20, ty)
        ty += 34
      }
      y += boxHeight + 20
    } else {
      ctx.fillStyle = SECONDARY
      for (const line of op.lines) {
        ctx.fillText(line, PAD, y)
        y += 34
      }
      y += 24
    }
  }
  y += 32
  drawFooter(ctx, y, entry.at)

  return toBlob(canvas)
}
