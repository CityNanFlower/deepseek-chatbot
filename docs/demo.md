# deepseek-ai/chat-demo 源码分析 + 「满血版 App」改造点位清单

> 仓库：`deepseek-ai/chat-demo` @ `5d5dd75`（2026-11-13，v0.1.1，MIT），本地 clone 于 `/tmp/chat-demo`。
> 规模：`src` 155 个文件 / 19,151 行（ts+tsx+css）。下文路径相对 `src/`（另注明者除外），行号为该 commit 实际行号。

## 0. 一句话结论

纯静态 SPA：浏览器用自己的 API Key **直连** `api.deepseek.com`（Anthropic **Messages 兼容**协议 + DeepSeek 私有扩展），全程无后端；会话与附件在 IndexedDB、设置在 localStorage；语音是「点一下录音 → 整段上传 ASR」与「整段 TTS 流式播放」，**没有**实时通话；模型写死、无任何采样参数，设置里只有开关。

## 1. 技术栈与构建

| 项       | 事实                                                                               | 依据                                                         |
| -------- | ---------------------------------------------------------------------------------- | ------------------------------------------------------------ |
| 构建     | rspack 2.0.2 + `builtin:swc-loader` + lightningcss；TS 7.0.2；`pnpm dev` 端口 8090 | `package.json:37-46`、`../rspack.config.ts:8,14-17,52-75,89` |
| 框架     | React 18.3.1 + react-dom 18.3.1，无 react-router                                   | `package.json:33-34`；全仓无 router 依赖                     |
| 路由     | 无路由。单页按 `activeId` 切换：`null`→`Welcome`，有会话→`SessionView`             | `app/App.tsx:122-130`                                        |
| 状态     | zustand 4.4.7，9 个独立 store（9 处 `from 'zustand'`）+ 模块级侧状态               | 见下                                                         |
| 样式     | CSS Modules（`namedExports:false`）+ 手写 `.module.css.d.ts`                       | `../rspack.config.ts:54-58`                                  |
| 产物     | `publicPath:'auto'`、defer 脚本，**支持 file:// 直接打开**                         | `../rspack.config.ts:36,77-82`；`../README.zh-CN.md:28`      |
| API 地址 | 构建期注入 `__API_ORIGIN__`（默认 `https://api.deepseek.com`）                     | `../rspack.config.ts:28,83`；`services/api/client.ts:13`     |

**store 结构**

- `useChatStore`（`services/chat/store.ts:62-88`）：`ready/initError/importingHistory/sessions:SessionSummary[]/sessionCache/sessionLoadErrors/sessionSaveErrors/activeId/streaming:Record<id,AbortController>`。侧状态另放模块变量：`sessionAccess`、`unsavedSessions`、`pendingFiles`、`deletionTasks`、`streamFlushes`、`historyEpoch`（`store.ts:108-118`）——**改造时这些不属于 React 状态，容易漏**。
- `useSettings`（`services/settings.ts:90-99`）、`useUploads`（`services/attachments.ts:155`）、`useReadAloud`（`services/speech/readAloud.ts:21`）、`useDrafts`（内存草稿，`services/chat/drafts.ts:26-28`）、`useSettingsDialog`/`useSearchPanel`/mobileSiderState（`components/settings/settingsDialogState.ts` 等）。

**i18n**：自研字典，不做复数规则（复数=单独 key）。`TranslationKey = keyof typeof zh`，`{name}` 占位符替换，`useTranslate()` 订阅语言、`translate()` 供非组件调用（`i18n/index.ts:1-34`；`i18n/zh.ts` 172 行、`i18n/en.ts` 181 行）。

**主题**：`prefers-color-scheme` + 设置交集算出 light/dark，`applyTheme` 切 `body.classList` 与 `data-ds-dark-theme`，同步 `theme-color`（`app/theme.ts`）。无 UI 库、无 CSS-in-JS。

