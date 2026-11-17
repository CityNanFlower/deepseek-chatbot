# DeepSeek API 事实清单（供「复刻满血版 App」方案用）

- 核对时间：2026-11-16（Asia/Shanghai）。方法：抓官方文档站 Markdown 原文（页面 URL + `.md`）与 `/models` 响应示例，与 `/tmp/ds` 昨日文本逐条比对，冲突以在线文档为准。
- 标记：**[明确]** 文档直述；**[示例]** 出自官方示例/示例响应；**[推断]** 文档未直述，落地前需实测。
- 来源均为 `https://api-docs.deepseek.com` 下页面，已去掉 `https://` 前缀以省版面：即下文 `api-docs.deepseek.com/...` 均补 `https://` 即可访问。

## 1 模型

| 项                       | deepseek-flash                             | deepseek-v4-pro                      |
| ------------------------ | ------------------------------------------ | ------------------------------------ |
| 模型版本                 | DeepSeek-V4.1-Flash-1017                   | DeepSeek-V4-Pro-0813                 |
| 上下文窗口               | 1,048,576 tokens（1M）                     | 1,048,576 tokens（1M）               |
| 最大输出                 | 393,216 tokens（384K）                     | 393,216 tokens（384K）               |
| 输入模态                 | text + image                               | text（Vision 明确「Not supported」） |
| 思考模式                 | 非思考/思考双模，默认思考                  | 同左                                 |
| effort 档位              | low / high / max，默认 high；`none` 关思考 | 同左                                 |
| 并发限制（账户级）       | 2500                                       | 500                                  |
| 1M 输入（缓存命中）峰/谷 | $0.006 / $0.003                            | $0.044 / $0.022                      |
| 1M 输入（未命中）峰/谷   | $0.30 / $0.15                              | $1.32 / $0.66                        |
| 1M 输出 峰/谷            | $1.20 / $0.60                              | $3.96 / $1.98                        |

- 上下文/输出/模态/effort 取自 `GET /models` 响应示例：`context_window: 1048576`、`max_output_tokens: 393216`、`input_modalities` 分别为 `["text","image"]` / `["text"]`、`effort.supported_levels: ["low","high","max"]`、`default_level: "high"`。**[示例]** 来源：api-docs.deepseek.com/api/list-models
- 价格表同时给出「CONTEXT LENGTH 1M / MAX OUTPUT 384K」与并发 2500 / 500。**[明确]**
  来源：api-docs.deepseek.com/quick_start/pricing
- 峰谷口径：谷价 = 峰价一半；峰时为 UTC 01:00–04:00 与 06:00–10:00，周一至周五，中国法定节假日除外（换算北京时间即 09:00–12:00、14:00–18:00 的工作日）；其余时间（含周末与节假日全天）为谷时。**[明确]**（时区换算为**[推断]**）
  来源：api-docs.deepseek.com/quick_start/pricing
- 旧名 `deepseek-v4-flash`、`deepseek-v4-flash-vision-exp` 仍被接受，但模型已退役，请求落到 V4.1-Flash-1017 并按 Flash 计费。**[明确]**
  来源：api-docs.deepseek.com/quick_start/pricing
- 同账号所有 API Key 共用并发额度；超限返回 HTTP 429。**[明确]**
  来源：api-docs.deepseek.com/quick_start/rate_limit

## 2 内置能力参数（Chat Completions / Responses / Messages）

三协议端点：`POST /chat/completions`、`POST /responses`、`POST /anthropic/v1/messages`（Anthropic 格式，`x-api-key`）。**[明确]** 来源：api-docs.deepseek.com/guides/build_a_chatbot

### 2.1 联网工具

