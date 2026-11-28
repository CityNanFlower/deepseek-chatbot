# 第三方与许可证

## Web

- 基础代码来自 [deepseek-ai/chat-demo](https://github.com/deepseek-ai/chat-demo)，MIT。
- React、rspack、TypeScript、zustand、idb、katex、mermaid、prismjs 等依赖各自遵循其许可证（MIT/Apache-2.0 等），以 `apps/web/package.json` 与 lockfile 为准。
- 正文字体 **Inter**（`apps/web/src/assets/fonts/*.woff2`）遵循 SIL Open Font License 1.1。
- 「deepseek」字标与鲸鱼图形为 DeepSeek 品牌资源，仅用于说明本客户端所连接的官方服务；本项目为非官方客户端。

## Android

- Kotlin、Jetpack Compose、AndroidX、OkHttp、kotlinx.coroutines、kotlinx.serialization、Coil 等依赖各自遵循 Apache-2.0/MIT 等许可证。
- 本项目的 Android 工程采用「薄壳 app + 纯 Kotlin core + Android 平台层」分层；**未复制鲸鱼工程的 AGPL 源码**，仅参考其架构与工程经验。若未来引入其代码，必须在此登记并遵守 AGPL-3.0。

## 官方客户端资产（不在本项目 MIT 授权范围）

- 仓库中仍存在少量从 DeepSeek 官方 Android 客户端提取的动画/着色器/矢量/位图资源（用于复刻官方手感）。**这些资产版权归 DeepSeek 或原权利人所有，不随本项目的 MIT 许可证授权**，公开仓库或分发 Release 前必须按 [资产来源与开源合规清单](docs/asset-provenance.md) 完成 clean-room 替换或删除。
- 当前高风险项：6 个 Lottie（其中 4 个已无引用）、`HoldOverlay` 的录音遮罩 AGSL、`ic_off_*` 官方矢量、`ic_list_pen_regular.png`、官方协议全文。
- 「deepseek」名称与鲸鱼图形是 DeepSeek 品牌标识；本项目使用 MIT **不包含商标授权**。本项目为非官方客户端，应用名以「ChatBot for DeepSeek」作描述性使用。

## API

- DeepSeek API 的使用受官方服务条款约束；本项目不代登录、不转售 API、不托管用户 Key。
