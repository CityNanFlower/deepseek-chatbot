# 工程规范

[English](AGENTS.md) | **简体中文**

这份文档面向参与本项目的编码 Agent 和贡献者，只保留让两端保持一致所需的规则。内部设计与决策记录不公开；本文件是公开的工程规范。

## 产品边界

- 非官方、BYOK 的 DeepSeek API 客户端。不代登录、不自动创建 Key、不转售 API。
- Web 面向桌面/平板，手机浏览器是轻量回退；Android 是原生 App。
- 不做桌面原生，也不做自主 Agent 循环。一次用户提问、一次模型回答，加上服务端工具结果的渲染。
- 语音通话、震动、相机、系统分享、离线存储属于 Android；Web 不新增语音通话入口。

## 目录

```text
apps/web        React + TypeScript + rspack
apps/android    Kotlin + Jetpack Compose
  app/          Activity、Compose UI、平台 API
  shared/       Portable 归档、API/SSE、上下文预算、模型、会话树
contracts/      交换格式与 golden fixtures
docs/           Portable v3 契约与资产来源
```

可单测的纯逻辑放 `shared/`，平台 API 放 `app/`。页面状态留在对应页面附近；不要新增全局单例，也不要继续把职责塞进 `ChatViewModel`。

## 硬约束

1. **BYOK**：Key 不进日志、归档、分享或上传。Web 存 `localStorage`；Android 用 Keystore 加密并从备份/换机迁移排除。
2. **归档契约**：只用 Portable v3（`export_format_version: 3`），扩展放 `x_deepseek_chatbot`，不要写 v4。
3. **API 事实**：v4-pro 无视觉；DeepSeek 扩展 web tools 仅 flash；专家模式用标准 `web_search`；带 tools 的历史要原样回传 `reasoning_content`/`signature`；`latest_reminder` 仅 flash。
4. **上下文超限**：预检、压缩、降级，不能静默截断。
5. **许可证**：MIT。不复制 AGPL 代码；不引入授权不清晰或带商标风险的资产。
6. **发布**：构建和日志不含密钥；Release APK 必须签名；R8 mapping 私下保存。

## 状态与协议

- 请求组装唯一入口 `buildMessageRequest`，不要在 UI、语音、分享层各拼一份。
- `ChatUiState` 只经流式/收尾路径更新；Composable 只读状态、发事件，本地 UI 状态用 `remember`。
- 新消息必须挂 `parent_id` 并更新当前叶子；切换版本只改选择，不复制消息。
- API 需要的历史原样回传（`signature`、`server_tool_use`、`reasoning_content`）；不要在历史前缀插时间戳或随机 ID，会破坏 KV 缓存。
- 错误策略：400/401/402/422 不重试；429/5xx/网络错误指数退避；上下文 400 走压缩/降级。

## UI 与 i18n

- 所有用户可见文字走 `tr()` / i18n 词表；动态文案用模板 key + `.format(...)`。
- 省市专名和用户内容保持原文。
- 新页面定义空态、加载态、错误态。
- 尺寸/颜色优先用 `DsTokens` 和主题 token；深色模式必须验证。
- 触控目标 ≥ 48dp；纯图标按钮要有无障碍名称；尊重减少动画设置。
- 图标必须自有或 MIT 许可；新增资产更新 `THIRD-PARTY.md` 与 `docs/asset-provenance.md`。

## 测试与构建

- 上下文预算、摘要、会话树、定价、归档 codec 等核心逻辑要有 `shared` 单测。
- 修 bug 附最小复现或回归测试，不能只写“已修”。
- Web：`cd apps/web && pnpm check && pnpm build`。
- Android：`cd apps/android && ./gradlew :shared:test :app:assembleDebug`；使用 JDK 21 和 Android SDK 36。
- 必须看进程退出码，不能只看最后一行日志；管道会吞 Gradle 状态。
- Release：`:shared:test :app:assembleRelease`（R8 + 资源收缩）；`keystore.properties` / `*.jks` 不入库。

## 分支、PR 与发布

- `main` 始终可构建。短分支：`feat/*`、`fix/*`、`chore/*`、`docs/*`。
- 一个提交/PR 只做一件事；说明改了什么、为什么、怎么验证。
- `main` 已保护：i18n、secret scan、Web 检查必过；禁止 force push 和删除。Android 代码变更必须过测试 + debug 构建。
- Android 改动先用 debug 包在真机验证，通过后才进入发布流程。只有维护者明确要求时才发版（打 tag / GitHub Release），不要自行发布。
- 应用版本号唯一来源是 `apps/android/gradle/libs.versions.toml`（`appVersionName` / `appVersionCode`）。版本 tag 用 `v<appVersionName>`；每次发版递增 `appVersionCode`，不复用；CI 会拒绝 tag 或 APK 元数据不一致的构建。GitHub Release 附签名 APK 与 `.sha256`。
- 更新日志面向用户，写在 `docs/release-notes/vX.Y.Z.md`：用 `<!-- lang:zh -->` / `<!-- lang:en -->` 标记中英两段，并按「新增功能 / 体验优化 / 问题修复 / 其他变更」及对应英文标题分类；App 按当前语言显示对应段落。不写自动生成的 changelog 链接、哈希、commit 列表或代码块。缺少有效内容的 Release 会被 CI 拒绝。
- 本地构建用 `python apps/android/tools/archive_apk.py` 归档到（已 gitignore 的）`dist-local/`；Gradle 产物每次构建都会被覆盖。`dist/` 只放 CI 构建的官方发布包，禁止把本地测试包放进去。
- R8 mapping 私下留存，不要随仓库公开。
