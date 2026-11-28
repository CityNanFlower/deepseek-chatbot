# 任务看板（P0 链）· 已归档

> **本看板为历史 Web P0 记录，2026-11-29 起不再维护。** 当前发版状态见 `README.md`、`AGENTS.md` 与 `docs/asset-provenance.md`。
> 决策依据见 `docs/decisions.md`；改造点位表见 `docs/demo.md` §6；API 事实见 `docs/api.md`。
> 状态：`pending` / `doing` / `done`。每完成一项勾一项并 commit。

## #3 模式系统 `done`（2026-11-17）

- [x] `src/modes/` 新模块：`ModeProfile` 类型 + 三模式常量 + 能力表（decisions §2）
- [x] 模型字段接入请求组装：`services/chat/store.ts`（MODEL 常量 → 会话级 modeId；请求体加 effort/max_tokens/采样）
  - 协议校正：Messages 协议 effort 为顶层 `output_config.effort`（非 `thinking.effort`）；**无** `frequency_penalty`/`presence_penalty`（仅 temperature/top_p），采样参数实际只发 temperature（创作 1.0，0.85–1.0 区间留给 #4 滑杆）
- [x] 能力降级：pro 请求剔除图片块保持纯文本 + pro 会话禁图片入口（toast 说明）；OCR/flash 转述文字化链随 #7 补齐
- [x] 请求参数集中进 `services/api/request.ts`（buildMessageRequest 唯一入口），store/组件不手拼
- [x] 存储升级：Session 加 `modeId`/`createModel`（IndexedDB 值级字段，无索引变更故 DB_VERSION 不动；归档升 v4，导入兼容 v3 官方格式）
- [x] 欢迎页模式胶囊 UI（decisions §5：专家💎/极速⚡/创作✍、选中浅蓝底蓝字描边、创作选中出 标准(flash)/强化(pro)）
- [x] 设置页「默认模式」项（+ 创作模型档；桌面 SettingCell + 移动端 mRow 双端实装）；「开启新对话」回到默认模式
- [x] 会话级模式只读：会话中禁切（欢迎页胶囊建会话时绑定）
- [x] 实测（真实 API）：创作模式 flash 全链路 done（采样参数请求体被接受）、专家模式 v4-pro done（output_config.effort + max_tokens 被接受，思考正常）、创作模式独立标题请求 200 → 标题落盘修复

## #4 创作模式 v1 `done`（2026-11-17，依赖 #3）

- [x] 预设系统：内置「大肥鱼」（人设取自社区公开预设 akira399/dsh-novel-writer，MIT，改写为聊天版）+ 用户自建（localStorage）；预设 = 会话级 system 快照（切换预设即更新快照，不污染历史）
- [x] 体裁预设 system 提示：自由/小说/散文/诗歌/剧本/文案（`services/chat/genres.ts`，追加 system 尾注）
- [x] 采样控制 UI：输入区上方轻量工具条（预设/体裁/温度滑杆 0.85–1.00，仅创作模式）
  - 注：Messages 协议无 frequency/presence penalty，温度是唯一可发采样参数
- [x] 前缀续写 Beta：停止生成 → 继续生成（prefill 复用原 assistant）**双模型实测通过**（flash 647→1407 字；v4-pro 5136 字接续自然，decisions §9-6 关闭）
- [x] 标题独立请求（#3 已提前完成）

## #5 上下文与记忆 v1 `done`（2026-11-17，依赖 #3）

- [x] token 估算（中文 0.6/字、其他 0.3/字符；图片 1024/张；文档按大小粗估；read_link 固定预留）——`src/context/tokens.ts`
- [x] 预算组装：替换 `reply.ts` `toRequestMessages` 全量回传 → 64K 软上限 + 最近 20 轮 + 24K 对话预算（decisions §6/§10.1）
- [x] 保持协议卫生：只裁最旧的整轮（user/assistant 不拆）、`latest_reminder` 紧贴首轮/本轮、tools 轮内容块完整
- [x] 手动「整理上下文」：flash 非思考 2K 摘要请求 → `session.memory` 注入 system L2；原始消息完整保留
- [x] UI：设置 → 开发者工具「上下文与记忆」（桌面内嵌 / 移动端子页）：占用条、轮次裁剪、system/对话/输出预留拆分、上一轮输入/输出/合计、记忆预览/清除
- [x] 上下文与记忆总开关（默认关）：关闭后恢复完整历史、不注入记忆、不显示 token 信息
- [x] 预算档位可调：保守 32K/10 轮、日常 64K/20 轮、大窗口 128K/30 轮（localStorage `chat-demo:context-budget`）
- [x] 每条 bot 消息 token 消耗：桌面悬停、移动端点消息内容；灰色小字放在图标行下方（不挤走重新生成）
- [x] 输入框上方三张小卡：轮次+档位 / 上下文占用 / 缓存命中（无 usage 时显示占用百分比）；点卡片直达上下文与记忆
- [x] 无活动会话时：可开关、调预算、按会话列表查看上下文与记忆
- [x] 自动整理记忆开关（个性化 + 上下文与记忆；默认关，裁剪/接近阈值时触发，5 分钟冷却、至少间隔 8 轮）
- [x] 归档 v4 可选 `memory` 字段（导入导出兼容；IDB 不升版）

