# Android App

[English](README.md) | **简体中文**

Kotlin + Jetpack Compose 原生 Android 客户端。签名 APK 发布在 GitHub Releases；版本号只写在 `app/build.gradle.kts`。

## 模块

```text
app/      Activity、Compose UI、主题、权限、SAF/分享入口
shared/   Portable v3 归档、API/SSE、上下文预算、模型、会话树
```

## 构建

使用 JDK 21 和 Android SDK 36。更新版本的 JDK（包括 Android Studio 自带的 JBR 25）可能在编译 Kotlin 构建脚本时失败。

```sh
export JAVA_HOME=/path/to/jdk-21
cd apps/android
./gradlew :shared:test :app:assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。

## 规则

- 归档只用 Portable v3；项目扩展放 `x_deepseek_chatbot`。
- API Key 使用 Android Keystore AES-GCM，不进日志和导出。
- 不复制 AGPL 源码；本项目采用 MIT。
- 不引入授权不清晰或带商标风险的资产；芯片动画为项目自有 Compose 代码。
- 语音通话仅 Android 提供，Web 不提供。
