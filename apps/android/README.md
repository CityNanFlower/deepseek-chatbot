# Android app

**English** | [简体中文](README.zh-CN.md)

Native Android client, written in Kotlin with Jetpack Compose. The signed APK is published on GitHub Releases; the version number lives only in `gradle/libs.versions.toml` (`appVersionName` / `appVersionCode`).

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

### Local archive

`gradle` overwrites the APK in place on every build. To keep older builds, archive them into the repo-root `dist-local/` (git-ignored) with version, build time and git SHA in the filename; `dist/` is reserved for official CI-built release APKs:

```sh
python apps/android/tools/archive_apk.py                 # release first, then debug
python apps/android/tools/archive_apk.py --variant debug # explicit variant
python apps/android/tools/archive_apk.py --keep 5        # keep the 5 most recent per variant
```

Each archive also gets a `.sha256` file. Releasing requires bumping `appVersionCode` and tagging `v<appVersionName>`; CI rejects a tag that does not match the version source or an APK whose metadata differs from it.

## Rules

- The archive format is Portable v3; project extensions go under `x_deepseek_chatbot`.
- API keys use Android Keystore AES-GCM and never enter logs or exports.
- Don't copy AGPL source; this project is MIT.
- Don't add assets without a clear license or with trademark risk. Chip animations are project-owned Compose code.
- Voice calls are Android-only; Web does not expose them.
