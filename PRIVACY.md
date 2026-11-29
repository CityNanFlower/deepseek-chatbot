# Privacy

**English** | [简体中文](PRIVACY.zh-CN.md)

Effective: 2026-11-29

ChatBot for DeepSeek is an unofficial open-source client. This page explains what the app does with your data.

## 1. What we don't collect

- The maintainers do not run a server that collects user data.
- There are no analytics, ads, crash-reporting or profiling SDKs.
- No device identifiers, contacts, location history, clipboard contents or background activity are collected.

## 2. Data kept on your device

By default, the following stays on your device:

- Conversations, titles, branches and pinned state
- Attachments (images and documents)
- Settings (mode, font, language, TTS voice, etc.)
- Long-term memory summaries, usage totals and compaction events
- API key (Web: `localStorage`; Android: encrypted with Android Keystore AES-256-GCM and stored in a separate file)

On Android the encrypted key file is excluded from cloud backup and device-to-device transfer. Uninstalling removes local data; export your conversations first if you want to keep them.

## 3. Data sent to the DeepSeek API

Only when you actively use a feature, the following may be sent to the API you configured:

- Messages, system prompts and mode/preset parameters
- Images or documents you attach and send
- Search queries
- Recorded audio for speech recognition
- Text for speech synthesis
- Your API key when checking balance

DeepSeek processes this data under its [privacy policy](https://cdn.deepseek.com/policies/en-US/deepseek-privacy-policy.html) and [terms of use](https://cdn.deepseek.com/policies/en-US/deepseek-terms-of-use.html). This project cannot control that processing. Don't send information you don't want to leave your device.

## 4. Android permissions

| Permission | Purpose | When it is used |
|---|---|---|
| Microphone | Voice input / live voice calls | Only while holding to talk or in a call |
| Photos/media | Attach images | Only when opening the picker |
| Notifications | Foreground service notice for voice calls | Only during a call |
| Network | DeepSeek API and update checks | Normal app use |

Denying a permission does not affect text chat; the related voice/image feature will be unavailable.

## 5. Sharing and export

- Share cards are rendered on your device and are not uploaded.
- Exported ZIP archives contain conversations and image attachments only — no API key, settings or non-image attachments.
- If you send a share card or export to a third party, that is your choice and your responsibility.

## 6. Timezone lookup and update checks

- **Timezone:** to align `latest_reminder` dates with the server, the app may try `ipapi.co`, `worldtimeapi.org` and `cloudflare.com` in order, and only reads the timezone of your egress IP. No conversation content is sent. The result is cached in memory for the process and falls back to the device timezone on failure. These services will see your IP.
- **Updates:** the app calls the GitHub Releases API (`api.github.com`) to read the latest version, release notes and download link. No conversations, keys or device identifiers are sent.

## 7. Children and minor mode

The app does not knowingly collect data from children. Android's optional Minor Mode only adjusts local behaviour and content hints; it does not change the data flows above.

## 8. Deleting data

- Delete one conversation or all conversations in the app.
- Uninstalling the Android app clears local data (except system backups).
- On the web, clear site data / `localStorage` to remove the stored key and settings.

## 9. Changes and contact

Changes to this page appear in the repository history. For privacy questions, open a GitHub Issue or use Security Advisories. Never post your API key or full conversations publicly.