- 声明方式：`tools: [{"type":"deepseek_web_search"},{"type":"deepseek_read_url"}]`；Chat Completions 与 Responses 用此形，Messages 还需 `name` 字段（`{"type":"deepseek_web_search","name":"deepseek_web_search"}`）。**[示例]**
- 工具侧文档写明「Use the `deepseek-flash` model」；`deepseek-v4-pro` 上的行为未记载。**[明确]** + **[推断：pro 不要接 web tools]**
  来源：api-docs.deepseek.com/guides/web_tools
- 例外：Responses API 的 OpenAI 原生 `web_search` 工具**只支持 deepseek-v4-pro**，在 flash 上被忽略；两者不能同时声明（400）。**[明确]**
  来源：api-docs.deepseek.com/guides/responses_api
- 搜索语义：thinking 关闭 → 普通网页/图片搜索并带引用；thinking 开启 → 深度思考搜索，多步 `search` / `open_page` / `find_in_page`，一次响应最多约 20 次工具调用。**[明确]**
- URL 阅读：只看**最后一条 user 消息**里的链接，重复算一个，最多取前 10 个不同 URL，由模型决定读哪些；页面正文不进结果块，加密在 `signature` 里，下一轮原样回传才能继续用。**[明确]**
- 引用形态：Messages 在 text block 的 `citations`；Chat Completions 无内联角标，改为 `message.annotations` 的 `url_citation`（`start_index`/`end_index` 按 Unicode 码点计）。**[明确]**
- 限制：`tool_choice` 不能点名 web tool（400）；`tool_choice:"none"` 关掉全部含 URL 阅读；声明 web tools 时 `web_search_options`、自定义 `response_format`、`logprobs` 会 400；`tool_choice:"required"` 被当作 `auto`；声明了 web tools / `safety_check:high` / `title` 时 `temperature`、`top_p`、`stop`、`seed`、`n` 等被服务端忽略。**[明确]**
- `max_tokens`（Responses 为 `max_output_tokens`）限制的是**每一步推理的输出**，不是整轮总输出——多步搜索会各步单独受限。**[明确]**
  来源：api-docs.deepseek.com/guides/build_a_chatbot

### 2.2 安全审核

- `safety_check: {"level":"high"}` 开基础风控（`low` 等于不传）；三协议都支持；`level` 非法 → 400。**[明确]**
- 输入+输出都审：输入不过 → `400 Content Exists Risk`；输出不过 → Messages `stop_reason:"refusal"`、Responses `status:"incomplete"` + `incomplete_details.reason:"content_filter"`、Chat Completions `finish_reason:"content_filter"`（content 为空串、annotations 省略、server_tool_calls 保留但清空思考）。**[明确]**
- `safety_tokens`：审核消耗的 token **已计入** `completion_tokens`，另在 `completion_tokens_details.safety_tokens` 单独报出；输入被拒返回 400 时输入 token 仍按**缓存命中价**计费；拒绝前已消费的 token 照常计费。**[明确]**
- 图片被拦时在 `refusal` 字段列出被拦图片路径（如 `messages.1.content.0`）；流式中 `title`/`annotations`/`server_tool_calls`/`refusal` 只在最后一块出现一次。**[明确]**
  来源：api-docs.deepseek.com/guides/safety

### 2.3 文件输入

| 协议             | 引用方式                                                                                                                            |
| ---------------- | ----------------------------------------------------------------------------------------------------------------------------------- |
| Chat Completions | 内容块 `{"type":"file","file_id":"file-api-..."}`；或 `{"type":"file","file_data":"data:image/jpeg;base64,...","filename":"x.jpg"}` |
| Responses        | `{"type":"input_file","file_id":"..."}`；图片用 `input_image`                                                                       |
| Messages         | `{"type":"document","source":{"type":"file","file_id":"..."}}`，且必须带 header `anthropic-beta: files-api-2025-04-14`              |