## #6 用量面板 `pending`

- [ ] 渲染 `usage`（demo 已存不展示）：输入命中/未命中、输出、缓存命中率
- [ ] 费用估算：官方价格硬编码（人民币口径）+ 峰谷时段
- [ ] 「账号与余额」设置项：`GET /user/balance`
- [ ] 会话累计台账（本地）

## #7 OCR 入口 + 文件解析方式 `pending`

- [ ] 解析方式选择（decisions §7：自动/纯文本/富版面，purpose 映射）
- [ ] `POST /v1/tools/ocr` 接入（返回 pages[].text，`<｜ref｜>` 坐标保留）
- [ ] 附件流整合：purpose 选择 → 上传 → 结果编辑后发送
- [ ] 节省计划免费 OCR 源实测（Tesseract chi_sim 等）后定取舍

## #8 P0 验收 `pending`（依赖 #3–#7）

- [ ] `pnpm type && pnpm lint && pnpm format` 全绿
- [ ] 功能验收清单（三模式各一条龙：建会话→附件→检索→用量→导出）
- [ ] 待实测清单（decisions §9）清零或降级处理
- [ ] 桌面 ≥768 真宽屏截图补验（交接书验证债）

## 链外（不进 P0，做完可挑）

- [x] #28 移动端用户消息长按菜单（复制/选择文本/修改/分享=分享面板）✅ 2026-11-17
- [ ] 节省计划 v1：本地 ASR / 免费 TTS / 免费搜索（AnySearch REST 实测 CORS/额度）
- [x] 语音通话（移动端实时 v1）✅ 2026-11-17：连续聆听 + 静音断句 + 整段 ASR + 流式回答 + 句级 TTS + 说话打断（decisions §10.2）；桌面端不提供入口
- [ ] SillyTavern 角色卡导入（创作 P1）

## 2026-11-17 新增（#5/语音通话/震动轮之后）

- [x] 跨端归档 Portable v3：导出固定 v3 + `x_deepseek_chatbot` 扩展；官方 chat-demo 可导入；旧 v4 兼容读取（decisions §11）
- [x] native 包装可行性评估：Capacitor（Android/iOS）+ Tauri（桌面）路线与工作量，见 `docs/native.md`；已拍板 Android 用 Kotlin Compose 原生，桌面继续用 Web
- [ ] 语音通话真机回音/打断阈值微调：手机外放时 SPEAKING_THRESHOLD（当前 0.06）、静音 900ms
- [ ] 自动整理记忆真实 API 校准：触发阈值、冷却时间、摘要长度与成本观测
- [ ] 震动反馈模式实测/微调：Android Chrome 真机核对 tap/select/success/error 强度；iOS 不支持 `navigator.vibrate`，当前静默降级
- [ ] 语音通话 v2（可选）：TTS WebSocket 降低句间延迟、VAD 阈值/静音时长做成设置、通话记录独立入口
- [ ] 输入区常驻上下文占用条（#6 用量面板一起做；当前为输入框上方三张小卡）

## 2026-11-17 新增（模式/预设/快捷键轮之后）

- [ ] 手机端「悬浮窗答题」构想：悬浮窗截图 → 发送到新会话；可配置默认模式（极速/专家）与思考/搜索开关；同一会话 10 分钟窗口内连续发图（P1，待设计）
- [ ] 未成年模式：入口放账号管理（P1，待设计）

## 2026-11-17 新增（UI/字体轮之后）

- [ ] canvas 墨水渲染试验（用户暂缓；当前 CSS 3 墨点+2 流带）
- [ ] 分享为加密链接（P1，Cloudflare Worker+R2+AES-GCM；机制见 docs/decisions.md §1d）
- [ ] 分享面板新增方式：复制文本 / 导出 Markdown / 网页快照（方案已给）
- [ ] 「我的分享链接」管理页（撤销/过期）

## 2026-11-17 单仓迁移 + Android 原生 M0/M1 `doing`

仓库已迁至单仓 `deepseek-chatbot`（Web + Android + contracts + docs）；旧 Web 仓库保留为本地历史归档（最后提交 `6325648`）。

