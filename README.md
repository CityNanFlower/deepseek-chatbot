# DeepSeek ChatBot（非官方）

> 基于 DeepSeek API 的本地优先客户端：**Web（桌面/平板浏览器）** + **Android 原生 App**。  
> 本项目与深度求索公司无关联；「DeepSeek」仅作描述性使用。BYOK：只使用你自己的 API Key，不代登录、不建号、不上传 Key。

## 仓库结构

```text
apps/
  web/          React + TypeScript + rspack 的 Web 客户端（桌面/平板为主）
  android/      Kotlin + Jetpack Compose 的原生 Android App（开发中）
contracts/      跨端契约：Portable v3 会话归档、分享 payload、golden fixtures
docs/           设计/API/决策/任务/原生方案
```

## 分工（重点）

- **Web**：桌面/平板浏览器打开链接的场景优先。保留完整文字聊天、模式/预设、搜索、附件、上下文管理器、用量、导入导出、分享、朗读、桌面快捷键；**不提供语音通话**（语音通话是 App 原生能力）。
- **Android App**：移动端完整形态，包含实时语音通话、震动反馈、相机/文件、系统分享、离线本地库、Keystore 加密、前台通话服务。
- 手机浏览器打开 Web 时是**轻量回退**：文字聊天/历史/导入导出/分享可用，不追求与 App 功能对齐。

## 开发

### Web

```sh
cd apps/web
pnpm install
pnpm dev      # http://localhost:8090
pnpm check    # type + lint
pnpm build
```

### Android

需要 Android SDK 36 + **JDK 21**（JDK 25 / JBR 25 会在 Kotlin 脚本编译阶段失败）。仓库已带 Gradle wrapper（腾讯镜像）。

```sh
cd apps/android
export JAVA_HOME="D:/deepseek-chatbot/.tools/jdk21/jdk-21.0.13+9"   # 本机临时工具链，已 gitignore
./gradlew :shared:test :app:assembleDebug
```

产物：`apps/android/app/build/outputs/apk/debug/app-debug.apk`。

## 跨端归档（核心）

- 导出/导入统一使用 **官方 chat-demo 的 Portable v3**：`manifest.json` 的 `export_format_version` 固定为 `3`。
- 本项目的扩展（模式、创作预设、体裁、温度、长期记忆、置顶）放在会话 JSON 的 `x_deepseek_chatbot` 对象中；官方 chat-demo 会忽略该对象。
- 详见 [Portable v3 契约](docs/archive-portable-v3.md) 与 [Android 实施方案](docs/native-android-plan.md)。
- 官方消费端 App/网页目前只有导出、没有导入入口；第三方文件无法直接导入官方消费端。官方侧导入目标是 **官方 chat-demo / DSH**。

## 安全与隐私

- API Key 只保存在本机：Web 用 localStorage，Android 用 Android Keystore AES-GCM 加密；不进入归档、日志、分享。
- 会话与附件默认只在本机；使用搜索/文件/语音时相应内容会发给你配置的 DeepSeek API。
- 发现安全问题请见 [SECURITY.md](SECURITY.md)。

## 许可证

MIT（Web 基于 [deepseek-ai/chat-demo](https://github.com/deepseek-ai/chat-demo)，MIT）。第三方依赖见 [THIRD-PARTY.md](THIRD-PARTY.md)。