**移动端**：`matchMedia('not all and (min-width: 768px)')` 判窄屏；`useMobileViewport` 用 `visualViewport` 写 CSS 变量实现键盘避让；`usePreventPageScroll` 拦整页滚动（`app/viewport.ts`）。

## 2. API 层（核心）

**协议：Anthropic Messages 兼容**，不是 OpenAI Chat Completions。`POST ${API_ORIGIN}/anthropic/v1/messages`（`client.ts:15,144-158`）；鉴权 `x-api-key`，注释说明也可 `Authorization: Bearer`（`client.ts:85-90`）；带文件时追加 `anthropic-beta: files-api-2025-04-14`（`client.ts:17,133-138,152`）。

**请求体**（`CreateMessageRequest`，`api/types.ts:175-183`；组装于 `store.ts:999-1011`）：

| 字段           | 取值                                                          | 说明                                                                            |
| -------------- | ------------------------------------------------------------- | ------------------------------------------------------------------------------- | ----------------------- |
| `model`        | `'deepseek-flash'` 硬编码                                     | 类型里已有 `'deepseek-v4-pro'`（`types.ts:7`），运行时从不切换（`store.ts:36`） |
| `system`       | 常量「该助手为DeepSeek，由深度求索公司创造。」                | `store.ts:38`                                                                   |
| `thinking`     | `{type:'enabled'                                              | 'disabled'}`                                                                    | 无 effort / budget 字段 |
| `tools`        | `deepseek_read_url` 恒开；`deepseek_web_search` 由开关加      | `store.ts:49-57`                                                                |
| `safety_check` | 恒 `{level:'high'}`                                           | 所有请求都进「扩展模式」（`store.ts:42,1006`）                                  |
| `title`        | 会话无标题时才带 `{enabled:true}`                             | 手动改名会 `titleRequests.delete` 取消（`store.ts:60,964-966,1008,1024-1025`）  |
| 缺失           | **无** `temperature`/`top_p`/`max_tokens`/`frequency_penalty` | 全仓 grep 无（`types.ts:175-183` 确认）                                         |

**DeepSeek 扩展**

- `latest_reminder`：伪角色 `{role:'latest_reminder', content}`（`types.ts:157-161`），内容为 5 段拼接「日期,星期,地点,Web,语言」（`services/chat/latestReminder.ts:19-30`），只在内容变化时插入（`chat/reply.ts:312-318`），快照随每条 assistant 保存（`types.ts:84-85`）。
- 服务端工具块：`server_tool_use` / `web_search_tool_result` / `web_fetch_tool_result`，kind 分 `search|deep_search|read_link|image_search|deep_image_search`（`types.ts:29-119`）。历史**只回传 `read_link`** 的调用+结果（带 `signature` 供服务端解密还原网页），搜索结果与其他工具块不回传（`reply.ts:223-284`）。
- 标题：`message_delta.delta.title`（`types.ts:224-230`）→ 仅当会话标题为空时写入。
- 正文引用：`citations_delta` 累积到文本块（`reply.ts:109-111`），渲染为角标（`services/chat/view.ts:15-30`、`components/markdown/MarkdownAstRenderer.tsx:141`）。

**SSE 解析**：自写 WHATWG 解码器 `ServerSentEventDecoder`（`api/sse.ts:20-99`：CRLF/LF/CR 切行、`:` 注释忽略、多行 data 合并、`retry` 不处理）；`readServerSentEvents`（`sse.ts:105-136`）用 `TextDecoder(stream:true)` 保跨分片多字节，abort 时 `reader.cancel()`。上层循环在 `client.ts:163-186`：`message_stop` 结束、无 event 名的 `{error}` 帧按 `stream` 错、其余帧 `readMessageEvent` 白名单校验（`api/parseEvent.ts`）。**协议无 `[DONE]`**（`types.ts:212`）。流在 `message_stop` 前断 = `interrupted`（`client.ts:188`）。