- `file_id` 与 `file_data` 互斥，两者都不传或都传均 400；`filename` 只能配 `file_data`。**[明确]**
- 一个请求最多引用 **20 个文档**、解析文本合计 **≤8 MiB**（重复引用同一 `file_id` 分别计数），超限 400；多轮里已解析文档全文一直占上下文，超上下文直接 400，**不静默截断**。**[明确]**
- 图片可出现在 user/system/tool 消息，出现在 assistant 消息 400。**[明确]**
  来源：api-docs.deepseek.com/guides/document_parsing、api-docs.deepseek.com/api/create-chat-completion、api-docs.deepseek.com/guides/vision

### 2.4 思考模式

- 默认开启，默认 effort `high`。`thinking.type`（enabled/disabled）存在时**优先于** `reasoning_effort` 决定开关。**[明确]**
- `reasoning_effort`: `none` 关；`low`/`high`/`max` 开；兼容映射 minimal→low、medium/xhigh→high、ultra→max。**[明确]**
- 思考下 `temperature` 无效（不报错）；`top_p`：flash 仅思考模式生效且下限 0.95（低于按 0.95），非思考固定 1.0；pro 思考模式忽略（启用工具调用时固定 0.95，否则 1.0），非思考才生效。**[明确]**
- **带 `tools` 的请求必须把历史 `reasoning_content` 原样回传**，否则 400；不带 `tools` 的请求回传也会被忽略、不进上下文。**[明确]**
  来源：api-docs.deepseek.com/guides/thinking_mode

### 2.5 流式事件

- Chat Completions：SSE，data-only chunk，`data: [DONE]` 结束；增量在 `delta.reasoning_content` / `delta.content`；工具进度在 choice 扩展字段 `server_tool_event`（`step_reasoning_done` / `call_started` / `call_completed`，一块最多一个事件）；完整的 `server_tool_calls`、`annotations`、`title`、`usage` 只在**最后一块**一次性给出；`stream_options.include_usage` 只影响中间块是否带 `usage:null`。**[明确]**
- Responses：语义事件 `response.created` / `in_progress` / `output_item.*` / `reasoning_text.delta` / `output_text.delta` / `function_call_arguments.delta` / `response.web_search_call.*`（仅 v4-pro）/ `response.completed|incomplete|failed`；**没有 `[DONE]`**，usage 只出现在终止事件。**[明确]**
- 生成中途失败时 HTTP 已是 200：Messages 以 `error` 事件收尾，Chat Completions 最后一块带 `error` 且无 `[DONE]`，Responses 以 `response.failed` 收尾；已发生的推理/搜索/抓取照常计费。**[明确]**
- 空闲保活：非流式持续回空行，流式回 `: keep-alive`；10 分钟未开始推理服务端断连。**[明确]**
  来源：api-docs.deepseek.com/guides/web_tools、api-docs.deepseek.com/guides/responses_api、api-docs.deepseek.com/quick_start/rate_limit

### 2.6 latest_reminder（日期/位置/平台/语言）

- `{"role":"latest_reminder","content":"2026-11-11,Wednesday,Singapore,Web,English"}`，格式 `<date>,<weekday>,<location>,<platform>,<language>`；`platform` 取 `App` 或 `Web`，`location` 可空可含逗号，`language` 必须是文档列出的语言名（中文写 `中文`）。**[明确]**
- 必须**紧跟**它所描述的 user 消息，否则 400；不能夹在 tool_use 与 tool_result 之间；**Responses API 不接受**此 role。**[明确]**
- 历史轮次的 marker 可以省略（不报错），但会降低上下文缓存命中；其中链接不会被读取，也不影响模型是否搜索。**[明确]**
  来源：api-docs.deepseek.com/guides/latest_reminder

### 2.7 会话标题

- `title:{"enabled":true}`，随答案一起生成，无需额外请求；流式在 `delta.title`（最后一块），非流式在 `message.title`；答案结束后最多再等 5 秒；**不计费**；建议只在该会话第一轮开启。**[明确]**
  来源：api-docs.deepseek.com/guides/conversation_title

## 3 Files API / 文件解析 / Vision

### 3.1 Files API

