# 打包成 Native 应用：可行性评估（2026-11-17）

结论：**可行，而且不是只能做安卓。** 当前项目是纯静态 Web（`pnpm build` 产物在 `dist/`）+ 直连 DeepSeek API，没有后端依赖，最适合用 **Capacitor** 包一层系统 WebView；桌面端用 **Tauri** 或 Electron。只有「完全原生重写」才需要几个月，本项目不需要。

## 1. 推荐路线

| 目标               | 方案                             | 难度                 | 说明                                                                        |
| ------------------ | -------------------------------- | -------------------- | --------------------------------------------------------------------------- |
| Android            | **Capacitor 7** + Android Studio | 低（1–3 天）         | 复用现有 `dist/`；补麦克风权限、返回键、文件/分享插件即可                   |
| iOS                | **Capacitor 7** + Xcode          | 中（3–7 天，需 Mac） | 必须有 macOS + Xcode + Apple Developer（$99/年）；WKWebView 有音频/存储差异 |
| Windows/macOS 桌面 | **Tauri 2**（推荐）或 Electron   | 低–中（2–4 天）      | Tauri 用系统 WebView，体积小；Electron 更成熟但包体大                       |
| 纯 PWA             | 现有站点                         | 最低                 | 可安装到桌面/主屏，但没有系统权限与商店分发                                 |

建议顺序：**PWA（已可用）→ Capacitor Android → Tauri 桌面 → Capacitor iOS（有 Mac 后）**。

## 2. 现有功能在 WebView 里的情况

- **API 直连**：`fetch` 到 `https://api.deepseek.com` 在 WKWebView / Android WebView 中可用（服务端 CORS 已实测）；若遇到 WebView CORS 差异，用 `CapacitorHttp` 代理请求。
- **麦克风 / 语音通话**：
  - **产品限制**：当前语音通话只在移动端布局提供（≥768px 桌面入口已移除，`openVoiceCall` 直接 no-op）；桌面壳只保留文字聊天。若将来放开，下面的权限/技术链路同样适用。
  - Android：`RECORD_AUDIO` 权限 + 运行时申请；WebView 需 `onPermissionRequest` 放行。
  - iOS：`Info.plist` 加 `NSMicrophoneUsageDescription`；WKWebView 的 `getUserMedia` 需要 iOS 14.3+，且页面必须是安全上下文（Capacitor 的 `https://localhost` 满足）。
  - `AudioContext` 仍需用户手势解锁：本项目已在打开通话时 `primeVoiceAudio()`，可直接复用。
- **IndexedDB / localStorage**：WebView 内可用，但 iOS 可能在存储压力下清理；长期记忆/会话建议后续迁到 `@capacitor/filesystem` 或 SQLite（可选，不影响 v1）。
- **导出 ZIP / 分享图片**：WebView 的 `<a download>` 与 Web Share 支持不稳定；用 `@capacitor/filesystem` + `@capacitor/share` 替代下载/分享路径。
- **文件选择 / 拍照**：`input[type=file]` 在多数 WebView 可用；更稳的是 `@capacitor/camera` + `@capacitor/filesystem`。
- **安全区 / 状态栏 / 键盘**：`@capacitor/status-bar`、`@capacitor/keyboard`（Android `adjustResize`）、CSS `env(safe-area-inset-*)` 已部分使用。
- **返回键**：Android 物理返回键通过 `@capacitor/app` 的 `backButton` 事件映射到现有 `backOneLevel` / Esc 分层栈，保证与网页一致。
- **后台与来电**：语音通话需要保持屏幕常亮/音频会话配置（`@capacitor-community/keep-awake`，iOS `AVAudioSession` 类别）；这是原生壳层的主要额外工作。
- **API Key 安全**：仍是 BYOK，key 存 WebView localStorage；原生层可用 Keychain/Keystore 加密存储（后续增强）。

## 3. 各平台工作量拆解

### Android（Capacitor）

1. `npx cap add android`，把 `dist/` 配为 `webDir`。
2. Manifest 加 `RECORD_AUDIO`、`INTERNET`；WebView 权限回调放行麦克风。
3. 返回键 → `backOneLevel`；状态栏/安全区；文件导出与分享换成插件。
4. 真机验证：语音通话（回声/打断）、后台恢复、文件选择、ZIP 导出。
5. 打包 AAB（Play Console $25 一次性）或直接 APK 侧载。

### iOS（Capacitor）

1. 需要 Mac + Xcode；`npx cap add ios`。
2. `Info.plist`：麦克风描述、ATS（HTTPS 已满足）、后台音频（如需要）。
3. WKWebView 验证：`getUserMedia`、AudioContext 解锁、IndexedDB 持久化、文件分享。
4. TestFlight 内测 → App Store 审核（BYOK 客户端需写清非官方声明与隐私政策）。

### Windows/macOS（Tauri 2）

1. `pnpm build` 后把 `dist/` 作为前端资源；Tauri 用 WebView2/WKWebView。
2. 麦克风权限（Windows 隐私设置）、全局快捷键可选、文件保存对话框。
3. 语音通话在桌面 WebView 中与浏览器一致；需确认系统音频设备切换与回声消除。
4. 产出 MSI/DMG；体积远小于 Electron。

## 4. 不建议的路线

- **React Native 重写**：UI/流式渲染/IndexedDB/语音链路全部重做，数月级，收益低。
- **Flutter 重写**：同上，且现有 Web 资产无法复用。
- **Electron 作为移动端**：不支持；Electron 只适合桌面。

## 5. 结论

- 安卓端最容易，1–3 天可出可安装包。
- iOS 不是「做不了」，而是需要 Mac + 开发者账号；Capacitor 路线 3–7 天可出 TestFlight。
- Windows 桌面用 Tauri 2–4 天可出安装包；macOS 需要 Mac 签名/公证。
- 当前 Web 端已经具备 PWA 能力，先作为零成本分发方式保留；原生壳主要补「麦克风权限、返回键、文件导出、后台音频、安全存储」这几件事。