**Files 上传流程**：`POST /anthropic/v1/files` multipart，`purpose` 必须排在 `file` 之前；图片不传 purpose，pdf/doc/docx/ppt/pptx 传 `rich_layout_recognition`，其余 `user_data`（`client.ts:101-123`；`attachments.ts:29-37`）。限额：单文件 64MB（user_data 32MB）、最多 50 个、并发 3（`attachments.ts:13-18`）；选中即入队上传，任务按附件 id 去重（`attachments.ts:101-206`）；发送前 `prepareFiles` 补 `serverId`（`store.ts:816-876`），成功后写回所有引用同一附件的消息（`store.ts:755-773`）。

**错误 / 重试 / 停止 / 继续**

- `ApiError` 五类 kind：`http|stream|network|interrupted|protocol`（`client.ts:19-43`）；`network` 明确注释含「跨域被拦截」（`client.ts:24-26,74-78`）。
- 分类：401 未授权 / 402 余额 / 413 过大 / 429 限流 / 5xx 繁忙，重试只对 network+429+5xx 有意义（`api/errors.ts:17-55`）。
- 自动重试**只针对附件 `file_id` 失效**：正则识别 400 文案 → 清本地 serverId → 退避（1s/2s）重传重发，上限 2 次（`store.ts:44-46,900-955,1051-1062`；`errors.ts:58-81`）。网络错误不自动重试，交给 UI 的「重试」。
- 停止：每会话一个 `AbortController`（`streaming` map），`stopReply`=abort（`store.ts:542`），中止后收尾为 `stopped`（`store.ts:1037-1040`）。
- 继续生成：不用 prefix 字段，而是把末尾 assistant 当 prefill 再发（`types.ts:156`；`reply.ts:329-341`）；可续写条件严格：`prefix && 无 refusal/tool_use/工具块/模板块 && (stopped || done+max_tokens)`（`reply.ts:172-191`）。
- 渲染节流：增量按 `requestAnimationFrame` 刷新，页面隐藏时同步 flush，`visibilitychange`/`pagehide` 落盘（`store.ts:970-975,1028-1032,228-254`）。

## 3. 语音

- **录音不用 MediaRecorder**：`getUserMedia`（单声道+回声消除+降噪）→ `AudioContext({sampleRate:16000})` 让浏览器重采样 → `ScriptProcessorNode(4096)` 收 Float32 帧（必须连到 destination 才有回调），中间串一个 `AnalyserNode(fftSize 512)` 供频谱（`services/speech/recorder.ts:23-98`）。
- **WAV 编码**：`encodeWav`（`recorder.ts:100-132`）手写 44 字节 RIFF 头，单声道 16-bit 16kHz；上限 120 秒（`recorder.ts:7-9`），超时回调由调用方停止。
- **ASR**：`POST /v1/tools/asr`，multipart 字段名 `file`、文件名 `recording.wav`，`Authorization: Bearer`，响应 `{text}`（`api/speech.ts:16-46`）。整段上传、整段返回，**无流式、无中间结果**。
- **TTS**：`POST /v1/tools/tts`，body `{text, voice_id, format:'pcm', filter_markdown:true}`，返回裸 PCM 24kHz 单声道 16-bit（`api/speech.ts:13-14,49-65`）。
- **播放**：`toggleReadAloud` 在点击事件里**同步**建 `AudioContext({sampleRate:24000})`（满足手势要求），边收边把每块 PCM 转 Float32 → `createBuffer` → 按 `nextTime` 顺序排程，首帧前垫 0.1s（`readAloud.ts:24,80-131`）。同一时间只读一条；`stopReadAloud` abort 并关 context（`readAloud.ts:26-44`）；切换会话、发送、停止生成都会调用它（`App.tsx:66` 等）。错误按 400/鉴权/余额/限流分别提示（`readAloud.ts:56-74`）。
- **语音输入交互**：**点击开始、再点结束**（非按住说话），转写中再点=取消（`components/chatInput/useVoiceInput.ts:28-131`）；非安全上下文直接禁用入口（`useVoiceInput.ts:14`）。
- **移动端频谱**：仅「录音中 && 窄屏」渲染（`ChatInput.tsx:198`）；`Spectrum.tsx` 把 100–4000Hz 按对数切段、最多 60 根柱，`getFloatFrequencyData` 取峰值、倍频程 4dB 补偿、快起慢落，每帧直接改 `transform` 不触发 React（`Spectrum.tsx:4-107,121-132`）。

