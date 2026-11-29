# Portable v3 会话归档契约

这是 Web、Android、官方 chat-demo 与 DSH（deepseek-harness，仅导入）之间**唯一**的会话交换格式。任何一端改动都必须同步本文件、`contracts/fixtures/` 与两端编解码。

## 1. 外层 ZIP

- 文件名建议 `deepseek_data-YYYY-MM-DD.zip`。
- `manifest.json` 必须是第一个条目：`{"export_format_version": 3}`。
- 条目顺序：`manifest.json` → `chat_sessions/{id}.json` → `chat_session_index.json` → 图片。
- ZIP32、STORE（不压缩）优先；读取端需兼容 DEFLATE 与交错顺序。
- 不写额外条目；`user.json` 可存在但导入时忽略。

## 2. 会话 JSON（官方字段）

必须包含官方 v3 字段：`id`、`title`、`pinned`、`current_message_id`、`inserted_at`、`updated_at`、`messages`。
消息字段：`id`、`parent_id`、`role`、`status`、`thinking_enabled`、`search_enabled`、`accumulated_token_usage`、`inserted_at`、`fragments`。

片段类型（官方）：`REQUEST` / `RESPONSE` / `TEMPLATE_RESPONSE` / `THINK` / `TIP` / `CONTENT_RISK` / `PARTIAL_FILE_READ` / `TOOL_SEARCH` / `TOOL_OPEN` / `TOOL_FIND` / `READ_LINK` / `FILE` / `TOOL_IMAGE_SEARCH`。

- 时间：UTC RFC3339，`Z` 结尾，可选小数秒。
- 消息树：`parent_id` 指向父消息；`current_message_id` 为当前分支末端。
- `pinned` 官方字段恒为 `false`（官方导入器如此处理）。
- 图片：`FILE.files[].export_path` 指向 ZIP 条目；只打包图片原件，非图片附件仅元数据。
- 不包含：API Key、设置、非图片附件原件、思考签名、四项 usage 明细（只保留总和）。

## 3. 扩展对象

```json
"x_deepseek_chatbot": {
  "version": 1,
  "mode_id": "chat | expert | create",
  "create_model": "deepseek-flash | deepseek-v4-pro",
  "preset": { "id": "...", "name": "...", "system": "..." },
  "genre_id": "free | novel | essay | poetry | script | copy",
  "temperature": 0.85,
  "memory": "...",
  "pinned": true
}
```

- 官方 chat-demo / DSH 忽略整个对象；我们的 Web/App 读取它。
- 旧版 v4 顶层字段（`mode_id`/`create_model`/`preset_name`/`preset_system`/`genre_id`/`temperature`/`memory`）仅兼容读取，新导出不写。
- 扩展字段非法时按缺省丢弃，不影响官方字段导入。

## 4. 往返矩阵

| 源 → 目标 | 期望 |
| --- | --- |
| 官方 ZIP → Web/App | 完整导入；扩展缺省（极速/无记忆） |
| Web/App → 官方 chat-demo | v3 导入成功；扩展被忽略；标题/分支/片段/图片保留 |
| Web ↔ App | 标题/分支/模式/预设/体裁/温度/记忆/置顶/图片/工具片段不丢 |
| 官方 ZIP / Web/App → DSH | 启用实验性「DeepSeek 会话导入」插件后可导入；按索引取最近 N 个会话，只保留 `current_message_id` 分支；扩展被忽略；已实测导入成功 |
| DSH → Web/App | **DSH 没有 Portable v3 导出，不能作为源** |
| 旧 v4 → Web/App | 兼容读取顶层扩展 |
| 官方消费端 App/网页 | **无导入入口，无法作为目标** |

> DSH 指 `deepseek-ai/deepseek-harness`，导入能力来自实验性的 `deepseek-chat-import` 插件：只认 `export_format_version: 3`，默认最多导入索引里最近的 1000 个会话；非图片附件会变成合成文件卡片，`TIP`/`CONTENT_RISK`/`TOOL_FIND`/`PARTIAL_FILE_READ` 片段被丢弃，命中内容过滤的消息会整轮跳过。它忽略 `x_deepseek_chatbot`，也不提供 Portable v3 导出。维护者已实测导入成功；上述限制仍以 DSH 当前实验插件为准。

## 5. 错误处理

- 非 ZIP / 缺 manifest / 版本 >4 / 未知版本 / 路径穿越 / 会话文件名与 id 不一致 → 明确失败。
- 导入必须“先暂存、校验后原子替换”，失败保留本地原数据。
- 重复导入 = **合并**：会话按 id 跳过、附件按 id 不覆盖；提示「已导入 N 个」/「没有新增对话」。（原「覆盖全部」口径作废——官方消费端本无导入入口，双端实现与帮助页均为合并。）

## 6. Golden fixtures

`contracts/fixtures/` 下维护：
- `official-v3-sample.zip`（真实官方导出，脱敏）
- `web-portable-v3.zip`（含扩展）
- `legacy-v4.zip`
- `broken-*.zip`（错误样例）
- 每个 fixture 配 `expected.json`（会话数、分支、扩展、图片数）。

两端单元测试必须读取同一批 fixtures。