| 操作 | 端点                       | 关键参数                                                                                                     |
| ---- | -------------------------- | ------------------------------------------------------------------------------------------------------------ |
| 上传 | `POST /files`（multipart） | `purpose` 必填且**必须排在 `file` 之前**；可选 `expires_after[anchor]=created_at` + `expires_after[seconds]` |
| 列   | `GET /files`               | `after`（游标）、`limit` 1–1000、`order` asc/desc、`purpose` 过滤                                            |
| 详情 | `GET /files/{file_id}`     | —                                                                                                            |
| 删   | `DELETE /files/{file_id}`  | 返回 `{"id":...,"deleted":true}`                                                                             |

来源：api-docs.deepseek.com/api/create-file、api-docs.deepseek.com/api/list-files、api-docs.deepseek.com/api/delete-file

- `purpose` 三种：`user_data`（图片 / 纯文本 / 表格 / 电子书，可当图片引用）、`text_recognition`（只取文字，图丢弃）、`rich_layout_recognition`（文字 + 自动裁出的图，按原位置给模型）。**[明确]**
- 大小：图片 64 MiB；PDF/Word/PPT 100 MiB；纯文本/表格/ebook 32 MiB。上传时限：文档类 120 s，其它 10 min。**[明确]**
- 存储配额：单用户 25 GiB / 10,000 个文件；文件名 ≤512 字节；保留期默认永久，可设 1 小时–30 天（`expires_at` 只在设了过期时返回）。**[明确]**
- 文档上传即解析，返回 `file_id` 时已解析完毕；原文与解析结果**都不可下载**；客户端断开后解析继续跑，成功则照常存储并计费；失败不存储不计费。**[明确]**
- Anthropic 兼容版：`/anthropic/v1/files`，字段差异为 `after_id`/`before_id`、`size_bytes`、`type`、RFC3339 `created_at`，必须带 `anthropic-beta: files-api-2025-04-14`。**[明确]**
  来源：api-docs.deepseek.com/guides/files_api

### 3.2 document_parsing

- 支持格式：PDF、Word（DOC/DOCX）、PowerPoint（PPT/PPTX），以及 PNG/JPEG/WebP/GIF/BMP/TIFF 图片；按文件实际内容判类型。**[明确]**
- 硬限制：文件 ≤100 MiB（超 413）、≤1000 页、上传 120 s 内完成、提交后 120 s 内解析完（否则 504）、账户内同时进行 15 个文档上传（与 OCR 分开计数）。**[明确]**
- 计费：上传时按**成功解析的页数**计，$0.225 / 1000 页；聊天里引用不再收解析费，只按输入 token 计。**[明确]**
- 返回结构（上传响应，即 file object）：`id`、`object:"file"`、`bytes`、`created_at`、`filename`、`purpose`、可选 `expires_at`。**[示例]**
  来源：api-docs.deepseek.com/guides/document_parsing

### 3.3 Vision

- 仅 `deepseek-flash`；JPEG/PNG/GIF/WebP，按内容判型。**[明确]**
- 三种传图：base64 data URL（计入 48 MiB 请求体上限）、公开 http(s) 链接（≤8192 字符、图片 ≤32 MiB、60 s 内下载完）、Files API `file_id`（单图可到 64 MiB）。**[明确]**
- 上限：单请求最多 600 张；请求内图片总量 64 MiB（含 `file_id` 图可到 200 MiB）；单边 ≤8192 px，请求里 ≥15 张图时降到 4096 px。**[明确]**
- token 计算：小于约 544×544 总像素的图等比放大；更大的图等比缩到约 1300×1300 的总像素；因此**每张图上限 1024 token**（2000² 与 5000² 同价），多图各自独立计算，无多图特别规则。`detail:low` 先降到 512×512。**[明确]**
  来源：api-docs.deepseek.com/guides/vision、api-docs.deepseek.com/quick_start/token_usage

## 4 独立 API

### 4.1 Search