## 4. 数据层

- **localStorage**：8 个键，全部 `chat-demo:` 前缀（详见 §5，`services/settings.ts:22-31`）；读写包 try/catch，存储不可用时退化为内存（`settings.ts:33-51`）。
- **IndexedDB**：库名 `chat-demo`，`DB_VERSION=11`（`services/chat/db.ts:5,57`）。五个 object store：`sessions`（整会话）、`sessionSummaries`（列表元数据 + `fileIds` 多值索引，用于删会话时判原件是否仍被引用）、`files`（附件原件 Blob，key=本地 id）、`sessionsStaging`/`filesStaging`（导入暂存，`db.ts:16-32`）。不迁移旧格式（`db.ts:58-71` 注释）。
- **消息分支树**：`Session.rootMessageId` + 每条消息 `parentId`/`selectedChildId`；`undefined` 的 rootMessageId 表示线性旧数据，`normalizeSession` 就地补成单分支（`chat/types.ts:29-33,108-117`；`chat/branches.ts:4-15`）。当前路径由 `getVisibleMessages` 沿 `selectedChildId` 走（`branches.ts:18-35`），新版本挂在同一 parent 下（`appendBranch`，`branches.ts:77-101`），切版本只改 parent 的 selectedChildId（`selectVersion`，`branches.ts:104-117`）。
- **消息内容**：assistant 的 `blocks` 原样存流式块（`thinking|text|server_tool_use|web_search_tool_result|web_fetch_tool_result`，`chat/types.ts:66`），并记 `model/thinking/search/latestReminder/prefix/status/stopReason/usage/error`（`types.ts:74-104`）。
- **草稿**：只在内存 Map，刷新即丢（`drafts.ts:26`）。
- **ZIP 导入导出**：`export_format_version: 3`（`history/format.ts:12`），固定条目顺序 `manifest.json` → `chat_sessions/{id}.json` → `chat_session_index.json` → `chat_sessions/{id}_files/{file_id}_{name}` 图片（`history/README.md:9-16`）；写入用 fflate `ZipPassThrough`（STORE 不压缩），仅 ZIP32、不支持 ZIP64/加密/分卷（`history/zipWriter.ts:3-13`、`README.md:61`）。导入校验逐字段（`history/schema.ts`），先写暂存再一个事务原子替换；失败保留原数据（`db.ts:206-245`；`store.ts:392-441`；`chat/backup.ts:46-51`）。归档**不含** API Key、设置、非图片附件原件、思考签名、用量明细（`history/README.md:49`）。

## 5. 设置项完整清单（当前只有这些）

| localStorage 键              | 字段              | 默认                      | UI 入口                                                                             |
| ---------------------------- | ----------------- | ------------------------- | ----------------------------------------------------------------------------------- |
| `chat-demo:api-key`          | `apiKey`          | null（首启强制填）        | 设置→数据管理（`settings/ApiKeyField.tsx`；`GET /models` 免费校验，`client.ts:93`） |
| `chat-demo:locale`           | `locale`          | 跟随 `navigator.language` | 设置→通用 语言（zh-CN/en-US）                                                       |
| `chat-demo:theme-preference` | `themePreference` | `system`                  | 设置→通用 主题（light/dark/system）                                                 |
| `chat-demo:location`         | `location`        | null                      | 设置→通用 位置（中文浏览器省市 / 其他地区）                                         |
| `chat-demo:tts-voice`        | `ttsVoice`        | `stella`                  | 设置→通用 朗读音色（stella/tide）                                                   |
| `chat-demo:thinking`         | `thinking`        | `false`                   | 输入框「深度思考」开关（`ChatInput.tsx:211`）                                       |
| `chat-demo:search`           | `search`          | `false`                   | 输入框「智能搜索」开关（`ChatInput.tsx:223`）                                       |
| `chat-demo:sider-collapsed`  | `siderCollapsed`  | `false`                   | 侧栏收起                                                                            |

