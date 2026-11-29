# Third-party notices

**English** | [简体中文](THIRD-PARTY.zh-CN.md)

## Web

- The web client started from [deepseek-ai/chat-demo](https://github.com/deepseek-ai/chat-demo), MIT.
- React, rspack, TypeScript, zustand, idb, katex, mermaid and prismjs remain under their own licenses (MIT/Apache-2.0 etc.). See `apps/web/package.json` and the lockfile.
- The body font **Inter** (`apps/web/src/assets/fonts/*.woff2`) is licensed under SIL Open Font License 1.1.
- The official DeepSeek wordmark has been removed from the web client; it now uses the project's own WhaleMark. The Android app still includes a whale mark for the welcome screen/icon.

## Android

- Kotlin, Jetpack Compose, AndroidX, OkHttp, kotlinx.coroutines, kotlinx.serialization and Coil are used under Apache-2.0/MIT and related licenses.
- The Android project follows a thin-shell + shared Kotlin core + platform-layer structure. No source code from the AGPL reference client was copied; only architectural ideas were used. If code from that project is ever added, it must be recorded here and the project relicensed under AGPL-3.0.

## Assets outside the MIT grant

- Earlier revisions contained a small number of assets that required additional licensing or trademark review. They have been removed or replaced; the current repository does not reference them. The full inventory and history are in [docs/asset-provenance.md](docs/asset-provenance.md).
- Still retained and **not covered by MIT**: DeepSeek's public agreement texts (offline copies in the app, with official links), 13 generic geometry icons, and a whale mark. Copyright/trademark remains with the original owner.
- "DeepSeek" and the whale logo are brand assets. The MIT license does not grant trademark rights. This is an unofficial client; the name "ChatBot for DeepSeek" is descriptive only.

## API

Use of the DeepSeek API is governed by DeepSeek's terms. This project does not provide login, resell API access, or host user keys.
