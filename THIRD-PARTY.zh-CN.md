# 第三方与许可证

[English](THIRD-PARTY.md) | **简体中文**

## Web

- 基础代码来自 [deepseek-ai/chat-demo](https://github.com/deepseek-ai/chat-demo)，MIT。
- React、rspack、TypeScript、zustand、idb、katex、mermaid、prismjs 等依赖遵循各自许可证（MIT/Apache-2.0 等），以 `apps/web/package.json` 与 lockfile 为准。
- 正文字体 **Inter**（`apps/web/src/assets/fonts/*.woff2`）遵循 SIL Open Font License 1.1。
- 官方 DeepSeek 字标已从 Web 移除，改用项目自有 WhaleMark；Android 仍保留鲸鱼标识用于欢迎页/应用图标。

## Android

- Kotlin、Jetpack Compose、AndroidX、OkHttp、kotlinx.coroutines、kotlinx.serialization、Coil 等依赖遵循 Apache-2.0/MIT 等许可证。
- Android 工程采用「薄壳 app + 共享 Kotlin core + 平台层」结构；**未复制 AGPL 参考客户端的源码**，仅参考架构与工程经验。若未来引入其代码，必须在此登记并整体改用 AGPL-3.0。

## MIT 授权范围之外的资产

- 早期版本包含少量需要额外授权/商标确认的资产，现已移除或替换；当前仓库不再引用它们。完整清单与处理记录见 [docs/asset-provenance.md](docs/asset-provenance.md)。
- 仍保留且**不在 MIT 授权范围内**：DeepSeek 官方公开协议文本（应用内离线版，附官方链接）、13 个通用几何图标、鲸鱼标识。版权/商标归原权利人所有。
- 「DeepSeek」名称与鲸鱼图形是品牌标识；MIT 不授予商标权。本项目为非官方客户端，应用名「ChatBot for DeepSeek」仅作描述性使用。

## API

DeepSeek API 的使用受官方服务条款约束；本项目不代登录、不转售 API、不托管用户 Key。