- `POST /v1/tools/search`，JSON + Bearer。**[明确]**
- 必填 `query`（1–128 Unicode 字符，不能全空白）；可选 `count`（1–50，默认 10）、`ori_question`（1–128）、`localization`（IP）、`need_content`（默认 false，此时 `content` 恒为空串）；未知字段忽略。**[明确]**
- 返回 `{"results":[...]}`，每项：`rerank_score`(0–3，≥1.5 为高质量)、`title`、`url`、`snippet`(100–200 字)、`summary`(600–800 字)、`content`、`site_name`、`site_icon`、`date`(RFC3339/UTC)、`authority`(0–4，-1 未知，≥3 权威)。**[明确]**
- 查询运算符：`site:`、`-site:`、`-词`、`-"短语"`、`"短语"`、`lang:zh,en`、`after:`、`before:`。**[明确]**
- 硬限制：账户级 **QPS 100**；**不支持图片搜索**（只有 web tools 支持）；按**成功请求**计费，空结果不计费，`count` 不影响单价。**[明确]**
  来源：api-docs.deepseek.com/api/search、api-docs.deepseek.com/guides/search

### 4.2 Fetch

- `POST /v1/tools/fetch`，必填 `url`（≤8192 字符、http(s)、含 host、不得带账号密码）。**[明确]**
- 返回 `{"title":..., "content":...}`，content 为 Markdown；受目标站点可达性与访问策略影响。**[明确]**
- 硬限制：账户级 **QPS 25**，另有**按域名**的 QPS 限制；403 表示被安全策略拒绝、404 表示取不到可用内容；按成功请求计费。**[明确]** 来源：api-docs.deepseek.com/api/fetch、api-docs.deepseek.com/guides/search

### 4.3 OCR

- `POST /v1/tools/ocr`，multipart，**只有两个字段**：`file`（带文件名）与 `purpose`，多传任何字段 400。**[明确]**
- `purpose`：`text_recognition`（Word/PPT 无图时直接抽文字）、`rich_layout_recognition`（一律逐页识别）。**[明确]**
- 支持 PDF、DOC/DOCX、PPT/PPTX，及 PNG/JPEG/WebP/GIF/BMP/TIFF。**[明确]**
- 硬限制：≤100 MiB、≤1000 页、上传 120 s 内完成且中途停顿 ≤30 s、从上传开始总时长 180 s；账户内并发 **15** 个识别（与文档上传分开计）。**[明确]**
- 返回：整包 JSON `{id, object:"ocr.result", created, purpose, page_count, pages:[{index,text,finish_reason}], usage}`；逐页识别文本保留 `<｜ref｜>…<｜/ref｜><｜box｜>[[x1,y1,x2,y2]]<｜/box｜>` 坐标（按页宽高归一化到 0–1000）；`usage` 仅供参考**不用于计费**；识别中途失败仍返回 200，但 body 是 error 对象（需自行判断）。**[明确]**
- 计费：按成功页数 $0.225 / 1000 页；失败/超时不计费；**断开连接不取消**，跑完仍计费。**[明确]** 来源：api-docs.deepseek.com/api/ocr、api-docs.deepseek.com/guides/ocr

### 4.4 ASR（非流式）

- `POST /v1/tools/asr`，multipart，唯一必填字段 `file`。**[明确]**
- 格式：16-bit PCM WAV 或 Ogg Opus（按内容判型）；WAV 支持 8000/16000/22050/24000/32000/44100/48000 Hz；单声道或双声道（**双声道只识别左声道**）。**[明确]**
- 硬限制：**≤8 MiB**、**≤120 秒**、上传须在 **10 分钟**内完成；无 language 参数，自动识别 21 种语言（含中文、粤语、英日韩德法西葡意俄阿印地印尼越泰土马来菲波匈）。**[明确]**
- 返回：`{request_id, text, duration_ms}`。错误：400 格式/缺字段、408 上传超时、413 超 8 MiB、429 并发过多、503 忙、504 识别超时。**[明确]**
- 并发：账户内同时 **50** 个请求，超出 429。计费：按音频时长**按秒**计（不足 1 秒按 1 秒），$0.116/小时（限时 5 折 $0.058）。**[明确]** 来源：api-docs.deepseek.com/api/asr、api-docs.deepseek.com/guides/asr

