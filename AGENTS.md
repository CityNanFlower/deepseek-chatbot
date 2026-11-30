# Engineering guide

**English** | [简体中文](AGENTS.zh-CN.md)

This is a short guide for coding agents and contributors. It describes the rules that keep the two clients consistent. Internal design and decision notes are not published; this file is the public engineering reference.

## Product boundaries

- Unofficial, BYOK client for the DeepSeek API. The app does not log in for the user, create API keys, or resell API access.
- Web targets desktop and tablet; mobile browsers are a lightweight fallback. Android is the native app.
- There is no desktop-native build and no autonomous agent loop. One user turn, one model response, plus rendering for server-side tools.
- Android owns voice calls, haptics, camera, system share and offline storage. Web must not add a voice-call entry.

## Repository layout

```text
apps/web        React + TypeScript + rspack
apps/android    Kotlin + Jetpack Compose
  app/          Activity, Compose UI, platform APIs
  shared/       portable archive, API/SSE, context budget, models, session tree
contracts/      exchange formats and golden fixtures
docs/           Portable v3 contract and asset provenance
```

Put pure logic that can be unit-tested in `shared/`. Platform APIs belong in `app/`. Page-specific UI state stays near its screen; don't add new global singletons or pile more responsibilities into `ChatViewModel`.

## Non-negotiables

1. **BYOK:** never log, archive, share or upload API keys. Web stores the key in `localStorage`; Android encrypts it with Keystore and excludes it from backup and device transfer.
2. **Archive contract:** Portable v3 only (`export_format_version: 3`). Project extensions go under `x_deepseek_chatbot`. Do not write v4.
3. **API facts:** v4-pro has no vision. DeepSeek's extended web tools are flash-only; expert mode uses the standard `web_search`. Preserve `reasoning_content` and `signature` when a tools turn is sent back. `latest_reminder` is flash-only.
4. **Context overflow:** preflight, compact and degrade. Never silently truncate history.
5. **License:** MIT. Do not copy AGPL code. Do not add assets without a clear license; trademarked artwork is not accepted.
6. **Release behavior:** no secrets in builds or logs; release APKs are signed; R8 mapping files stay private.

## State and protocol

- One request builder: `buildMessageRequest`. Do not assemble requests in UI, voice or share code.
- `ChatUiState` changes go through the streaming/finish paths. Composables read state and emit events; local UI state stays in `remember`.
- New messages set `parent_id` and update the selected leaf. Switching versions only changes selection; it does not copy messages.
- Preserve history verbatim where the API requires it (`signature`, `server_tool_use`, `reasoning_content`). Don't insert timestamps or random IDs into the history prefix; it breaks KV-cache reuse.
- Retry policy: no retry for 400/401/402/422; exponential backoff for 429/5xx/network errors; context-400 goes through compaction/degradation.

## UI and i18n

- All user-visible strings go through `tr()` / the i18n tables. Dynamic strings use a template key plus `.format(...)`.
- Locations and user content stay in their original language.
- New pages define empty, loading and error states.
- Prefer design tokens (`DsTokens`, theme colors) over magic numbers. Verify dark mode.
- Touch targets ≥ 48dp; icon-only buttons need an accessible name. Respect reduced-motion settings.
- Icons should be project-owned or MIT-licensed. Update `THIRD-PARTY.md` and `docs/asset-provenance.md` for anything new.

## Tests and builds

- Core logic (context budget, summarisation, tree traversal, pricing, archive codec) needs a `shared` unit test.
- Bug fixes include a minimal reproduction or regression test; "fixed" alone is not enough.
- Web: `cd apps/web && pnpm check && pnpm build`.
- Android: `cd apps/android && ./gradlew :shared:test :app:assembleDebug`. Use JDK 21 and Android SDK 36.
- Check the process exit code, not only the last log line. Piping Gradle output can hide its status.
- Release: `:shared:test :app:assembleRelease` (R8 + resource shrinking). Keep `keystore.properties` and `*.jks` out of git.

## Branches, pull requests and releases

- `main` should always build. Work on short branches: `feat/*`, `fix/*`, `chore/*`, `docs/*`.
- One logical change per commit/PR. Mention what changed, why, and how it was verified.
- `main` is protected: i18n, secret scan and Web checks must pass; force pushes and deletions are blocked. Android tests + debug build are required when Android code changes.
- Verify Android changes on a physical device with a debug APK before proposing or cutting a release. Publish (tag / GitHub Release) only when the maintainer explicitly asks for a release.
- The app version has a single source: `apps/android/gradle/libs.versions.toml` (`appVersionName` / `appVersionCode`). Tag releases as `v<appVersionName>`; bump `appVersionCode` every release and never reuse it. CI rejects mismatched tags or APK metadata. Attach the signed APK and its `.sha256` to the GitHub Release.
- Release notes are user-facing and live in `docs/release-notes/vX.Y.Z.md`. Provide Chinese and English sections wrapped in `<!-- lang:zh -->` / `<!-- lang:en -->` markers, grouped under category headings (`新增功能` / `体验优化` / `问题修复` / `其他变更`, and `New features` / `Improvements` / `Bug fixes` / `Other changes`). The app shows the section matching its language. Do not include auto-generated changelog links, hashes, commit lists or code fences. CI rejects releases without valid notes.
- Archive local builds with `python apps/android/tools/archive_apk.py` (writes git-ignored `dist-local/`); Gradle output is overwritten on every build. `dist/` is reserved for official CI-built release APKs — never put local test builds there.
- Keep the R8 mapping file private; publish it separately only if you intentionally support symbolicating user crash reports.
