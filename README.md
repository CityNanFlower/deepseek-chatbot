# ChatBot for DeepSeek

**English** | [简体中文](README.zh-CN.md)

[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
[![Latest release](https://img.shields.io/github/v/release/CityNanFlower/deepseek-chatbot?label=release)](https://github.com/CityNanFlower/deepseek-chatbot/releases)

An unofficial, local-first client for the DeepSeek API. It ships as a web app for desktop and tablet, and as a native Android app.

Bring your own API key (BYOK). The app does not create accounts, proxy requests, or upload your key to a developer server.

> Not affiliated with DeepSeek. The name is used only to describe the service this client connects to.

## What it does

- Streaming chat with reasoning, web search, stop/regenerate, and branch switching.
- Three modes: Speed, Expert and Create. Create adds presets, genres and sampling temperature.
- Context manager with auto-compaction, long-term memory and token budgets — follow mode, fixed 32K/64K/128K/256K, or a custom 16K–512K window.
- Image and document attachments, share cards, Markdown export, and read-aloud.
- Portable v3 archive import/export, compatible with the official `chat-demo`.
- Android extras: continuous voice calls, haptics, Android Keystore encryption, and backup rules that keep the API key out of cloud backups.

## Download

- **Android:** [latest APK](https://github.com/CityNanFlower/deepseek-chatbot/releases/latest) (Android 8.0 / API 26 or newer).
- **Web:** [citynanflower.github.io/deepseek-chatbot](https://citynanflower.github.io/deepseek-chatbot/).

The web build is desktop/tablet-first. Mobile browsers support text chat, history, import/export and sharing; voice calls are Android-only.

## Screenshots

### Web

![Chat interface](docs/screenshots/readme-chat.png)

*Chat, reasoning and branch actions, with demo data.*

![Context manager](docs/screenshots/readme-context.png)

*Context manager: per-chat usage and budget profiles.*

### Android

<p align="center">
  <img src="docs/screenshots/readme-android-list.png" alt="Android conversation list" width="280">
  <img src="docs/screenshots/readme-android.png" alt="Android chat" width="280">
  <img src="docs/screenshots/readme-android-context.png" alt="Android context and memory" width="280">
</p>

*Conversation list with Chinese and English demo titles; chat and the context/memory screen.*

## Getting started

1. Create an API key at [platform.deepseek.com/api_keys](https://platform.deepseek.com/api_keys).
2. Open **Settings → Account**, paste the key, and save.
3. Pick a mode and start a conversation.

Requests go directly from your device to the DeepSeek API with your key. Usage is billed by DeepSeek, not by this project.

## Build

**Web** (Node 24+ / pnpm):

```sh
cd apps/web
pnpm install
pnpm dev      # http://localhost:8090
pnpm check    # type + lint + i18n
pnpm build
```

**Android** (JDK 21 + Android SDK 36):

```sh
cd apps/android
export JAVA_HOME=/path/to/jdk-21
./gradlew :shared:test :app:assembleDebug
```

Release builds use R8 and resource shrinking. Signing config is read from the git-ignored `apps/android/keystore.properties`; without it the release APK is unsigned and intended for CI verification only.

## Project layout

```text
apps/web        React + TypeScript + rspack
apps/android    Kotlin + Jetpack Compose
contracts       Portable v3 archive fixtures and share payload
docs            Design notes, API facts and decisions
```

## Privacy

The API key and your conversations stay on your device. Web stores the key in `localStorage`; Android encrypts it with Android Keystore. Exported archives contain conversations and image attachments, not the key, settings or non-image files.

Read [PRIVACY.md](PRIVACY.md) for details, including the timezone lookup and update check.

## Contributing

Issues and pull requests are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) first. For security reports, use GitHub's private vulnerability reporting instead of a public issue.

## License

MIT. The web client started from the MIT-licensed [deepseek-ai/chat-demo](https://github.com/deepseek-ai/chat-demo). Third-party dependencies and brand assets are listed in [THIRD-PARTY.md](THIRD-PARTY.md).

The Android app still includes a small number of assets that are **not covered by MIT** (official agreement texts, a whale mark and 13 generic icons). See [docs/asset-provenance.md](docs/asset-provenance.md) for the current inventory. "DeepSeek" and the whale logo are trademarks of their owner; this project claims no trademark rights.

## Disclaimer

This is an unofficial client provided as-is. There is no official support or warranty. API costs, account compliance and the consequences of what you send are your responsibility.