设置弹窗其余项（非持久化）：导入历史、导出历史、删除所有会话（`components/settings/SettingsDialog.tsx:48-131`）。**没有**：模型选择、采样参数、系统提示词、温度、上下文长度、流式速度、代理地址、账号。

## 6. 改造点位表

| #   | 需求                    | 要改的文件 / 函数                                                                                                                                                                                                                                                                                                                  | 关键难点                                                                                                                                                                                                                                                                       | 量级                     |
| --- | ----------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------------ |
| 1   | 账号登录 + Key 托管     | 新增后端；前端改 `services/settings.ts`（apiKey 键废弃）、`settings/ApiKeyField.tsx`、`api/client.ts:85-90`（换成后端会话票据）、`App.tsx:70-74`（`ensureApiKey` 换成登录门）、`chat/db.ts`（多账号命名空间/库名后缀）                                                                                                             | demo 无后端（`README.zh-CN.md:5`），Key 存在 localStorage 且浏览器直连；托管必须自建转发层，前端改动是「去 Key 化」而非加页面。IndexedDB 按 origin 隔离，多账号要自己做库前缀与迁移                                                                                            | L                        |
| 2   | 语音通话（实时对话）    | `services/speech/recorder.ts`（改成可循环取帧 + VAD，现为 120s 一次性 WAV）、新增 VAD 模块、`api/speech.ts`（ASR 需支持分段/流式，现在是整段一次性）、`services/speech/readAloud.ts`（支持打断、按句排队）、`chat/store.ts`（对话轮次驱动）                                                                                        | 现有 ASR/TTS 都是整段接口，无中间结果（`speech.ts:16,48`）；要做真通话需服务端流式 ASR/低延迟 TTS（`未确认` 服务端是否提供）；回声消除与「边说边播」需自管播放队列与 barge-in                                                                                                  | L                        |
| 3   | 专家模式（v4-pro）      | `chat/store.ts:36`（MODEL 常量→设置项）、`api/types.ts:7`（已含 `deepseek-v4-pro`）、`settings.ts`（加 model/thinkingEffort）、`ChatInput.tsx:211`（effort 选择器）、`chat/reply.ts:22-32`（vision 降级：图片块改为剔除+提示）、`api/types.ts:175-183`（加字段）                                                                   | 请求里 **没有** effort 概念，只有 enabled/disabled（`types.ts:179`）；`deepseek-v4-pro` 是否支持图片/思考，demo 只用 flash（`store.ts:35` 注释），**未确认**，必须做成「按模型能力表降级」。附件/编辑/重生成都复用同一附件，模型切换后要按历史逐轮判定能否回传                 | M                        |
| 4   | 角色扮演 / 写作预设     | `chat/store.ts:38`（system 常量→会话级配置）、`types.ts`（Session 加 preset/角色卡/世界书）、`api/types.ts:175-183`（加 temperature 等，服务端是否接受 `未确认`）、`components/settings/SettingsDialog.tsx`（预设管理新分区）、`chat/db.ts`（DB_VERSION 升级 + 预设存储）、`chat/reply.ts`（开场白注入、world book 拼装进 system） | 分支树已支持多版本/重生成（`branches.ts`），可复用来做「多分支试写」，但**没有**任何采样参数与预设概念；改 DB schema 要写升级逻辑（现有代码明确不迁移旧格式，`db.ts:59`）；system 是全局常量，需变成「每会话快照」，否则改预设会污染历史                                       | L                        |
| 5   | OCR / 更强文件理解      | 入口：`services/uploadExts.ts`（白名单）、`attachments.ts:29-37`（purpose）、`chat/reply.ts:22-32`（image/document 块）、`components/files/FileCard.tsx`                                                                                                                                                                           | 图片一律走 Files `purpose` 不解析，纯视觉输入，**无 OCR 调用**；且 `types.ts:130` 注释明确「扩展模式不支持 `document`，返回 400」，而 `store.ts` 恒开扩展模式——非图片文档路径实际大概率不可用（**源码注释依据，未实测**）。要做 OCR 必须引入服务端识别或本地引擎，前端只是入口 | M（前端）/ L（含服务端） |
| 6   | 网页搜索开关 + 来源展示 | 已具备：`store.ts:49-57`（tools 组装）、`ChatInput.tsx:223`（开关）、`services/chat/view.ts:15-30`（sources 归一）、`components/search/{CitationLink,SearchPanel,SourceCard}.tsx`                                                                                                                                                  | 只剩体验增强：开关未区分「普通搜索/边想边搜/图搜」（kind 已区分，`types.ts:30-36`）、来源面板无引用定位/去重策略调整、`safety_check` 恒 high 不可关                                                                                                                            | S                        |
| 7   | 长上下文管理（1M）      | `chat/reply.ts:287-343`（`getContextRounds`/`toRequestMessages` 全量回传，无裁剪）、新增摘要/检索模块、`chat/store.ts:992`（组请求处）、`chat/db.ts`（存摘要向量/索引）                                                                                                                                                            | 现在**零上下文管理**：全量历史 + 附件 serverId 每次全带，无 token 计数（全仓无 tiktoken/预算代码）；引用块必须成对保留（`isUsableReply` 规则），裁剪时要保证 user/assistant 配对与 `latest_reminder` 位置合法；摘要还会改变「继续生成」的 prefill 合法性（`reply.ts:329-341`） | L                        |

