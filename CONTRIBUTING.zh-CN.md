# 贡献指南

[English](CONTRIBUTING.md) | **简体中文**

感谢你愿意改进 ChatBot for DeepSeek。这是一个非官方、BYOK 的开源客户端；提交前请先读：

- [AGENTS.zh-CN.md](AGENTS.zh-CN.md)：工作纪律、代码规矩、构建与发版清单
- [docs/archive-portable-v3.md](docs/archive-portable-v3.md)：Portable v3 归档契约与往返矩阵
- [docs/asset-provenance.md](docs/asset-provenance.md)：资产来源与开源合规

## 环境

- **Android**：JDK 21 + Android SDK 36；`./gradlew :shared:test :app:assembleDebug`
- **Web**：Node 24 + pnpm；`pnpm install && pnpm check && pnpm build`

构建校验必须看退出码：

```sh
./gradlew :shared:test :app:assembleDebug --console=plain
echo EXIT=${PIPESTATUS[0]}
```

管道会吞掉 Gradle 退出码，只看最后一行日志容易误判。

## 分支与提交

- 从 `main` 开短分支：`feat/<topic>`、`fix/<topic>`、`chore/<topic>`、`docs/<topic>`。
- 提交标题：`feat(android): ...`、`fix(web): ...`、`feat(shared): ...`、`test: ...`、`docs: ...`。
- 一个提交只做一件事；正文写清改了什么、为什么、怎么验证。没必要堆模板化长文。
- 不提交构建产物、调试截图、`local.properties`、`keystore.properties`、真实 API Key。

## PR 要求

- 一个 PR 解决一个问题，描述里附复现或验证步骤。
- 必须通过 `:shared:test`、`:app:assembleDebug`；Web 改动加 `pnpm check && pnpm build`。
- UI 改动附去除个人信息的截图（中英各一张更好）。
- 新增用户可见文字必须走 `tr()` / i18n 词表，不要在 UI 里硬编码中文。
- 上下文预算、摘要、会话树、定价、归档等核心逻辑要有 `shared` 单测；修 bug 附最小复现或回归测试。
- 不引入来源或授权不清晰的资产，也不引入官方客户端派生资产/商标素材；新资产必须自制或有明确许可证，并更新 `THIRD-PARTY.md`。
- 不提交真实 Key、会话内容、个人路径；CI 会跑 secret 扫描。

## 代码风格

- **Kotlin**：官方风格（4 空格）；Compose 保持状态上提、事件下传；尺寸/颜色优先使用 `DsTokens` 与主题 token。
- **TypeScript/React**：沿用现有目录与命名；提交前跑 `pnpm format`。
- 不重构无关代码，不把新职责继续塞进 `ChatViewModel`。

## 许可证

提交即表示你同意以 **MIT** 授权你的贡献。不要引入 AGPL 代码或闭源资产；确需例外时先开 Issue 取得维护者同意。
