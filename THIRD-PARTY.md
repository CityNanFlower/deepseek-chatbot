# 第三方与许可证

## Web

- 基础代码来自 [deepseek-ai/chat-demo](https://github.com/deepseek-ai/chat-demo)，MIT。
- React、rspack、TypeScript、zustand、idb、katex、mermaid、prismjs 等依赖各自遵循其许可证（MIT/Apache-2.0 等），以 `apps/web/package.json` 与 lockfile 为准。
- 正文字体 **Inter**（`apps/web/src/assets/fonts/*.woff2`）遵循 SIL Open Font License 1.1。
- 「deepseek」官方字标已从 Web 移除，Web 改用自有 WhaleMark；Android 仍保留鲸鱼图形用于欢迎页/图标。鲸鱼图形为 DeepSeek 品牌资源，仅用于说明本客户端所连接的官方服务；本项目为非官方客户端。

## Android

- Kotlin、Jetpack Compose、AndroidX、OkHttp、kotlinx.coroutines、kotlinx.serialization、Coil 等依赖各自遵循 Apache-2.0/MIT 等许可证。
- 本项目的 Android 工程采用「薄壳 app + 纯 Kotlin core + Android 平台层」分层；**未复制鲸鱼工程的 AGPL 源码**，仅参考其架构与工程经验。若未来引入其代码，必须在此登记并遵守 AGPL-3.0。

## 官方客户端资产（不在本项目 MIT 授权范围）

- 本轮已清理官方 APK 提取的动画/着色器/专用矢量/位图：6 个 Lottie 全部删除，录音遮罩 AGSL 删除并改走自写 CPU 路径，`ic_off_*`/`ic_list_pen_regular`/字体大小等专用资源已替换或删除（共 56 个文件）。详见 [资产来源与开源合规清单](docs/asset-provenance.md)。
- 仍保留：官方公开协议文本（设置页离线全文，附官方链接）、13 个通用几何图标（删除/图钉/相机等简单形状）、鲸鱼品牌图形。**这些内容不在本项目 MIT 授权范围内**，版权/商标归原权利人；公开仓库时保留本说明与免责声明。
- 「deepseek」名称与鲸鱼图形是 DeepSeek 品牌标识；本项目使用 MIT **不包含商标授权**。本项目为非官方客户端，应用名以「ChatBot for DeepSeek」作描述性使用。

## API

- DeepSeek API 的使用受官方服务条款约束；本项目不代登录、不转售 API、不托管用户 Key。
