# 项目约定（给编码 Agent）

> 本文件是项目的**工作纪律与代码规矩**。改代码前先读这里；与 `docs/decisions.md` 冲突时，以决策记录为准（新决策追加，不改历史）。

## 0. 产品与边界

非官方 DeepSeek 客户端：**Web（桌面/平板浏览器）+ Android 原生 App**。应用名 **ChatBot for DeepSeek**（描述性使用；与深度求索无关联）。

- **不做桌面原生**：桌面入口就是 Web。
- **语音通话、震动、相机、系统分享、离线库**是 Android App 能力；Web 不提供实时语音通话。
- Web 以桌面/平板为主；手机浏览器是轻量回退（文字聊天/历史/导入导出/分享），不追求与 App 全功能对齐。
- 设计总原则：复刻官方免费 App/网页的手感，单轮问答 + 服务端能力渲染，**不做自主 agent 循环**。
- BYOK：不代登录、不自动建 key、不转售 API。

## 1. 目录与职责

```text
apps/web       React + TS + rspack；Web 客户端
apps/android   Kotlin + Jetpack Compose
  app/         薄壳：Activity、Compose UI、主题、权限、SAF/分享入口、通知
  shared/      纯 Kotlin core：Portable v3、API/SSE、上下文预算、模型、树遍历
contracts/     跨端契约 + golden fixtures（唯一交换格式）
docs/          设计/API/决策/任务/原生方案/资产来源
```

**新代码放哪里（决策树）**：

1. 纯逻辑、可单测、无 Android 依赖 → `shared/`（上下文预算、摘要、树、协议组装、定价、归档 codec）。
2. 需要 Android API（Keystore、MediaStore、AudioRecord、通知、SAF）→ `app/` 的 `data/`、`voice/` 或平台层。
3. 只在某个页面用的 UI 状态 → 对应 `ui/screens` + `ChatViewModel` 的域方法；**不要**新增全局单例。
4. 跨端共享的格式/常量 → `contracts/` 或 `docs/`；不要在两端口径各写一份。

**已知技术债**：`ChatViewModel` 仍偏大（流式/上下文/语音/分享/设置混在一起）。新功能**不得**再往它里面塞新职责；能抽到 `shared/` 或独立管理器的先抽，再做 UI 接线。目标是把流式、上下文、语音、分享拆成独立域。

## 2. 一票否决的硬约束

1. **BYOK**：key 不进日志、埋点、崩溃上报、归档、分享；Android 用 Keystore AES-GCM，存 `deepseek-secret.xml` 并从备份排除；Web 用 `localStorage`。
2. **跨端归档唯一契约 = Portable v3**：`export_format_version: 3`；扩展只放 `x_deepseek_chatbot`；不得写 4。
3. 官方消费端 App/网页**没有导入入口**；官方侧导入目标是官方 chat-demo / DSH，不要在需求里承诺“导入官方消费端”。
4. v4-pro 无视觉；DeepSeek 扩展 web tools（`deepseek_*`）仅 flash，专家用标准 `web_search`；带 tools 时 `reasoning_content`/`signature` 原样回传；`latest_reminder` 仅 flash 可用，pro 不发。
5. 超上下文是 400：预检 + 压缩 + 降级，**不静默截断**。
6. Web 不新增语音通话入口；Android 语音通话为实时连续聆听 + 说话打断，默认关闭深度思考。
7. **许可证 = MIT**（用户 2026-11-29 拍板）。不复制参考工程「鲸鱼」的 AGPL 源码；若未来引入，必须登记并整体改 AGPL。MIT 不授予 DeepSeek 商标权。
8. **资产来源**：不得再引入从官方 APK 提取的 Lottie/AGSL/矢量/位图。新图标优先 `apps/web/src/components/base/icons.tsx`（MIT）→ `gen_icons.py` 生成 `ic_ds_*`；新插画/贴图必须自制或有明确许可证。当前存量见 `docs/asset-provenance.md`，🔴 项未清零前不得公开仓库或分发 Release。
9. **开源隔离**：不得提交真实 key、个人路径、用户名、聊天内容、私有 handover、`local.properties`、keystore、过程截图。

## 3. 已踩坑沉淀的八条规则（每个 PR 都要过）

### 3.1 i18n

- 所有用户可见文字必须 `tr("中文")`；非 Composable 用 `tr()`，多行文章用 `trBlock()`。
- 新增语言只加一个 `Map<String,String>` 并注册到 `LanguageTables`，**不改任何调用点**；查不到回退中文。
- 带 `${}` 的动态文案一律 `tr("模板").format(...)`，禁止把插值后的结果当 key。
- `LocationData`（省市专名）保持中文；用户内容（消息/标题/预设正文）不翻译。
- 新增页面必须做中英双语走查；英文页面不允许露中文（合理保留项见 `StringsExtra` 注释）。

### 3.2 持久化数据模型

