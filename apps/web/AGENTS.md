# 项目约定（给编码 Agent）

## 这个项目是什么

基于 `deepseek-ai/chat-demo`（MIT）复刻 DeepSeek「满血版」客户端：Web PWA + 手机 App。
设计文档：`docs/DESIGN.md`；API 事实：`docs/api.md`；demo 分析：`docs/demo.md`；
**拍板记录（唯一权威决策源）：`docs/decisions.md`；任务看板：`docs/tasks.md`**。

## 交流

- 用中文；回复简洁，先给结论再给依据。
- 不要复述大段文档，引用 `DESIGN.md` 的章节号即可。
- **设计总原则：复刻官方免费 App/网页的手感，不做 agent**——单轮问答 + 服务端能力渲染，不做自主多步循环；新 UI 先对照官方截图，偏离需要理由（decisions §1）。
- 改功能前先查 `docs/decisions.md`，已拍板的事不要重新发散。

## 硬约束

1. **不做代登录、不自动建 key**。只做 BYOK + 跳转平台引导。
2. **key 不进日志/埋点/崩溃上报**；本地加密，内存里用。
3. **v4-pro 无视觉**：切模型前按能力表降级历史里的图片块。
4. **web tools 只写 flash**：专家模式走独立 Search/Fetch 或 Responses 原生 `web_search`。
5. **开搜索 / safety=high / title 时采样参数失效**：创作模式别开这些。
6. **超上下文是 400**：预检 + 压缩 + 降级，不静默截断。
7. **原样回传**：`reasoning_content`（带 tools 时）、`signature`、`latest_reminder`。
8. ASR 非流式（≤120 秒）；TTS 2 音色、不能变速；语音通话只能对讲机式。

## 技术栈

- 沿用 demo：React 18 + rspack + TypeScript + zustand + IndexedDB（idb）。
- 包管理：pnpm；命令：`pnpm dev` / `pnpm build` / `pnpm check`（type+lint）/ `pnpm type` / `pnpm lint` / `pnpm format`。
- 第一版**不加后端**；需要账号/同步时再上 BFF（Hono/Fastify），key 不落库。
- **工作流**：每批改动收尾 `pnpm type && pnpm lint && pnpm format` 全绿，然后按任务粒度 commit（`feat(#N): 摘要`）；文档/决策的变更随对应任务一起进 commit。

## 代码习惯

- 新逻辑尽量独立成模块（`modes/`、`context/`、`voice/`、`chars/`、`usage/`），少改 demo 的 UI 组件。
- 所有对 API 的请求参数集中在 `services/api/`；不要在组件里手拼。
- 新增设置项要同时改：localStorage schema、设置弹窗、默认值、迁移逻辑。
- 数据库/归档格式变更要升版本，并写迁移；不要静默丢历史。

## 事实核对

价格、限制、参数以官方文档为准；不确定就查 `https://api-docs.deepseek.com`，把结论补回 `research/api.md`。
