# ChatBot for DeepSeek

[English](README.md) | **简体中文**

[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
[![Latest release](https://img.shields.io/github/v/release/CityNanFlower/deepseek-chatbot?label=release)](https://github.com/CityNanFlower/deepseek-chatbot/releases)

一个非官方的 DeepSeek API 客户端，数据优先保存在本机。提供桌面/平板用的 Web 版和原生 Android App。

使用自己的 API Key（BYOK）：应用不代注册、不代理请求，也不会把 Key 上传到开发者服务器。

> 本项目与深度求索公司无关联；「DeepSeek」仅用于说明所连接的服务。

## 主要功能

- 流式对话、深度思考、智能搜索、停止/重新生成、回答分支切换。
- 极速 / 专家 / 创作三种模式；创作模式支持预设、体裁和采样温度。
- 上下文与记忆：自动压缩、长期记忆、token 预算（跟随模式、32K/64K/128K/256K、自定义 16K–512K）。
- 图片/文档附件、分享卡片、Markdown 导出、消息朗读。
- Portable v3 归档导入导出，兼容官方 `chat-demo`。
- Android 额外支持：实时语音通话、震动反馈、Keystore 加密、云备份排除 API Key。

## 下载

- **Android**：[最新 APK](https://github.com/CityNanFlower/deepseek-chatbot/releases/latest)（Android 8.0 / API 26 及以上）。
- **Web**：[citynanflower.github.io/deepseek-chatbot](https://citynanflower.github.io/deepseek-chatbot/)。

Web 以桌面/平板为主；手机浏览器支持文字聊天、历史、导入导出和分享，不提供实时语音通话。

## 界面

### Web

![对话界面](docs/screenshots/readme-chat.png)

*对话、深度思考和分支操作（演示数据）。*

![上下文与记忆](docs/screenshots/readme-context.png)

*上下文与记忆：按会话查看用量，切换预算档位。*

### Android

<p align="center">
  <img src="docs/screenshots/readme-android-list.png" alt="Android 对话列表" width="280">
  <img src="docs/screenshots/readme-android.png" alt="Android 对话界面" width="280">
  <img src="docs/screenshots/readme-android-context.png" alt="Android 上下文与记忆" width="280">
</p>

*对话列表包含中英文演示标题；对话页与上下文/记忆页展示用量和预算。*

## 开始使用

1. 在 [platform.deepseek.com/api_keys](https://platform.deepseek.com/api_keys) 创建 API Key。
2. 打开 **设置 → 账号管理**，粘贴 Key 并保存。
3. 选择模式，开始对话。

请求由你的设备携带 Key 直连 DeepSeek API，费用由 DeepSeek 按实际用量结算，本项目不收取费用。

## 构建

**Web**（Node 24+ / pnpm）：

```sh
cd apps/web
pnpm install
pnpm dev      # http://localhost:8090
pnpm check    # type + lint + i18n
pnpm build
```

**Android**（JDK 21 + Android SDK 36）：

```sh
cd apps/android
export JAVA_HOME=/path/to/jdk-21
./gradlew :shared:test :app:assembleDebug
```

Release 构建启用 R8 和资源收缩。签名配置从 gitignore 的 `apps/android/keystore.properties` 读取；没有该文件时产物未签名，仅用于 CI 验证。

## 仓库结构

```text
apps/web        React + TypeScript + rspack
apps/android    Kotlin + Jetpack Compose
contracts       Portable v3 归档 fixtures 与分享 payload
docs            设计、API 事实与决策记录
```

## 隐私

API Key 和会话默认只保存在本机。Web 使用 `localStorage`；Android 使用 Android Keystore 加密。导出的归档只包含会话与图片附件，不包含 Key、设置或非图片附件。

时区解析、检查更新等网络请求见 [PRIVACY.zh-CN.md](PRIVACY.zh-CN.md)。

## 参与贡献

欢迎提交 Issue 和 PR，请先阅读 [CONTRIBUTING.zh-CN.md](CONTRIBUTING.zh-CN.md)。安全问题请走 GitHub 私密漏洞报告，不要公开发 Issue。

## 许可证

代码采用 MIT。Web 基础来自 MIT 许可的 [deepseek-ai/chat-demo](https://github.com/deepseek-ai/chat-demo)。第三方依赖与品牌资产见 [THIRD-PARTY.zh-CN.md](THIRD-PARTY.zh-CN.md)。

Android 端仍有少量**不在 MIT 授权范围内**的资产（官方协议文本、鲸鱼标识和 13 个通用图标），清单见 [docs/asset-provenance.md](docs/asset-provenance.md)。「DeepSeek」名称与鲸鱼图形归其权利人所有，本项目不主张商标权。

## 免责声明

本项目是按「现状」提供的非官方客户端，不提供官方支持或担保。API 费用、账号合规以及发送内容带来的后果由使用者自行承担。
