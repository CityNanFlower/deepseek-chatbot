import type { Locale } from '../../services/settings.js'

/** 帮助与反馈的分类（对齐官方 FAQ 的横向分类条，附「意见反馈」tab） */
export type FaqCategoryId = 'account' | 'guide' | 'chat' | 'data' | 'feedback'

export type FaqText = { zh: string; en: string }

export type FaqCategory = { id: FaqCategoryId; label: FaqText }

export const FAQ_CATEGORIES: FaqCategory[] = [
  { id: 'account', label: { zh: '账号与 Key', en: 'Account & key' } },
  { id: 'guide', label: { zh: '使用引导', en: 'Getting started' } },
  { id: 'chat', label: { zh: '对话问题', en: 'Chat' } },
  { id: 'data', label: { zh: '数据与隐私', en: 'Data & privacy' } },
  { id: 'feedback', label: { zh: '意见反馈', en: 'Feedback' } },
]

export type FaqItem = {
  id: string
  category: Exclude<FaqCategoryId, 'feedback'>
  question: FaqText
  answer: FaqText
}

export const FAQ_ITEMS: FaqItem[] = [
  {
    id: 'account-key',
    category: 'account',
    question: { zh: '如何填写 API Key？', en: 'How do I enter my API key?' },
    answer: {
      zh: '打开「设置 → 账号管理」，粘贴以 sk- 开头的 Key 并保存。首次启动没有 Key 时也会自动打开该页。',
      en: 'Open Settings → Account, paste the key that starts with sk-, and save. The page also opens automatically on first launch when no key is stored.',
    },
  },
  {
    id: 'account-store',
    category: 'account',
    question: { zh: 'API Key 保存在哪里？会同步吗？', en: 'Where is the key stored? Is it synced?' },
    answer: {
      zh: '只保存在当前浏览器的本机存储里，不会同步或上传到我们的服务器。换浏览器或清除站点数据后需要重新填写。',
      en: 'It stays in this browser’s local storage only. It is never synced or uploaded to our servers; switching browsers or clearing site data means entering it again.',
    },
  },
  {
    id: 'account-invalid',
    category: 'account',
    question: { zh: '提示 Key 无效或余额不足怎么办？', en: 'The key is invalid or out of balance' },
    answer: {
      zh: '到 platform.deepseek.com 检查 Key 是否被删除/重置、账号是否欠费或停用。本应用不代管账号，也不提供代理额度。',
      en: 'Check platform.deepseek.com for a deleted or reset key, outstanding balance, or a disabled account. This app does not manage accounts or provide proxy quota.',
    },
  },
  {
    id: 'guide-modes',
    category: 'guide',
    question: { zh: '极速、专家、创作三种模式怎么选？', en: 'Which mode should I use?' },
    answer: {
      zh: '极速（flash）速度快，支持深度思考与智能搜索；专家（pro）输出上限更高，同样支持深度思考与智能搜索（标准服务端搜索，来源列表通常不带正文角标），但不支持图片；创作模式固定关闭思考，可配置预设、体裁与温度。模式在创建会话时绑定。',
      en: 'Flash is fast and supports thinking and search. Pro has a higher output limit, also supports thinking and search (standard server-side search; sources usually appear as a list without inline citation markers), but not images. Create disables thinking and offers presets, genres and temperature. The mode is fixed when a chat is created.',
    },
  },
  {
    id: 'guide-files',
    category: 'guide',
    question: { zh: '如何上传图片或文档？', en: 'How do I upload images or documents?' },
    answer: {
      zh: '点输入框下方的回形针选择文件。专家模式不支持图片；附件与消息只保存在本机，发送时经你的 Key 直连官方接口。',
      en: 'Use the paperclip below the composer. Pro does not accept images. Attachments and messages stay local and are sent directly to the official API with your key.',
    },
  },
  {
    id: 'guide-history',
    category: 'guide',
    question: { zh: '如何导出或导入历史？', en: 'How do I export or import history?' },
    answer: {
      zh: '打开「设置 → 数据管理」使用导出/导入。ZIP 归档包含会话与图片原件，可用于换设备或备份。',
      en: 'Open Settings → Data to export or import. The ZIP archive contains chats and original images for backup or moving devices.',
    },
  },
  {
    id: 'chat-thinking-search',
    category: 'chat',
    question: { zh: '深度思考与智能搜索怎么用？', en: 'How do thinking and search work?' },
    answer: {
      zh: '输入框下方的两个开关控制本轮请求。思考过程只用于展示，不进入后续上下文；智能搜索极速与专家都可用：极速走 DeepSeek 扩展搜索/网页阅读，正文带引用角标；专家走标准服务端搜索，返回来源列表（通常不带文中角标）。创作模式不支持搜索。',
      en: 'The two toggles below the composer apply to this turn. Thinking is display-only and not sent back as context. Search is available in both Flash and Pro: Flash uses the DeepSeek search/read tools with inline citations; Pro uses standard server-side search and returns a source list without inline markers. Create does not support search.',
    },
  },
  {
    id: 'chat-context',
    category: 'chat',
    question: { zh: '上下文与记忆是什么？', en: 'What is the context manager?' },
    answer: {
      zh: '开启后按预算裁剪历史并注入长期记忆；历史超预算时自动压缩，随总开关生效。可在「开发者工具 → 上下文与记忆」查看占用明细与累计消耗。',
      en: 'When enabled, history is trimmed by budget and long-term memory is injected. Overflow is compacted automatically with the master switch. See Developer → Context for the breakdown and cumulative usage.',
    },
  },
  {
    id: 'chat-truncated',
    category: 'chat',
    question: { zh: '回答被截断怎么办？', en: 'The answer was cut off' },
    answer: {
      zh: '点回答下方的「继续生成」；创作模式达到输出上限时会自动续写。也可以直接重新生成一条更短的回答。',
      en: 'Use Continue below the reply. Create mode auto-continues when it hits the output limit; you can also regenerate a shorter answer.',
    },
  },
  {
    id: 'data-upload',
    category: 'data',
    question: { zh: '我的数据会上传吗？', en: 'Is my data uploaded?' },
    answer: {
      zh: '只有你主动发送的消息与附件会经你的 API Key 直连 DeepSeek 官方接口；设置、历史、头像与 Key 都只在本机。',
      en: 'Only messages and attachments you send go to the official DeepSeek API with your key. Settings, history, avatar and key stay on this device.',
    },
  },
  {
    id: 'data-clear',
    category: 'data',
    question: { zh: '如何清除全部数据？', en: 'How do I delete everything?' },
    answer: {
      zh: '「设置 → 数据管理 → 删除所有对话」会清除本机会话；清除浏览器站点数据会连同 Key、头像与设置一起删除，且无法恢复。',
      en: 'Settings → Data → Delete all chats clears local conversations. Clearing site data also removes the key, avatar and settings, with no recovery.',
    },
  },
  {
    id: 'data-share',
    category: 'data',
    question: { zh: '分享的内容包含什么？', en: 'What is included in a share?' },
    answer: {
      zh: '分享卡片只包含选中的消息文本与来源，不包含 API Key、系统提示或附件原件。',
      en: 'Share cards include only the selected message text and sources, not the API key, system prompt or original attachments.',
    },
  },
]

export const faqText = (locale: Locale, text: FaqText): string =>
  locale === 'zh-CN' ? text.zh : text.en
