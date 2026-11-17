# 第三方与许可证

## Web

- 基础代码来自 [deepseek-ai/chat-demo](https://github.com/deepseek-ai/chat-demo)，MIT。
- React、rspack、TypeScript、zustand、idb、katex、mermaid、prismjs 等依赖各自遵循其许可证（MIT/Apache-2.0 等），以 `apps/web/package.json` 与 lockfile 为准。

## Android

- Kotlin、Jetpack Compose、AndroidX、OkHttp、kotlinx.coroutines、kotlinx.serialization、Coil 等依赖各自遵循 Apache-2.0/MIT 等许可证。
- 本项目的 Android 工程采用「薄壳 app + 纯 Kotlin core + Android 平台层」分层；**未复制鲸鱼（<WHALE_REF>）的 AGPL 源码**，仅参考其架构与工程经验。若未来引入其代码，必须在此登记并遵守 AGPL-3.0。

## API

- DeepSeek API 的使用受官方服务条款约束；本项目不代登录、不转售 API、不托管用户 Key。