### 4.5 TTS

- 两种模式：`POST /v1/tools/tts`（整段文本 → 流式音频响应体）、`wss://api.deepseek.com/v1/tools/tts`（文本分块上行 → 音频帧下行）。**[明确]**
- `voice_id`：`stella`（女声，默认）、`tide`（男声），仅此两个；无 language 参数（按文本自动识别，支持中/粤/英/日/韩/马来/阿/印尼/泰/越）。**[明确]**
- 格式：`format=wav`（默认，`audio/wav`）或 `pcm`（裸 16-bit signed 单声道 **24 kHz**，`Content-Type: audio/pcm`）；WS 的 `format` 默认 `pcm`，另可选 `opus`（无容器裸 Opus 包，不能直接存 Ogg）。**[明确]**
- `filter_markdown`：默认 `true`，朗读前去掉 Markdown 标记。**[明确]**
- 硬限制：`text` 非空、≤**10,000 billed 字符**、请求体 ≤64 KiB；单请求最多 **30 分钟**音频；账户内并发 **50** 个请求；不支持变速、不支持断点续传；合成中途失败响应会被截断，需当作失败处理。**[明确]**
- WS 协议：query 可带 `voice_id`/`format`/`filter_markdown`；鉴权二选一（`Authorization: Bearer`，或子协议 `Sec-WebSocket-Protocol: tts, bearer.<KEY>`）；上行 `{"event":"text","text":"..."}`，最后发 `{"event":"finish_text"}`；下行音频为二进制帧；结束为文本帧 `{"event":"finish","code":"success|invalid_input|content_filter|input_timeout|service_error","message":"..."}`；**60 秒无文本即断**；单会话 ≤30 分钟、文本 ≤10,000 billed 字符且 ≤64 KiB；服务端每 **25 秒**发 ping。**[明确]**
- 计费：按 10,000 字符 $0.45（限时 $0.225）；中文一个字按 **2 个字符**计，其他字符（字母/数字/空格）各按 1 计。**[明确]**
- **首包延迟：文档没有任何数值**（本次抓取的官方文档里没有 latency/首包/TTFB 等字样）。**[明确：未记载]** → 语音通话要自己实测；可用 WS 边生成边送文本以尽早出第一帧。**[推断]** 来源：api-docs.deepseek.com/api/tts、api-docs.deepseek.com/guides/tts

## 5 是否存在流式 ASR / realtime 语音通话

**结论：都没有。** **[明确]**

- ASR 文档原文：「The whole audio file is sent in one request and the complete transcript is returned. **Streaming recognition is not supported.**」——整段上传、一次性返回，无中间结果、无增量回调。来源：api-docs.deepseek.com/guides/asr
- TTS 虽有 WebSocket，但方向是**上行文本、下行音频**，不接收麦克风音频，不是 realtime 会话；协议里也没有 VAD、打断、双向音频事件。来源：api-docs.deepseek.com/guides/tts
- 本次抓取的官方文档（39 篇 Markdown，覆盖 API 参考与指南）里没有 `realtime` / 双向音频 / 语音会话类端点，`/v1/tools/*` 只有 search、fetch、ocr、asr、tts 五个。**[明确：以文档覆盖面为准]**

**做语音通话只能自建**（**[推断]**，基于上述限制）：