- 会话/归档等持久化模型新增字段一律 `T? = null`；**禁止**给可选数值字段非空默认值。`memoryUpdatedRounds:null` 曾让整个会话解析失败并从列表消失。
- 仅本机字段（usage/事件记录/分享记录）不进归档；归档只写 Portable v3 官方字段 + `x_deepseek_chatbot`。
- 读旧数据必须容错：`ignoreUnknownKeys = true`；缺失字段回退；解析失败不能影响其他会话。

### 3.3 计时与性能

- 任何性能计时（TPS/延迟）时间戳必须在 **IO/网络线程**打（`StreamEvent.receivedAt`），不得在主线程 collect 内取。
- TPS = 服务端 `output_tokens` / 活跃生成时间（相邻 delta 间隔 ≤2s）；只显示一个数字，不加 TTFT/峰值。
- 流式期间状态卡不刷新；轮末更新。`applyAssistantBlocks` 流式期间不更新 `updatedAt`。

### 3.4 上下文统计

- 实测优先：`status=done` 轮的 usage 是锚点；**stopped 轮 usage 是残缺值，禁止用于锚点**。
- 估算只用于「相对比例/未发送部分」；预算触发必须引入服务端实测信号。
- 上下文占比飘移是服务端真实行为；不做显示平滑，不伪造。
- 自动压缩是主开关的固有能力，不拆独立开关；摘要请求按增量轮次，输出四节（事实/偏好/待办/背景），待办注入前置。

### 3.5 构建与提交

- 必须用仓库内 JDK21：`JAVA_HOME=D:/deepseek-chatbot/.tools/jdk21/jdk-21.0.13+9`。
- 必须 `echo EXIT=${PIPESTATUS[0]}` 校验；管道会吞 Gradle 退出码（曾两次误判成功）。
- 提交前 `:shared:test :app:assembleDebug` 全绿；发版前再加 `:app:assembleRelease`（R8）。
- 版本目录（`libs.versions.toml`）改错会让 Gradle 静默失败、install 装旧包；先看 `EXIT` 再看现象。

### 3.6 真机操作

- UI 自动化前先 `dumpsys window | grep mCurrentFocus` 确认前台是本应用；不盲点坐标。
- 用户正在使用手机时**停止屏幕操作**；不要点第三方授权弹窗。
- adb：`D:/Android/Sdk/platform-tools/adb.exe`；Git Bash 操作 `/sdcard` 必须 `MSYS_NO_PATHCONV=1`。
- uiautomator bounds 先把 `][` 替换再拆坐标，不要 `cut -d,` 混用。

### 3.7 日志

- 华为/EMUI 等 ROM 默认吞 `Log.d`；诊断优先落库字段或写文件，不能只依赖 logcat。
- 敏感信息（API Key、Authorization、完整对话）禁止进日志/崩溃上报。
- 需要临时诊断日志时，用独立 tag（如 `VoiceVAD`）并说明如何关闭。

### 3.8 测试数据

- 注入会话前先过 `localJson.decodeFromString<LocalSession>` 校验字段类型。
- 模拟器数据不可作为唯一留存（模拟器崩溃丢过数据）；重要样本同时存 `tmp/` 或真机。
- 测试产物（截图/注入文件）不进正式文档目录；过程截图放 `tmp/`。

## 4. 状态、并发与协议

### 4.1 状态更新

- `ChatUiState` 只经集中入口更新：流式 `applyAssistantBlocks`，收尾 `finishAssistant`；禁止在 Composable 内直接改全局状态。
- Composable 只读 state / 发事件；需要本地 UI 状态时用 `remember`，不要回写 ViewModel 的持久状态。
- `selectedChildId` / `withCurrent`：新建消息必须挂 `parent_id` 并更新当前叶子；切换版本只改选择，不复制消息。
- 并发：UI 绑定用 `viewModelScope`；停止/保存/清理等必须完成的收尾用 `NonCancellable`，且只能执行一次。

### 4.2 协议层

- 请求组装唯一入口：`buildMessageRequest`；不要在 UI/语音/分享层各拼一份。
- 历史必须原样回传：`signature`、`latest_reminder`、上一轮 assistant 的 `server_tool_use`/`reasoning_content`；不要在历史前缀插时间戳/随机 id（会打穿 KV cache）。
- 错误策略：400/401/402/422 不重试（提示用户处理）；429/5xx/网络错误指数退避；上下文 400 走压缩/降级，不静默截断。
- 服务端行为（搜索结果成本、上下文飘移、done 空正文）按真实响应如实渲染，不臆造。

## 5. UI、资源与文案

- 尺寸/字号/阈值优先走 `DsTokens` / `Theme.kt`；新增 magic number 先问“能不能成为 token”。
- 颜色走主题 token（`LocalDeepSeekColors`），不要硬编码；深色模式必须验证。
- 新页面必须定义**空态 / 加载态 / 错误态**；不要只做 happy path。
- 图标优先 `ic_ds_*`（MIT 生成）；不要新增 `ic_off_*` 或官方命名资源。
- 触控目标 ≥ 48dp；重要操作有 contentDescription；动效尊重“减少动画”设置（若有）。
- 用户偏好：不复杂化机制；状态卡思考中不动、轮末更新；一个 TPS 数字；该中文的保持中文。

## 6. 测试

