# ChatBot for DeepSeek（非官方）

> 基于 DeepSeek API 的本地优先客户端：**Web（桌面/平板浏览器）** + **Android 原生 App**。
> 本项目与深度求索公司无关联；「DeepSeek」仅用于描述所连接的服务。BYOK：只使用你自己的 API Key，不代登录、不建号、不上传 Key。

当前版本：**Android 0.1.0（versionCode 1）**；**Web 0.1.0**。首个公开版本，后续创作/角色扮演能力会以 `0.2.0-alpha.x` / `0.2.0-rc.x` 迭代。

## 功能

- **对话**：流式回答、思考模式、智能搜索、停止/重新生成、分支版本切换、Markdown/代码高亮/LaTeX。
- **模式**：极速 / 专家 / 创作；创作模式支持预设、体裁与温度。
- **上下文与记忆**：自动压缩（主开关固有）、结构化四节摘要（事实/偏好/待办/背景）、预算档位（跟随 / 32K / 64K / 128K / 256K / 自定义）、无轮数上限、服务端实测用量锚点。
- **用量与成本**：按每条消息自己的模型计价；累计/本轮用量、TPS。
- **附件**：图片（JPEG/PNG/GIF/WebP）、文档、拍照/相册；附件独立预算。
- **分享**：长图、摘录卡、Markdown 导出。
- **Android 独有**：实时语音通话（自适应 VAD、说话打断、静音回退 MIC）、震动反馈、系统分享、Keystore 加密、系统备份/换机迁移。
- **Web**：桌面/平板优先；手机浏览器为轻量回退（文字聊天/历史/导入导出/分享），不提供语音通话。
- **跨端归档**：Portable v3（官方 chat-demo 兼容），扩展放 `x_deepseek_chatbot`。

## 下载

- **Android**：GitHub Releases（仓库建立后启用）。当前构建产物为 `apps/android/app/build/outputs/apk/debug/app-debug.apk`。
- **Web**：GitHub Pages（仓库建立后启用）。

## 仓库结构

```text
apps/
  web/          React + TypeScript + rspack 的 Web 客户端
  android/      Kotlin + Jetpack Compose 的原生 Android App
contracts/      跨端契约：Portable v3 会话归档、分享 payload、golden fixtures
docs/           设计/API/决策/任务/资产来源/原生方案
```

## 开发

### Web

```sh
cd apps/web
pnpm install
pnpm dev      # http://localhost:8090
pnpm check    # type + lint + i18n
pnpm build
```

### Android

需要 Android SDK 36 + **JDK 21**（JDK 25 / JBR 25 会在 Kotlin 脚本编译阶段失败）。仓库已带 Gradle wrapper（腾讯镜像）。

```sh
cd apps/android
export JAVA_HOME=/path/to/jdk-21
./gradlew :shared:test :app:assembleDebug
```

产物：`apps/android/app/build/outputs/apk/debug/app-debug.apk`。

发布构建（R8 + 资源收缩）：

```sh
cp apps/android/keystore.properties.example apps/android/keystore.properties
# 填入 release.jks 路径与口令（keystore.properties 已被 .gitignore 忽略）
cd apps/android
./gradlew :shared:test :app:assembleRelease
```

没有 `keystore.properties` 时 `assembleRelease` 仍可构建，但产物未签名（用于 CI 验证 R8）。

> 构建校验务必使用 `echo EXIT=${PIPESTATUS[0]}`：管道会吞掉 Gradle 退出码，曾两次造成“误判成功”。

## 跨端归档（核心）

- 导出/导入统一使用 **官方 chat-demo 的 Portable v3**：`manifest.json` 的 `export_format_version` 固定为 `3`。
- 本项目扩展（模式、创作预设、体裁、温度、长期记忆、置顶）放在会话 JSON 的 `x_deepseek_chatbot` 对象中；官方 chat-demo 会忽略该对象。
- 详见 [Portable v3 契约](docs/archive-portable-v3.md) 与 [Android 实施方案](docs/native-android-plan.md)。
- 官方消费端 App/网页目前只有导出、没有导入入口；第三方文件无法直接导入官方消费端。官方侧导入目标是 **官方 chat-demo / DSH**。

## 安全与隐私

- API Key 只保存在本机：Web 用 `localStorage`，Android 用 Android Keystore AES-GCM 加密；不进入归档、日志、分享。
- 会话与附件默认只在本机；使用搜索/文件/语音时相应内容会发给你配置的 DeepSeek API。
- 系统备份：云备份只带会话与设置，换机迁移带全会话+附件；卸载前请用「导出全部会话」保存完整数据。
- 隐私说明见 [PRIVACY.md](PRIVACY.md)；发现安全问题请见 [SECURITY.md](SECURITY.md)。

## 参与

- Bug/功能建议：[GitHub Issues](https://github.com/citynanflower/deepseek-chatbot/issues)
- 讨论：[GitHub Discussions](https://github.com/citynanflower/deepseek-chatbot/discussions)
- 贡献指南：[CONTRIBUTING.md](CONTRIBUTING.md)
- 工作纪律与代码约定：[AGENTS.md](AGENTS.md)

## 许可证

代码采用 **MIT**（Web 基础来自 [deepseek-ai/chat-demo](https://github.com/deepseek-ai/chat-demo)，MIT）。第三方依赖见 [THIRD-PARTY.md](THIRD-PARTY.md)。

**注意**：Android 端仍保留少量官方公开协议文本、13 个通用几何图标与鲸鱼品牌图形，**不在 MIT 授权范围内**；Web 已移除官方字标，改用自有 WhaleMark。公开前按 [资产来源与开源合规清单](docs/asset-provenance.md) 处理。DeepSeek 名称与鲸鱼图形为 DeepSeek 品牌标识，本项目不声称获得其商标授权。

## 免责声明

本项目为非官方开源客户端，不提供任何形式的官方支持或服务保证；使用 DeepSeek API 产生费用与合规责任由使用者自行承担。请遵守 DeepSeek 服务条款与当地法律法规。
