# Native Android 应用工程方案（研究稿，待拍板）

日期：2026-11-17
目标：做一个**真正的原生 Android 应用**，优先保证语音通话/震动/长会话/导入导出的质量与流畅，而不是 WebView 套壳。本文只做技术研究与方案，**关键选项需用户拍板后开工**。

---

## 0. 结论摘要

1. **推荐技术栈：Kotlin + Jetpack Compose（Compose Multiplatform 结构）**，复用 `D:/whale`（鲸鱼）的工程骨架、Android 平台层经验与工具链；不采用 Flutter/RN/WebView 套壳。
2. **跨端归档以「官方 chat-demo v3」为唯一交换格式**：manifest 必须是 `export_format_version: 3`；我们自己的扩展字段放进 `x_deepseek_chatbot` 对象（官方导入器会忽略）。当前 Web 导出是 v4，**会被官方 chat-demo 拒绝**，需要同步改成 v3+扩展。
3. **官方消费端（App/网页）目前只有导出、没有导入**：官方弹窗明确写「可导出历史记录到其他 App 使用」。所以「我们导出的会话直接导入 DeepSeek 官方 App/网页」在官方未开放导入入口前**无法实现**；可保证的是：
   - 官方导出 ZIP → 我们的 Web/App（双向都支持）；
   - 我们的 Web/App 导出 → 官方 **chat-demo**（支持导入）与 DSH（配合迁移插件）；
   - 我们的 Web ↔ App 双向无损（含分支/记忆/模式等扩展）。
4. **分享方式推荐「本地分享 + 可选加密链接」双轨**：
   - 默认：系统分享面板（分享图 / Markdown / 单会话 ZIP），零后端、离线可用；
   - 可选：Cloudflare Worker + R2 存 AES-256-GCM 密文，密钥只在 URL `#fragment`，支持 7/30/永久 TTL 与 deleteToken 撤销，静态查看器解密回放。
   - 不建议「密文全塞 URL」的自包含链接（长会话 URL 会爆炸、无法撤销）。
5. 本机已具备 Android 原生开发条件：Android Studio + JBR、Android SDK 36、Pixel_8 模拟器、Flutter（备选）；需要一台真机做语音回声/震动验收。

---

## 1. 本机环境与可复用资产

### 1.1 已安装工具

| 工具           | 状态                                                                                                                                                         |
| -------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Android Studio | `D:/Android Studio/Android Studio`（JBR 25，可跑 Gradle）                                                                                                    |
| Android SDK    | `D:/Android/Sdk`，platforms 33–37、build-tools 34–36                                                                                                         |
| 模拟器         | `Pixel_8` AVD 可用；当前无真机连接                                                                                                                           |
| Gradle 缓存    | `D:/AndroidData/gradle`（含 compose-jb、caches）                                                                                                             |
| Flutter        | `D:/Dev/flutter` 3.47.5（备选，不推荐主路线）                                                                                                                |
| Node/pnpm      | v22 / 12（Web 端继续维护）                                                                                                                                   |
| 鲸鱼工程       | `D:/whale`：Kotlin 2.3.21 + AGP 8.13 + Compose Multiplatform 1.11.1；app/shared/desktopApp 三模块；有 release keystore、SAF/Keystore/语音/备份/更新/自检工具 |

> 注意：Flutter 的 Android 许可尚未全部接受（`flutter doctor` 提示），若选 Flutter 需先 `flutter doctor --android-licenses`。Kotlin 路线不依赖 Flutter。

### 1.2 鲸鱼工程可复用的经验（不是直接抄业务代码）