1. 客户端做 VAD/断句，把每段音频**整段**上传 ASR：单段 ≤120 s、≤8 MiB、16-bit PCM WAV 或 Ogg Opus，等整段返回后才拿到文字 → 端到端至少「说完 + 上传 + 识别」两段延迟。
2. 模型回复用 TTS WS 边生成边送文本，拿到 PCM 24 kHz 单声道即可直接推流播放；但**首包延迟未知**，且 60 s 无文本、30 min 会话上限、10,000 字符/会话上限会限制长对话，需要按句/按段重连。
3. 无法真正「边说边出字」，也无法被用户语音打断（打断只能客户端丢弃本地音频 + 取消请求）。**[推断]**

## 6 限流、计量、缓存、超上下文、max_tokens

### 6.1 限制汇总

| 对象            | 限制                                                            | 来源                    |
| --------------- | --------------------------------------------------------------- | ----------------------- |
| deepseek-flash  | 并发 2500（账户级，跨 Key）                                     | quick_start/rate_limit  |
| deepseek-v4-pro | 并发 500                                                        | quick_start/rate_limit  |
| Search          | 账户级 QPS 100                                                  | guides/search           |
| Fetch           | 账户级 QPS 25 + 每域名 QPS                                      | guides/search           |
| OCR             | 同时 15 个识别                                                  | guides/ocr              |
| 文档解析上传    | 同时 15 个（与 OCR 分开）                                       | guides/document_parsing |
| ASR             | 同时 50 个请求                                                  | guides/asr              |
| TTS             | 同时 50 个请求                                                  | guides/tts              |
| 扩容            | 可提交扩容申请，不加价；扩容后每个 `user_id` 也有 2500/500 上限 | quick_start/rate_limit  |

### 6.2 token 计量

- `usage.prompt_tokens = prompt_cache_hit_tokens + prompt_cache_miss_tokens`；`completion_tokens` 含 `reasoning_tokens`（思考）与 `safety_tokens`（审核），二者均已包含在 completion 内，统一按输出 token 计价。**[明确]**
- 粗略换算：1 个英文字符 ≈0.3 token，1 个中文字符 ≈0.6 token；以返回的 usage 为准（官方提供离线 tokenizer 包）。**[明确]**
- 工具用量：`usage.server_tool_use.{tool_search,tool_fetch,tool_image_search}` 是**计费计数**；`web_search_requests`/`web_fetch_requests` 只是展示计数（含失败的）。**[明确]** 来源：api-docs.deepseek.com/api/create-chat-completion、api-docs.deepseek.com/quick_start/token_usage

### 6.3 上下文缓存

- 默认开启、无需改代码；按前缀匹配，同一前缀命中部分只按「缓存命中」价计费（flash 命中 $0.003/1M vs 未命中 $0.15/1M，差 50 倍）。**[明确]**
- 命中规则：必须**完整匹配一个 cache prefix unit**（不是任意前缀）。落盘时机：① 每次请求的「用户输入结束处」与「模型输出结束处」各生成一个前缀单元；② 系统发现多请求公共前缀时单独落盘；③ 长输入/长输出按固定 token 间隔切单元。**[明确]**
- 构建需数秒、best-effort、不保证 100%；不再使用后自动清理（几小时到几天）。**[明确]**
- 提高命中的做法：历史逐字节一致地回传（含 `latest_reminder`、上一轮 assistant 的 `server_tool_calls` 与 `signature`、原样的 system prompt）；不要在历史前缀里插入时间戳/随机 id；同 `user_id` 有缓存隔离。**[明确/推断：一致性来自文档「full match」与「不回传 latest_reminder 降低命中」]** 来源：api-docs.deepseek.com/guides/kv_cache、api-docs.deepseek.com/guides/latest_reminder

### 6.4 超上下文行为

