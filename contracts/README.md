# 跨端契约

本目录是 Web 与 Android 的共同事实来源：

- `docs/archive-portable-v3.md`：会话归档格式（Portable v3）。
- `fixtures/`：两端单元测试共用的 ZIP 样例（官方 v3 / Web 扩展 / 旧 v4 / 损坏样例）。
- `tools/make_fixtures.py`：fixtures 生成脚本（可重复执行；改契约后先改脚本再 `python contracts/tools/make_fixtures.py`）。
- 后续：加密分享 payload 的 JSON 结构与查看器契约。

规则：**先改契约，再改两端**；任何格式变更必须同时更新 fixtures 与两端测试。

## fixtures 清单

| 文件 | 用途 |
| --- | --- |
| `official-v3-sample.zip` | 官方字段最小样例：2 条消息、思考/搜索片段的 assistant、1 张图片（`export_path`） |
| `web-portable-v3.zip` | 含 `x_deepseek_chatbot` 扩展（模式/预设/体裁/温度/记忆/置顶） |
| `legacy-v4.zip` | manifest 版本 4 + 会话顶层旧扩展字段（兼容读取） |
| `broken-missing-manifest.zip` | 缺 `manifest.json` |
| `broken-version.zip` | 未知格式版本 |
| `broken-path-traversal.zip` | 条目路径穿越 |
| `broken-id-mismatch.zip` | 会话文件名与 id 不一致 |
| `broken-missing-current.zip` | 缺 `current_message_id` |

每个 fixture 配 `*.expected.json`（会话数、扩展值、图片数或错误类型），供两端测试断言。

Android：`apps/android/shared/src/test/kotlin/.../archive/PortableFixturesTest.kt` 读取本目录并覆盖导入、往返与损坏样例。
Web：F 组平移时读取同一批文件（`apps/web` 测试待建）。