- 新增/修改核心逻辑（上下文预算、裁剪、摘要、树遍历、定价、归档 codec）必须有 `shared` 单测。
- 修 bug 必须附：复现数据（最小会话/请求）或单测；不能只写“已修”。
- 单测命令：`./gradlew :shared:test`；新增测试放在 `shared/src/test/kotlin/...` 对应包。
- UI/真机验证记录写入当轮 HANDOFF（截图路径、设备、构建号）；过程截图不进 `docs/`。

## 7. 分支、提交与发布

### 7.1 分支

- `main` 始终可构建；有远端后开启保护（PR + CI 必过 + 禁止直推）。
- 短分支：`feat/<topic>`、`fix/<topic>`、`chore/<topic>`、`docs/<topic>`；合并后删除。
- 发布：tag `vX.Y.Z`；需要热修时从 tag 开 `release/X.Y`，只 cherry-pick 修复。

### 7.2 提交

- 格式：`feat(android): ...` / `fix(web): ...` / `feat(shared): ...` / `test: ...` / `docs: ...` / `chore: ...`。
- 正文写清：改了什么、为什么、怎么验证（命令/设备/截图）；一个提交只做一件事。
- 不提交构建产物、截图过程文件、`local.properties`、keystore、真实 key。

### 7.3 版本号

- `versionName` 语义化：首个公开版 **0.1.0**；后续功能迭代用 `0.2.0-alpha.1` / `0.2.0-rc.1`，稳定后 `0.2.0`。
- `versionCode` 从 1 开始，**每次发版 +1，不复用**；debug 包 `versionNameSuffix = "-debug"`，不额外占号。
- 版本号唯一来源：`app/build.gradle.kts`；App 内读 `BuildConfig.VERSION_NAME/CODE`，不再硬编码。

### 7.4 发版前检查清单

1. `versionName` / `versionCode` 已更新，README/About 一致。
2. `:shared:test :app:assembleDebug :app:assembleRelease` 全绿（`EXIT` 校验）。
3. i18n 扫描：硬编码中文仅剩合理保留；`tr()` 缺词条 0。
4. `docs/asset-provenance.md` 的 🔴 项已清零（或明确不公开）。
5. secret 扫描通过；`keystore.properties` / `*.jks` 未被跟踪。
6. 归档导出抽查：不含 API Key/设置/非图片附件。
7. 真机回归：语音 VAD/转录、跟随、打断、英文界面、备份恢复、混合档位金额。
8. 打 tag → GitHub Release（签名 APK + 更新说明）；R8 mapping 私下留存。
9. 发布后 24h 观察 Issues / 崩溃反馈。

## 8. CI 与自动检查

目标（`.github/workflows/`）：

- **android.yml**：JDK21 + SDK36，`:shared:test :app:assembleDebug`；tag 时 `assembleRelease`（签名 secrets）。
- **web.yml**：`pnpm install --frozen-lockfile && pnpm check && pnpm build`。
- **i18n-check**：扫描 Kotlin 源码硬编码中文；`tr()` key 必须在 EN 词表命中（允许白名单）。
- **secret-scan**：gitleaks；命中即失败。
- **dependency**：Dependabot（gradle / npm / actions）+ 依赖版本月检。
- 所有 action 固定到 commit SHA（与现有 `web-pages.yml` 一致）。

## 9. 工作流（每轮固定）

```text
探索 → 计划（复杂任务先出方案）→ 小步实施（每步编译）
→ 实测（模拟器/真机，数据落档）→ 复扫/回归（i18n/构建/单测）
→ 更新 HANDOFF →（发版阶段）按 §7.4 执行
```

- 任何一步与预期不符：**先诊断根因再改**，禁止盲改。
- 大改动先写最小方案/风险/回滚点；不确定的产品决策先问用户。
- 每轮结束更新 `HANDOFF-YYYY-MM-DD.md`（不入库）：状态、改动总表、根因、实测、遗留、踩坑。

## 10. 常用命令

```sh
# Android 构建 + 单测（必须 EXIT 校验）
cd apps/android
JAVA_HOME=D:/deepseek-chatbot/.tools/jdk21/jdk-21.0.13+9 \
  ./gradlew :shared:test :app:assembleDebug --console=plain
echo EXIT=${PIPESTATUS[0]}

# 发布构建（R8）
./gradlew :app:assembleRelease

# Web
cd apps/web && pnpm check && pnpm build

# 设备
D:/Android/Sdk/platform-tools/adb.exe devices
D:/Android/Sdk/platform-tools/adb.exe shell dumpsys window | grep mCurrentFocus
```

## 11. 文档索引

- 决策（唯一权威）：`docs/decisions.md`
- API 事实：`docs/api.md`
- 设计：`docs/DESIGN.md`
- Android 方案：`docs/native-android-plan.md`
- 归档契约：`docs/archive-portable-v3.md`
- 资产来源/开源合规：`docs/asset-provenance.md`
- 安全/隐私：`SECURITY.md` / `PRIVACY.md`
- 第三方许可：`THIRD-PARTY.md`
- 任务看板：`docs/tasks.md`（发版前更新或归档）