## 7. 静态架构的硬限制

1. **CORS 决定生死**：请求由浏览器直接 `fetch` 到 `api.deepseek.com`，服务端必须放行浏览器 origin、`x-api-key`、`anthropic-beta` 头；否则只报 `network`（`client.ts:74-78` 注释「跨域被拦截」）。自建网关时反而不受此限——这正是必须加后端的第一个理由。
2. **Key 必然暴露**：Key 明文存 localStorage（`settings.ts:10,91`），任何 XSS/浏览器扩展/设备共用户都能取走；无法吊销单个设备，只能换 Key。
3. **无法安全做账号体系**：没有会话校验、没有服务端信任边界，登录只能做成纯前端「假登录」，权限、配额、审计都落不了地；IndexedDB 按 origin 隔离，换域名等于丢历史。
4. **无法做服务端代理/密钥轮换/限流**：仓库内无任何 server 代码，只有 rspack 的 `createConfig({devServer})` 可选开发代理（`../rspack.config.ts:19-30`），默认不启用；部署是 GitHub Pages 静态站（`../.github/workflows/pages.yml`）。
5. **产品化必须补的一层**：`BFF/网关`（托管 Key、签发会话、转发 Messages/Files/ASR/TTS、SSE 透传）+ `鉴权与配额` + `对象存储`（附件从 Files API 迁到自有存储，才能做 OCR/检索/多端同步）+ `元数据库`（会话云端化，替换 IndexedDB 单一真源）。前端只需把 `__API_ORIGIN__` 指向网关并去掉 Key 表单，协议可完全沿用。

## 8. 可直接复用的资产

- SSE 解码器与事件白名单（`api/sse.ts`、`parseEvent.ts`）——不依赖任何框架，可整段搬到 RN/Flutter WebView 之外的服务端语言重写参考。
- 分支树 + 版本切换（`chat/branches.ts`）、导入暂存 + 原子替换（`db.ts:206-245`、`store.ts:392-441`）——多分支写作/预设试写的现成骨架。
- 录音→WAV→ASR 全链路（`recorder.ts` + `speech.ts`）与 PCM 顺序排程播放（`readAloud.ts:97-136`）——做语音通话的起点，缺的是 VAD 与服务端流式接口。
- 「请求快照 / latest_reminder / 只回传 read_link」这套上下文卫生规则（`reply.ts`），是对话产品里最容易做错的部分。