- **模块分层**：`app` 薄壳 + `shared/commonMain`（纯 Kotlin）+ `jvmSharedMain`（全部 Compose UI 与 JVM 数据层）+ `androidMain`（平台替身）。这套分层可直接照搬。
- **Android 平台能力**：`AndroidVoice.kt`（MediaRecorder/系统 TTS/MediaPlayer）、`VoiceInput.kt`（16k 单声道录音）、`AndroidKeystoreKeyProvider`（API Key AES-GCM）、SAF 导入导出、FileProvider/分享、更新检查、崩溃救援。
- **数据可靠性**：原子写（临时文件+rename+路径锁）、备份导出流式写、旧格式兼容、无密钥备份。
- **工程纪律**：版本目录单源、release 签名、`versionCode` 单调、每轮编译/文本/像素/截图验证、secret 扫描、提交只提交改动路径。
- **UI 工具**：`.tools/ui-smoke.py`、`.tools/scanline.py`、`.tools/crop.ps1`、`.tools/ui-preview/`；这套验收链可直接复用于新 App。
- **许可证提醒**：鲸鱼是 AGPL-3.0。若直接复制其源码到新项目，新项目需按 AGPL-3.0 分发（或由版权人明确重许可）。**建议只复用架构/模式，业务代码重新实现，保持新项目 MIT**；若接受 AGPL 可显著省工。

---

## 2. 技术栈选择

| 方案                         | 真实原生                          | 语音/震动                                                                | 复用现有资产                | 工作量 | 结论               |
| ---------------------------- | --------------------------------- | ------------------------------------------------------------------------ | --------------------------- | ------ | ------------------ |
| **Kotlin + Compose（推荐）** | ✅ 原生渲染/平台 API              | AudioRecord/AudioTrack/Vibrator 全部原生可控                             | 鲸鱼骨架、平台层、工具链    | 中     | **推荐**           |
| Flutter                      | ✅ 自绘引擎，非 WebView           | 插件成熟（record/just_audio/vibration），但回声/VAD 需自己写 native 通道 | 与鲸鱼经验不重叠            | 中     | 备选               |
| React Native                 | ✅ 原生组件，但大量 native module | 语音链路要写 native module                                               | 可复用部分 TS 协议/归档逻辑 | 中高   | 不推荐             |
| Capacitor/WebView            | ❌ 套壳                           | WebAudio/WebView 权限与后台限制多                                        | 可复用整个 Web 前端         | 低     | 不满足「真正原生」 |

**推荐 Kotlin + Compose Multiplatform 结构**，理由：

- 鲸鱼已验证 Kotlin 2.3.21 + Compose Multiplatform 1.11.1 + AGP 8.13 组合在本机可编译；
- 语音通话需要 AudioRecord/AudioTrack、AudioFocus、AcousticEchoCanceler、VibratorManager、前台服务，原生 Kotlin 控制力最强；
- 未来可把 `jvmSharedMain` 的 UI/数据层复用到 Windows 桌面，和 Web 端形成三端；
- Flutter 虽已安装，但语音回声/VAD/低延迟播放仍要写平台通道，且无法复用鲸鱼工程经验。

---

## 3. 目标架构

```
app/                     Android 薄壳：Activity、主题、启动、分享入口、权限入口
shared/
  commonMain/            纯 Kotlin：协议模型、SSE 解析、请求组装、token/预算、
                         归档 schema（官方 v3 + 扩展）、导入导出纯逻辑、记忆/摘要
  jvmSharedMain/         Compose UI + ViewModel/MVU + Repository + OkHttp SSE +
                         ZIP/加密/分享 payload（Android 与未来桌面共用）
  androidMain/           AudioRecord/AudioTrack/VAD、TTS、震动、Keystore、
                         SAF、FileProvider、分享 Intent、前台服务、通知、权限
```

数据层建议：

- **SQLite（SQLDelight 或 Room KMP）** 存 sessions/messages/attachments/settings；比每会话 JSON 更适合长会话、分支、搜索、事务。
- 附件复制到 app 私有目录（`files/attachments/<id>`），保留原始 MIME/文件名；图片进归档，非图片仅元数据（与官方一致）。
- API Key：Android Keystore AES-GCM 加密；不导出、不备份、不进日志。
- 设置：DataStore/`SharedPreferences` 加密？非密钥设置可普通存储；语音/震动/预算等按现有 Web schema。

### 3.1 核心功能对齐清单

