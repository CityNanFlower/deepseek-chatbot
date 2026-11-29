# Android app

**English** | [简体中文](README.zh-CN.md)

Native Android client, written in Kotlin with Jetpack Compose. The signed APK is published on GitHub Releases; the version number lives only in `app/build.gradle.kts`.

## Modules

```text
app/      Activity, Compose UI, theme, permissions, SAF/share entry points
shared/   Portable v3 archive, API/SSE, context budget, models, session tree
```

## Build

Use JDK 21 and Android SDK 36. Newer JDKs (including Android Studio's bundled JBR 25) can fail while compiling the Kotlin build scripts.

```sh
export JAVA_HOME=/path/to/jdk-21
cd apps/android
./gradlew :shared:test :app:assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Rules

- The archive format is Portable v3; project extensions go under `x_deepseek_chatbot`.
- API keys use Android Keystore AES-GCM and never enter logs or exports.
- Don't copy AGPL source; this project is MIT.
- Don't add assets without a clear license or with trademark risk. Chip animations are project-owned Compose code.
- Voice calls are Android-only; Web does not expose them.