## 9. 未确认事项

- 服务端是否支持 thinking effort / 采样参数（temperature 等）——demo 未使用，`types.ts:175-183` 无此字段。
- `deepseek-v4-pro` 的能力矩阵（图片、思考、工具）——`store.ts:35` 注释只说明 flash 支持思考与图片。
- 扩展模式下 `document` 块是否真返回 400——仅 `types.ts:130` 注释，未实测。
- ASR/TTS 是否有流式或 WebSocket 版本——`api/speech.ts:1-8` 只写了两个整段 HTTP 接口。

## 10. 记忆与缓存：源码里到底有什么

**结论先行**：没有任何「模型侧记忆」设计——没有摘要、没有压缩、没有检索、没有 token 预算；只有一种做法：把当前分支的历史**全量重发**。仓库里所有带 cache 字样的东西都是客户端实现细节。

### 10.1 逐条核实

| #   | 初步发现                                              | 核实结果                                                                                                                                                                                                                                                                                                                                                                                                                                                                    | 依据                                                                                                                             |
| --- | ----------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------- |
| 1   | 无记忆/摘要，全量重发                                 | **成立**，函数名需纠正为 `toRequestMessages`（不是 `toMessages`）。`getContextRounds` 只做「提问+可用回答」配对，`toRequestMessages` 把配对逐轮转成 `messages` 后原样返回，无上限、无摘要                                                                                                                                                                                                                                                                                   | `chat/reply.ts:287-297`、`303-343`；配对规则 `isUsableReply` `reply.ts:197-202`                                                  |
| 2   | 无 token 计数/预算                                    | **成立**。`package.json` 依赖里无任何 tokenizer；全仓无 `tiktoken`/预算/截断代码；唯一的 token 算术在导出时把四个字段相加                                                                                                                                                                                                                                                                                                                                                   | `package.json:15-36`；`history/toArchive.ts:201-208`                                                                             |
| 3   | sessionCache / IndexedDB / cacheKey 都不是模型缓存    | **成立**。①`sessionCache` 是内存 LRU，上限 5，current/streaming/未落盘的不淘汰；②IndexedDB 是本地持久化；③`cacheKey` 只是 React `key`，用于让渲染器重建（真正的节流在 `useThrottleMarkdownRender`，按上次渲染耗时 ×2 限速）                                                                                                                                                                                                                                                 | `chat/store.ts:40,69,122-148`；`chat/db.ts:5,57`；`markdown/Markdown.tsx:17,24,37`；`markdown/useThrottleMarkdownRender.ts:8-42` |
| 4   | usage 记录四类 token、导出算 accumulated、UI 是否展示 | **记录成立，展示不成立**：`MessageUsage` 含 `input_tokens`/`cache_creation_input_tokens`/`cache_read_input_tokens`/`output_tokens`，由 `applyEvent` 写入（续写会覆盖为最新一轮）；导出时 `contextTokens` 四项相加写成 `accumulated_token_usage`（user 记 0）。**UI 完全不渲染 usage**（`components/` 全目录搜 usage/token 只命中 Modal 里的同名局部变量）；导入端也不读回（`toLocal.ts` 无引用，`history/README.md:49` 明说用量明细不保留）。即：**缓存命中率对用户不可见** | `api/types.ts:191-200`；`reply.ts:82,132`；`toArchive.ts:201-208,252`；`history/schema.ts:217`                                   |
| 5   | latest_reminder 变化才插入                            | **成立**，且快照存在每条 assistant 上、历史位置不变：旧轮次的 reminder 原地保留，新 reminder 只追加在尾部 → 前缀在会话内字节稳定，对前缀缓存友好；破坏点仅「跨天/换语言/换地点」时在尾部插一行，一天最多一次                                                                                                                                                                                                                                                                | `reply.ts:312-318`；`types.ts:84-85`；`chat/latestReminder.ts:19-30`                                                             |

