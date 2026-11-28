# 贡献指南

感谢你愿意改进 ChatBot for DeepSeek。这是一个非官方、BYOK 的开源客户端；提交前请先读：

- [AGENTS.md](AGENTS.md)：工作纪律、代码规矩、构建与发版清单
- [docs/decisions.md](docs/decisions.md)：产品决策（唯一权威）
- [docs/asset-provenance.md](docs/asset-provenance.md)：资产来源与开源合规

## 环境

- Android：JDK **21** + Android SDK **36**；`./gradlew :shared:test :app:assembleDebug`
- Web：Node 24 + pnpm；`pnpm install && pnpm check && pnpm build`

构建校验必须看退出码：`echo EXIT=${PIPESTATUS[0]}`（管道会吞 Gradle 退出码）。

## 分支与提交

- 从 `main` 开短分支：`feat/<topic>`、`fix/<topic>`、`chore/<topic>`、`docs/<topic>`。
- 提交格式：`feat(android): ...`、`fix(web): ...`、`feat(shared): ...`、`test: ...`、`docs: ...`。
- 一个提交只做一件事；正文写清“改了什么 / 为什么 / 怎么验证”。
- 不提交构建产物、过程截图、`local.properties`、`keystore.properties`、真实 API Key。

## PR 要求

- 一个 PR 解决一个问题；描述里附复现/验证步骤。
- 必须通过：`:shared:test`、`:app:assembleDebug`；Web 改动加 `pnpm check && pnpm build`。
- UI 改动附**去除个人信息**的截图（中英各一张更佳）。
- 新增用户可见文字必须走 `tr()`；新增语言只注册词表，不改调用点。
- 核心逻辑（上下文/预算/摘要/树/定价/归档）必须带 `shared` 单测；修 bug 附复现数据或单测。
- 不引入官方 APK 提取的 Lottie/AGSL/矢量/位图；新资产必须是自制或有明确许可证，并更新 `THIRD-PARTY.md`。
- 不提交真实 Key、会话内容、个人路径；CI secret 扫描命中会直接失败。

## 代码风格

- Kotlin：官方风格（4 空格），Compose 组件保持“状态上提、事件下传”；尺寸/颜色优先用 `DsTokens` / 主题 token。
- TypeScript/React：遵循现有目录与命名；`pnpm format` 后再提交。
- 不重构无关代码；不把新职责继续塞进 `ChatViewModel`。

## 许可证

提交即表示你同意以 **MIT** 授权你的贡献。请勿引入 AGPL 代码或官方闭源资产；如确需引入，先在 Issue 中说明并取得维护者同意。
