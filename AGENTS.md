# 项目约定（给编码 Agent）

## 产品

非官方 DeepSeek 客户端：**Web（桌面/平板浏览器）+ Android 原生 App**。
- **不做桌面原生**：桌面入口就是 Web。
- **语音通话、震动、相机、系统分享、离线库**是 Android App 能力；Web 不提供语音通话。
- Web 以桌面/平板为主；手机浏览器是轻量回退（文字聊天/历史/导入导出/分享），不追求与 App 全功能对齐。
- 设计总原则：复刻官方免费 App/网页的手感，单轮问答 + 服务端能力渲染，**不做自主 agent 循环**。

## 目录

```text
apps/web       React + TS + rspack
apps/android   Kotlin + Jetpack Compose
contracts      跨端契约 + golden fixtures（唯一交换格式）
docs           设计/API/决策/任务/原生方案
```

## 硬约束

1. **BYOK**：不代登录、不自动建 key；key 不进日志/埋点/崩溃上报/归档/分享。
2. **跨端归档唯一契约 = Portable v3**：`export_format_version: 3`；扩展放 `x_deepseek_chatbot`；不得在 manifest 写 4。
3. 官方消费端 App/网页**没有导入入口**；官方侧导入目标是官方 chat-demo / DSH，不要在需求里承诺“导入官方消费端”。
4. v4-pro 无视觉；DeepSeek 扩展 web tools（`deepseek_*`）仅 flash，专家用标准 `web_search`（decisions §17）；带 tools 时 `reasoning_content`/`signature` 原样回传；`latest_reminder` 仅 flash 可用，pro 不发。
5. 超上下文是 400：预检 + 压缩 + 降级，不静默截断。
6. Web 不新增语音通话入口；Android 语音通话为实时连续聆听 + 说话打断，默认关闭深度思考。
7. 不复制参考工程「鲸鱼」的 AGPL 源码；只可参考架构/模式，新代码保持 MIT（若引入必须登记并整体 AGPL）。
8. 开源隔离：不得提交真实 key、个人路径、用户名、聊天内容、私有 handover、`local.properties`、keystore。

## 工作流

- Web：`cd apps/web && pnpm check && pnpm build`；`pnpm format` 后再提交。
- Android：`cd apps/android && gradle :app:assembleDebug`（本机 Gradle 8.13 + JBR）；提交前跑单元测试。
- 提交格式：`feat(web): ...` / `feat(android): ...` / `feat(contract): ...` / `docs: ...`。
- 归档格式变更必须同时更新 `contracts/`、Web 导入导出、Android codec 与 golden fixtures。
- 每批收尾跑跨端兼容矩阵：官方 ZIP → Web/App；Web/App 导出 → 官方 chat-demo；Web↔App。

## 文档

- 决策：`docs/decisions.md`（唯一权威）
- 任务：`docs/tasks.md`
- API 事实：`docs/api.md`
- 设计：`docs/DESIGN.md`
- Android 方案：`docs/native-android-plan.md`
- 归档契约：`docs/archive-portable-v3.md`