- 三模式（极速/专家/创作）、预设/体裁/温度、深度思考开关、智能搜索；
- SSE 流式回答、思考块、搜索/阅读链接工具块、引用、停止/继续、重新生成、编辑、分支版本；
- 附件上传（Files API）、图片 vision、文档解析/OCR（后续 #7）；
- 上下文管理器（token 估算/预算档位/长期记忆/自动整理/上下文卡片）；
- 用量面板（input/output/cache、费用估算）；
- 语音输入、朗读、**实时语音通话**（连续聆听/VAD/打断/句级 TTS/情景）；
- 震动反馈（VibratorManager + HapticFeedbackConstants，按语义分级）；
- 导入导出（官方 v3 / 本应用扩展）、分享（本地+加密链接）、设置/备份；
- 深色/浅色、字号缩放、Edge-to-edge、预测性返回、无障碍。

---

## 4. 跨端归档（最核心，必须一次定死）

### 4.1 事实核对

- 官方 chat-demo 的 `EXPORT_FORMAT_VERSION = 3`，`checkManifest` **只接受 3**；v4 会报 `backupInvalidVersion`。
- 官方 `readSessionFile` 只读取已知字段并返回新对象，**会话顶层的未知字段会被忽略**；因此「v3 manifest + 扩展字段」可被官方 chat-demo 正常导入。
- 官方消费端 App/网页**没有导入入口/API**，只支持导出；官方导出 ZIP 也是 v3 格式。
- 我们当前 Web 导出 `EXPORT_FORMAT_VERSION = 4`（含 mode/memory 等）；**官方 chat-demo 会拒绝**。必须改成 v3+扩展。

### 4.2 统一交换格式：Portable v3

- `manifest.json`：`{"export_format_version": 3}`。
- 条目顺序与官方一致：`manifest.json` → `chat_sessions/*.json` → `chat_session_index.json` → 图片；`user.json` 可缺省/忽略。
- 会话 JSON：官方 v3 字段原样；我们的扩展放在**单一命名空间对象**：

  ```json
  "x_deepseek_chatbot": {
    "version": 1,
    "mode_id": "create",
    "create_model": "deepseek-flash",
    "preset": { "id": "...", "name": "...", "system": "..." },
    "genre_id": "novel",
    "temperature": 0.9,
    "memory": "……",
    "pinned": true
  }
  ```

  - 官方导入器忽略该对象；
  - 我们自己的 Web/App 读取它；旧 v4 顶层字段继续兼容读取；
  - 官方 chat-demo 重新导出后扩展会丢失（预期）。

- 不增加额外 ZIP 条目（降低官方导入器未知条目风险）。
- 图片：沿用官方 `FILE` 片段 + `export_path`；文件名做 NFC/路径安全处理；只打包图片原件，非图片附件仅元数据。
- 分支/版本：`parent_id` + `current_message_id` 原样；导入端按官方规则还原。
- 思考/搜索/工具：映射到官方 `THINK`/`TOOL_SEARCH`/`TOOL_OPEN`/`TOOL_FIND`/`READ_LINK`/`CONTENT_RISK` 片段；签名/usage 明细不保证往返（官方格式本身不含）。
- 用量：写 `accumulated_token_usage`（input+cache+output 之和）；导入后可显示但无法恢复四项拆分。
- 时间：UTC RFC3339、Z 结尾；毫秒/微秒按官方解析。
- 禁止：API Key、设置、非图片附件原件。

### 4.3 导入/导出行为

| 方向                          | 行为                                                              |
| ----------------------------- | ----------------------------------------------------------------- |
| 官方 ZIP → Web/App            | 完整导入；扩展字段缺省（chat 模式/无记忆）                        |
| Web v4 / App v3 → Web/App     | 双向完整；v3 读扩展对象，v4 读顶层旧字段                          |
| Web/App → 官方 chat-demo      | 用 Portable v3；官方忽略扩展；图片/分支/搜索/思考保留             |
| Web/App → 官方消费端 App/网页 | **官方无导入功能，无法实现**；只能导出给用户备份/给官方 chat-demo |
| 官方 → DSH                    | 官方/DSH 自己的迁移插件；我们不承诺                               |