- [x] 单仓结构、MIT/第三方/安全文档、Pages workflow、AGENTS 约束
- [x] Android Gradle/Compose 骨架、权限、FileProvider、Keystore API Key
- [x] Portable v3 codec + 单测（扩展往返、官方 v3、旧 v4、路径穿越）
- [x] DeepSeek Messages SSE 客户端 + 请求组装单测；ASR/TTS 客户端方法
- [x] 会话仓库（Portable JSON 原子写 / 导入 staging 替换 / 导出 bundle）
- [x] 基础 Compose UI（抽屉、欢迎页、三模式、流式回复、停止、设置、导入导出）
- [x] `:shared:test` 与 `:app:assembleDebug` 通过；Pixel_8 模拟器安装启动（UI 层级验证，无崩溃）
- [x] Web 在新仓 `pnpm check` + `pnpm build` 复验通过
- [ ] Android 语音通话（AudioRecord/VAD/ASR/TTS/AudioTrack/打断/前台服务）——P0
- [ ] Android 震动语义反馈 + 设置项——P0
- [ ] Android 上下文与记忆/预算/用量卡片/自动记忆——P0
- [ ] 分享：本地系统分享 + 可选加密链接（Worker/R2/AES-GCM）——P0
- [ ] contracts golden fixtures + 官方 chat-demo 双向实测——P0
- [ ] Web 分发：桌面/平板保留全功能、手机轻量回退（不提供语音通话）——P1
- [ ] Android 发布签名、版本号、隐私说明、真机验收——P1

## #9 Web/App 分工 + App 窄屏对齐（2026-11-17 晚）`doing`

> 详细状态与缺口见 `HANDOFF-2026-11-17-2.md`；差异口径见 `docs/platform-differences.md`。

- [x] 冻结 Web/App 功能差异（decisions §12）
- [x] 产品名统一 `DeepSeek ChatBot`；Android 启动图标换斜鲸尾
- [x] Web 图标集自动生成 Android VectorDrawable（`apps/android/tools/gen_icons.py`）
- [x] LocalSession 模型 + Portable v3 双向转换 + 单测
- [x] 三模式/预设/体裁/系统提示/标题提示移植到 shared
- [x] 流式块归并、请求组装、上下文预算/摘要 prompt
- [x] 设置全量、会话仓库、附件仓库
- [x] ViewModel：会话/流式/分支/重发/续写/导入导出/设置/余额
- [x] Compose：主题、自定义图标、鲸鱼动效、模式轮换卡、输入卡、消息/Markdown
- [x] 抽屉推挤 + 缩放 + 遮罩；搜索半屏→全屏；新会话卡；设置/帮助/用户菜单
- [ ] **附件上传接入发送链路（P0）**
- [ ] **语音输入（AudioRecord + ASR，P0）**
- [ ] **朗读（TTS + AudioTrack，P0）**
- [ ] 实时语音通话 / 震动 / 分享选择 / 会话多选
- [ ] 设置页 Material 组件替换与视觉逐页对照
- [ ] Web 改造：头像三项菜单、下载二维码、帮助页、移动顶栏
- [ ] 双端 0 warning 收尾与提交

## #10 Web 对齐官方 Web + App 功能补齐（2026-11-27）`doing`

> 基准：官方 `chat.deepseek.com` 线上 CSS（368KB）与宽/窄屏实测；决策见 `decisions.md §13`。

- [x] 打包 Inter 子集 + 字标/鲸鱼资源；内容列 840/44（<1024 712/36）、输入卡 776
- [x] 欢迎页：鲸鱼 34×25 + 24/600 同一行，整块垂直居中；<440 问候语 20/500 + 鲸鱼缩放
- [x] 侧栏：143×23 deepseek 字标、图标间距 18、新对话 hover `Ctrl + J` 并绑定快捷键
- [x] 会话顶栏：桌面 48 高 / 距顶 12 / 标题 14；移动 60 高，菜单 + 标题 + 新对话 + 分享
- [x] 输入卡：24 圆角、官方描边、chip 34/18/13、附件入口改曲别针（移动端）
- [x] 回答操作行：复制→重生成→喜欢→不喜欢→朗读→分享→用量；移动端历史回答常显
- [x] 移动抽屉：261 覆盖式 + 40% 遮罩 + 0.3s 官方曲线；取消推挤/缩放；全屏搜索页
- [x] 移除 Web 语音通话入口（保留语音输入）
- [x] 导入历史改为合并（会话按 id 跳过、附件不覆盖），提示「没有新增对话」
- [x] 费用/用量：峰谷价、单轮明细弹层、输入区第三卡本轮费用
- [x] 不喜欢原因（累计注入 system）+ 举报材料复制
- [x] 图片 Lightbox（缩放/拖动/Esc）+ 回到底部（流式进度弧）
- [ ] 长图分享 Markdown 渲染/分页/预览/保存
- [ ] 站内帮助中心（FAQ 分类/搜索/文章详情）
- [ ] 头像裁剪（拖动/缩放）
- [ ] 首启引导 + 协议勾选
- [ ] 思考链吸顶条 / 流式限高滚动
- [ ] 分享选择整组联动 + 勾选圈吸顶
