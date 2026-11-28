# Android 原生 App

Kotlin + Jetpack Compose，真正的原生 Android 客户端。当前版本 **0.1.0**，发版准备中。

## 目录

```text
app/      薄壳：Activity、Compose UI、主题、权限、SAF/分享入口
shared/   纯 Kotlin 核心：Portable v3 归档、API/SSE、上下文预算、模型
```

## 构建

已验证：Gradle 8.13 + **JDK 21** + Android SDK 36。JDK 25（含 Android Studio 自带 JBR 25）会在 Kotlin 脚本编译阶段报 `IllegalArgumentException: 25.0.2`，请显式指定 JDK 21。

```sh
export JAVA_HOME=/path/to/jdk-21            # 必须是 JDK 21
cd apps/android
./gradlew :shared:test :app:assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。首次下载 Gradle 使用腾讯镜像（`gradle-wrapper.properties`）。

## 当前状态（0.1.0）

已完成：

- 单仓/构建/Manifest/FileProvider；Portable v3 编解码与单测；SSE/请求组装；本地会话仓库；SAF 导入导出。
- 完整聊天 UI（抽屉/欢迎页/模式/流式/停止/设置/KeyGate）；Markdown/公式/代码；分享长图/摘录。
- 语音输入与实时语音通话（自适应 VAD/说话打断/转录/TTS）；震动；上下文与记忆；用量/成本/TPS。
- 英文词表与语言注册表；系统备份/换机迁移；检查更新（GitHub Releases）。
- 0.1.0 版本/R8/签名配置；CI；官方 Lottie/AGSL/专用图标已替换为 MIT/Compose（共删 56 个文件）。

待办：

- Web 端同步（自动压缩固有能力/TPS/附件独立预算/token 单位/流式预闭合）。
- `SettingsScreen`/`ChatViewModel` 拆分与纯函数下沉（审计已完成，未动）。
- 英文页面逐页走查；真机备份恢复回归；release keystore、GitHub 远端与 `v0.1.0` tag。

## 铁律

- 归档只写 Portable v3；扩展只放 `x_deepseek_chatbot`。
- API Key 用 Android Keystore AES-GCM；不导出/不日志。
- 不复制鲸鱼（AGPL）源码；只参考架构；本项目 MIT。
- 不引入官方 APK 提取的 Lottie/AGSL/专用矢量/位图；芯片动画为自写 Compose 逼近。
- 语音通话仅 Android App 提供，Web 不提供。
- 版本号唯一来源：`app/build.gradle.kts`（App 内读 BuildConfig）。
