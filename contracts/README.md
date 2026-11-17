# 跨端契约

本目录是 Web 与 Android 的共同事实来源：

- `docs/archive-portable-v3.md`：会话归档格式（Portable v3）。
- `fixtures/`：两端单元测试共用的 ZIP 样例（官方 v3 / Web 扩展 / 旧 v4 / 损坏样例）。
- 后续：加密分享 payload 的 JSON 结构与查看器契约。

规则：**先改契约，再改两端**；任何格式变更必须同时更新 fixtures 与两端测试。