### 4.4 验收矩阵（必须全绿）

1. 官方真实导出 ZIP（含分支、搜索、思考、图片、`user.json`）→ Web → 再导出 → 官方 chat-demo 导入 → 内容/分支/图片一致。
2. Web/App 生成含扩展的 v3 → 官方 chat-demo 导入成功，扩展被忽略且不报错。
3. App ↔ Web 双向往返：标题、分支、模式、预设、温度、记忆、置顶、图片、工具片段不丢；时间/ID 稳定。
4. 旧 v4 Web 包 → App 导入（兼容）。
5. 损坏/超大/非 ZIP/缺 manifest/未知版本 → 明确错误，不破坏本地数据（先暂存再原子替换）。
6. 文件名含中文/空格/emoji、图片路径、重复导入（ID 冲突策略：替换 or 跳过；建议导入=覆盖全部，先备份）。
7. 官方 chat-demo 真机/浏览器导入实测（自动化上传 + 截图/快照核对）。

### 4.5 需要同步改 Web 端

- `EXPORT_FORMAT_VERSION` 改为 3；写入 `x_deepseek_chatbot` 扩展对象；保留读取 v4 顶层字段的兼容。
- 更新 `docs/history/README`、决策与测试；现有 v4 导出文件仍可导入。

---

## 5. 分享方式（待拍板）

| 方案                                        | 优点                                             | 缺点                                                | 建议           |
| ------------------------------------------- | ------------------------------------------------ | --------------------------------------------------- | -------------- |
| A. 本地系统分享（图片/Markdown/单会话 ZIP） | 零后端、离线、隐私最好、Android 分享面板原生体验 | 不是链接；接收方要文件                              | **默认必做**   |
| B. 加密链接（Cloudflare Worker + R2）       | 真链接、可撤销、TTL、E2E 加密、查看器美观        | 需部署/域名/成本；链接内容对 CDN 不可见但元数据可见 | **推荐可选做** |
| C. 密文全塞 URL `#fragment`                 | 无后端                                           | 长会话 URL 极长、无法撤销/TTL、浏览器限制           | 不推荐         |
| D. 仅分享图片                               | 已有，最稳                                       | 信息密度低、不可交互                                | 保留为快捷方式 |

**B 的设计要点**（若拍板）：

- 客户端生成 256-bit 随机密钥，AES-256-GCM 加密 JSON（含标题/消息/元数据）；密钥只放 URL `#k=...`，不上传。
- Worker：`POST /api/share` 存密文到 R2（随机 id、TTL、deleteToken 哈希）；`GET /s/:id` 返回静态查看器；`DELETE` 用 token 撤销。
- 查看器：WebCrypto 解密、只读渲染、移动端适配；不加载任何第三方脚本；CSP 严格。
- 附件：v1 只分享文本/图片（图片再加密后分片存 R2，带大小上限）；不分享 API Key/设置。
- 原生 App：生成/复制链接、系统分享、Custom Tabs 打开；本地保存 deleteToken，后续「我的分享」管理。
- 成本：Cloudflare 免费额度通常够个人使用；需要用户提供 Cloudflare 账号/域名（或用 workers.dev 子域）。

---

## 6. 原生语音通话与震动设计

### 6.1 语音链路

- **采集**：`AudioRecord`，16 kHz、单声道、16-bit PCM；`AcousticEchoCanceler` + `NoiseSuppressor`（设备支持时）；`AudioFocus` + `MODE_IN_COMMUNICATION`；前台服务 + 常亮 + 通知。
- **VAD**：本地能量/零率双阈值；预录 300ms；静音 900ms 断句；单段 30s；说话开始回调触发 barge-in。
- **ASR**：每段 PCM 编 WAV → `POST /v1/tools/asr`（≤120s/8MiB），非流式；识别结果进会话。
- **LLM**：OkHttp SSE，逐事件解析；默认 `thinking:false`；语音轮 system 尾注情景；支持打断取消。
- **TTS**：句级切分（跳过代码块）→ `POST /v1/tools/tts` PCM 24k → `AudioTrack` 流式写入；句间无缝；可被 barge-in 立即 stop/flush。
- **回声**：AEC + 播放时提高 VAD 阈值；外放场景真机调参；必要时在 TTS 播放时短暂抑制麦克风（会牺牲打断，作为兜底）。
- **UI**：Compose 流体球（Canvas/AGSL shader，低端机降级 CSS-like 渐变）；实时字幕；文字转录模式；浅/深主题；与 Web 相同的交互与文案。

