# Security

**English** | [简体中文](SECURITY.zh-CN.md)

## Supported versions

- Current release line: **0.1.x** (Android / Web).
- Security fixes land in the latest release. Older versions are not guaranteed to receive backports.

## Reporting a vulnerability

- Use GitHub **Private vulnerability reporting / Security Advisories** in the Security tab. Do not open a public issue.
- Never include API keys, full conversations, personal data or private screenshots.
- Include the version, platform, reproduction steps and impact; a minimal reproduction helps.
- We will acknowledge as soon as possible. Please keep details private until a fix is released.

## API keys and credentials

- This is a BYOK client. You provide the key; the app does not log in for you, register accounts, or upload keys.
- **Web:** the key is stored in browser `localStorage`. It is not written to exports, share cards or logs.
- **Android:** the key is encrypted with Android Keystore (AES-256-GCM) and stored in a separate `deepseek-secret.xml`:
  - that file is excluded from cloud backup and device transfer;
  - the Keystore key itself is not backed up;
  - if decryption fails after a restore, the app deletes the ciphertext and asks for the key again — it never falls back to plaintext;
  - the key is not included in archives, share cards, logs or crash reports.

## Local data and backups

- Conversations, attachments and settings stay on your device. There is no developer-run sync server.
- Portable v3 export contains conversations and image attachments only — no API key, settings or non-image attachment originals.
- Android backup rules:
  - cloud backup: conversations and settings only (attachments excluded);
  - device transfer: conversations, images and attachments (still no key ciphertext).
- Uninstalling removes local conversations; export them first if you need a copy.

## Network requests

- The app talks to the DeepSeek API configured by you (chat, search, files, speech, balance).
- **Timezone:** to align `latest_reminder` dates with the server, the app may try `ipapi.co`, `worldtimeapi.org` and `cloudflare.com` in order. Only the egress-IP timezone is read; no conversation content is sent. The result is cached in memory and falls back to the device timezone.
- Update checks use the GitHub Releases API and send no device or conversation data.
- There are no analytics, ads or crash-reporting SDKs. Search-result favicons are not fetched from third-party services; source icons are drawn locally.

## Logging

- API keys, request headers and full conversations are not logged.
- Some ROMs (for example Huawei/EMUI) suppress `Log.d`; diagnostics prefer persisted fields or local files instead of logcat.

## Dependencies and builds

- Release builds use R8 and resource shrinking. `keystore.properties` and `*.jks` are git-ignored.
- CI runs unit tests, builds and secret scanning; a detected key blocks the change.
