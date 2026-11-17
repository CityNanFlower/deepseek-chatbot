# Android 原生 App

Kotlin + Jetpack Compose，真正的原生 Android 客户端。当前处于工程骨架阶段（M0/M1）。

## 目录

```text
app/      薄壳：Activity、Compose UI、主题、权限、SAF/分享入口
shared/   纯 Kotlin 核心：Portable v3 归档、API/SSE、上下文预算、模型
```

## 构建

已验证：Gradle 8.13 + **JDK 21** + Android SDK 36。JDK 25（含 Android Studio 自带 JBR 25）会在 Kotlin 脚本编译阶段报 `IllegalArgumentException: 25.0.2`，请显式指定 JDK 21。

```sh
export JAVA_HOME="D:/deepseek-chatbot/.tools/jdk21/jdk-21.0.13+9"   # 本机临时工具链，已 gitignore
cd apps/android
./gradlew :shared:test :app:assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。首次下载 Gradle 使用腾讯镜像（`gradle-wrapper.properties`）。

## 当前进度

- [x] 单仓目录、Gradle/Compose 骨架、Manifest/权限、文件分享 provider
- [x] Portable v3 归档模型 + ZIP 编解码（官方字段 + `x_deepseek_chatbot` 扩展）
- [x] 归档单测：扩展往返、官方 v3、旧 v4 顶层扩展、路径穿越拒绝
- [x] DeepSeek Messages SSE 客户端 + 请求组装单测（思考档位/采样参数/工具）
- [x] 会话本地仓库（单会话 Portable JSON、原子写、导入 staging 替换）
- [x] 基础聊天 UI：会话抽屉、欢迎页、模式、流式消息、停止、设置、API Key（Keystore）
- [x] 导入/导出入口（SAF）+ 模拟器安装启动冒烟
- [ ] 会话重命名/删除确认、错误重试、消息复制、Markdown 渲染
- [ ] 语音通话（AudioRecord/VAD/ASR/TTS/AudioTrack/打断/前台服务）
- [ ] 震动语义反馈、上下文管理器、用量卡片、分享（本地 + 加密链接）
- [ ] golden fixtures 与官方 chat-demo 实测、真机验收与发布

## 铁律

- 归档只写 Portable v3；扩展只放 `x_deepseek_chatbot`。
- API Key 用 Android Keystore AES-GCM；不导出/不日志。
- 不复制鲸鱼（AGPL）源码；只参考架构。
- 语音通话仅 Android App 提供，Web 不提供。