**`safety_check` 恒 high / `title` 动态开关对缓存的影响**：两者都是**请求级顶层字段**，不属于 `messages`，客户端构造的消息前缀与它们无关（`store.ts:42,1006-1008`）；`title` 只在会话无标题时打开（`store.ts:964-966,1008`），标题落库后不再携带。**服务端缓存键是否包含这两个字段，源码不可见 → 未确认**。客户端这侧真正会改动前缀的只有：`latest_reminder` 的每日变更、`tools` 随搜索开关增减（`store.ts:49-57`）、以及编辑/重生成导致的分支切换；`system` 是常量（`store.ts:38`），历史思考块被丢弃（`reply.ts:244,261-264`）、citations 被剥离（`reply.ts:248-259`），这些都是**稳定前缀**的做法。

### 10.2 主控没列、但和缓存/记忆直接相关的四处

1. **附件 `file_id` 复用 = 服务端文件缓存**：`serverId` 挂在附件上，跨消息、编辑、重生成复用；只有服务端判失效才重传（重传会换 `file_id` → 该轮前缀里的 block 改变，缓存必失效）。这是全仓唯一「跨请求复用」的机制。`store.ts:755-773,779-792,900-938`
2. **标题生成不额外发请求**：靠 `title:{enabled:true}` 在同一条流里顺带返回（`store.ts:1008,1015-1026`），且只在无标题时开；但**标题一旦生成就不再重算**，手动改名后也不会重新触发（`store.ts:459-466` 里 `titleRequests.delete`）。
3. **导入导出的 token 字段只写不读**：`accumulated_token_usage` 导出时现算（`toArchive.ts:252`），`FileEntry.token_usage` 导出恒为 null（`toArchive.ts:33`），`schema.ts:93,217` 只做校验，`toLocal.ts` 不消费 → 导入即丢，1M 改造得自己重建计数。
4. **没有任何「记忆」落点**：无用户画像/偏好表、无跨会话记忆、无 embedding/向量库；`Session` 结构里也没有 summary/memory 字段（`types.ts:108-117`）。DB `upgrade` 明确不迁移旧数据（`db.ts:58-71`），加记忆字段要自己写迁移，并同步改 ZIP 归档格式（`history/format.ts:12` 版本号）。

### 10.3 直接上 1M 上下文会怎样

**能跑，但只适合小规模；越用越贵、越用越慢、越用越卡，且没有自救机制。**

- **成本**：每轮全量重发（`reply.ts:303-343` 无上限），input_tokens 随轮次线性增长 → 总成本按轮次平方增长；唯一缓解是服务端前缀缓存（`cache_read_input_tokens` 存在即证明缓存生效，`types.ts:195`），但客户端不展示、不预热、不利用。
- **延迟**：请求体只增不减，首字延迟随上下文线性上升；没有「超长就先裁剪再发」的降级路径。
- **质量**：1M 内不会遗忘，但也没有压缩，等于把整段对话当工作记忆；**超限时没有专门处理**——服务端错误按状态码归类，非 401/402/413/429/5xx 一律 `other`（`errors.ts:17-34`），`CONTEXT_LENGTH_EXCEEDED` 只存在于导入格式枚举（`history/format.ts:48`、`schema.ts:212`），运行时完全没接。
- **性能（最先炸的一环）**：每帧流式增量都 `updateSession` 全量 `map` 一遍消息（`store.ts:150-180`），每次收尾 `saveSession` 把整条会话（含全部块）整体 `put` 进 IndexedDB（`db.ts:84-102`）→ 长会话写放大明显，掉帧与落盘变慢。
- **缺的四块**：①token 估算与预算（无 tokenizer）；②裁剪策略（保留最近 N 轮 + 钉住 system/reminder，必须保持 user/assistant 成对，否则 `isUsableReply` 规则失效）；③摘要压缩（存 `Session` 新字段 + DB 迁移 + 归档格式升版）；④长历史检索（关键词/embedding 召回替代全量重发）。另加一条工程债：⑤usage/缓存命中可视化 + 增量存消息（而非整会话）以修写放大。