- **报错，不截断**：Responses API 明确「`truncation` 不支持，超过上下文窗口的请求返回 400」；Web tools 页明确「上下文超过模型上限的请求返回 400」；文档解析文本超 8 MiB 或上下文放不下也 400。**[明确]**
- Chat Completions 单页未逐字写 400，但同属一套限制、且无任何截断说明 → 按 400 处理。**[推断]**
- 生成超 `max_tokens` 时不是报错，而是 `finish_reason:"length"`（Messages `stop_reason:"max_tokens"`），内容被截断。**[明确]**
- 声明 web tools 时若搜索/读链后上下文放不下，也一样以 `max_tokens` 结束（文档把它与长度上限并列说明）。**[明确]** 来源：api-docs.deepseek.com/guides/responses_api、api-docs.deepseek.com/guides/web_tools

### 6.5 max_tokens 上限

| 项                        | 值                                |
| ------------------------- | --------------------------------- |
| 允许范围                  | 1 – 393,216（384K）               |
| 默认（非思考）            | 8K                                |
| 默认（思考）              | 64K                               |
| 默认（思考且 effort=max） | 128K                              |
| 与上下文关系              | 输入 + 输出总和不得超过 1,048,576 |

来源：api-docs.deepseek.com/api/create-chat-completion

## 7 价格表

### 7.1 模型（每 1M token，美元）

| 模型            | 输入·命中 峰/谷 | 输入·未命中 峰/谷 | 输出 峰/谷  |
| --------------- | --------------- | ----------------- | ----------- |
| deepseek-flash  | 0.006 / 0.003   | 0.30 / 0.15       | 1.20 / 0.60 |
| deepseek-v4-pro | 0.044 / 0.022   | 1.32 / 0.66       | 3.96 / 1.98 |

### 7.2 工具与语音

| 项目                                       | 计费单位            | 价格                       |
| ------------------------------------------ | ------------------- | -------------------------- |
| Search（文本/图片，API 与 web tools 同价） | 每 1,000 次成功搜索 | $0.75                      |
| Web Fetch（API 与 web tools 同价）         | 每 1,000 次成功抓取 | $0.75                      |
| 文件解析 / OCR API                         | 每 1,000 成功页     | $0.225                     |
| TTS                                        | 每 10,000 字符      | $0.45（限时 5 折 $0.225）  |
| ASR                                        | 每小时音频          | $0.116（限时 5 折 $0.058） |

- 不计费项：`title` 生成、会话缓存写入（cache 只影响单价）、OCR 返回里的 token、文件解析后的聊天侧不再收解析费。**[明确]**
- 计费细则：web search 一个 call 有 3 个 query 算 3 次；图片搜索每图 1 次 + 模型在图上每选一个区域再 1 次；fetch 按成功抓取的页计；深搜里重复打开同一页、翻页、页内查找免费；OCR/解析按成功页计。**[明确]**
- 扣费顺序：优先扣赠金余额，再扣充值余额。**[明确]** 来源：api-docs.deepseek.com/quick_start/pricing、api-docs.deepseek.com/guides/web_tools、api-docs.deepseek.com/guides/search

## 8 对复刻 App 的直接影响（推断，供方案取舍）

1. **联网/视觉/文件三条线绑死 `deepseek-flash`**：v4-pro 无视觉，web tools 文档只写 flash；Responses 的原生 `web_search` 又只在 v4-pro 可用。想「一个模型全包」只能选 flash；选 pro 就要接受无图、且自带一套 v4-pro 专属搜索路径。
2. **语音是「拼接式」而非实时**：ASR 整段 ≤120 s，TTS 只能文本→音频流，没有 realtime 通道。语音通话体验上限由 VAD 断句与 TTS 首包（未公开）决定，需要自建状态机。
3. **协议层必须「原样回传」**：`server_tool_calls`、`signature`、`reasoning_content`（有 tools 时）、`latest_reminder` 任一丢弃都会导致功能退化（丢搜索结果 / 400 / 缓存命中暴跌）。
4. **超上下文直接 400**：客户端必须自建裁剪/摘要策略，且文档引用 ≤20 个、≤8 MiB。
5. **成本结构**：搜索/抓取按次（$0.75/1000）比 token 更容易超支；缓存命中价差 50 倍，历史拼接策略直接决定毛利。
