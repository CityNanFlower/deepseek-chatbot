# 第三方与许可证

## Web

- 基础代码来自 [deepseek-ai/chat-demo](https://github.com/deepseek-ai/chat-demo)，MIT。
- React、rspack、TypeScript、zustand、idb、katex、mermaid、prismjs 等依赖各自遵循其许可证（MIT/Apache-2.0 等），以 `apps/web/package.json` 与 lockfile 为准。
- 正文字体 **Inter**（`apps/web/src/assets/fonts/*.woff2`）遵循 SIL Open Font License 1.1。
- 「deepseek」字标与鲸鱼图形为 DeepSeek 品牌资源，仅用于说明本客户端所连接的官方服务；本项目为非官方客户端。

## Android

- Kotlin、Jetpack Compose、AndroidX、OkHttp、kotlinx.coroutines、kotlinx.serialization、Coil 等依赖各自遵循 Apache-2.0/MIT 等许可证。
- 本项目的 Android 工程采用「薄壳 app + 纯 Kotlin core + Android 平台层」分层；**未复制鲸鱼工程的 AGPL 源码**，仅参考其架构与工程经验。若未来引入其代码，必须在此登记并遵守 AGPL-3.0。

## API

- DeepSeek API 的使用受官方服务条款约束；本项目不代登录、不转售 API、不托管用户 Key。