### 6.2 震动

- `VibratorManager`（API 31+）/`Vibrator`（旧版）+ `HapticFeedbackConstants`；与 Web 端语义模式一一对应（tap/select/send/success/warning/error/longPress/receive/callStart/callEnd）。
- 设置项默认开；按系统设置/勿扰模式尊重；不支持的设备静默；震动强度可做 3 档（轻/标准/强）。
- 关键节点：发送、停止、长按、模式切换、语音开始/打断、通话接听/挂断、导入导出成功/失败。

---

## 7. 里程碑与工作量（粗估）

| 里程碑 | 内容                                                             | 估时                               |
| ------ | ---------------------------------------------------------------- | ---------------------------------- |
| M0     | 新工程骨架（Kotlin/CMP、Gradle、签名、CI、模拟器跑通）           | 2–3 天                             |
| M1     | 数据层 + 官方 v3 归档编解码 + 导入导出 + 跨端 golden tests       | 5–7 天                             |
| M2     | 聊天主链路（SSE/三模式/预设/搜索/附件/分支/停止续写）            | 7–10 天                            |
| M3     | 语音通话（AudioRecord/VAD/ASR/SSE/TTS/AudioTrack/打断/前台服务） | 7–10 天                            |
| M4     | 震动、设置、上下文管理器、用量、分享、图片/Markdown 导出         | 5–7 天                             |
| M5     | 分享加密链接（Worker+R2+查看器）                                 | 3–5 天                             |
| M6     | 真机调优/无障碍/性能/崩溃/发布（签名、隐私政策、商店物料）       | 5–7 天                             |
| 合计   |                                                                  | **约 34–49 人日**（不含 iOS/桌面） |

> 工作量按「真正的原生 + 跨端归档一次做对」估算；若直接复用鲸鱼 AGPL 代码可压缩 20–30%。

---

## 8. 风险与对策

1. **官方消费端无导入**：无法用第三方代码绕过；只能对齐官方 chat-demo/DSH。需用户确认接受。
2. **官方格式未来变更**：把归档编解码做成独立模块 + golden fixtures；版本检测与错误提示；保留 v4 兼容读取。
3. **语音回声/打断**：真机外放是最大变量；AEC/阈值/耳机检测；提供「耳机模式/外放模式」调试项。
4. **长会话性能**：SQLite + 分页 + LazyColumn；不要一次性渲染全部消息；流式节流。
5. **API Key 安全**：Keystore；不日志；不导出；截图/最近任务遮罩可选。
6. **Android 后台限制**：通话用前台服务 + 通知；Doze 下保持音频焦点；锁屏控制可选。
7. **应用商店合规**：BYOK、非官方声明、隐私政策、麦克风权限说明、内容安全（用户自担）。
8. **许可证**：鲸鱼 AGPL；新项目若复制代码需 AGPL。建议 clean-room 复用模式。

---

## 9. 待拍板

1. 技术栈：Kotlin Compose（推荐）/ Flutter / RN / WebView。
2. 归档：统一 Portable v3 + `x_deepseek_chatbot` 扩展（推荐）/ 保留 v4 / 双格式导出。
3. 官方消费端无导入：接受以官方 chat-demo/DSH 为「官方侧」导入目标？（必须确认）
4. 分享：本地分享 + 加密链接（推荐）/ 仅本地 / 仅加密链接。
5. 鲸鱼代码：clean-room 复用架构（MIT，推荐）/ 直接复用（AGPL-3.0）/ 版权人重许可 MIT。
