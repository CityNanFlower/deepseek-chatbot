import { memo, useMemo } from 'react'
import type { Source } from '../../services/chat/view.js'
import { toMdAst } from '../../services/markdown/parse.js'
import { useScrollToBottom } from '../messages/scrollContext.js'
import { MarkdownAstRenderer } from './MarkdownAstRenderer.js'
import { useThrottleMarkdownRender } from './useThrottleMarkdownRender.js'
import './markdown.css'
import './highlight.css'

/**
 * 流式预闭合（对齐 Android Markdown）：增量到达时 ** / ` 可能尚未配对，
 * 解析器会把未配对符号按字面渲染（输出里闪出单独的 **）；
 * 末尾自动补一个闭合符，让粗体/代码即时成型。完成后原文已配对，不再处理。
 */
const closeStreamingMarkdown = (markdown: string): string => {
  let out = markdown
  if (out.split('**').length - 1 === 1) {
    out += '**'
  }
  if ((out.match(/`/g)?.length ?? 0) % 2 === 1) {
    out += '`'
  }
  return out
}

/**
 * 渲染链路：节流 → 解析 AST → 渲染。
 * 传入 sources 时把正文里的 [citation:N] 渲染为角标。
 */
export const Markdown = memo(function Markdown({
  content,
  loading,
  cacheKey,
  className,
  disableLink,
  sources,
}: {
  content: string
  loading: boolean
  cacheKey: string
  className?: string
  disableLink: boolean
  sources?: Source[]
}) {
  const scrollToBottom = useScrollToBottom()
  const throttledMarkdown = useThrottleMarkdownRender(content, loading)
  const ast = useMemo(() => {
    if (!throttledMarkdown) {
      return null
    }
    const source = loading ? closeStreamingMarkdown(throttledMarkdown) : throttledMarkdown
    return toMdAst(source, { sources, disableLink })
  }, [throttledMarkdown, loading, sources, disableLink])
  return ast ? (
    <MarkdownAstRenderer
      key={cacheKey}
      className={className}
      ast={ast}
      loading={loading}
      onUpdate={scrollToBottom}
    />
  ) : null
})
