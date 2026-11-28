# 资产来源与开源合规清单

> 状态：**内部审计（仓库暂不公开）**。本文件记录第三方/官方资产的来源、界面可见位置与处置状态。
> **在所有 🔴 项清零前，不得公开仓库、不得分发 Release 包。**
> 以下为工程审计判断，不构成法律意见。

## 1. 结论摘要

- **可以按 MIT 分发**：项目原创代码，以及从 MIT 许可的官方 [chat-demo](https://github.com/deepseek-ai/chat-demo) 派生/生成的资产（保留 `apps/web/LICENSE` 与 `THIRD-PARTY.md`）。
- **不在 MIT 授权范围**：从 DeepSeek 官方 **Android APK** 提取的动画、着色器、矢量图、位图。公开前必须 clean-room 替换或删除。
- **商标与版权是两件事**：即使鲸鱼图形版权上来自 MIT 资产，“鲸鱼尾巴”仍是可识别的 DeepSeek 品牌标识；MIT 不授予商标权。应用名改为 **ChatBot for DeepSeek**（描述性使用）+ 免责声明可降低混淆风险，但不能 100% 消除。

## 2. 🔴 高风险清单（发版阻断）

### 2.1 Lottie 动画（官方 APK 资源）

| 文件 | 界面可见位置 | 证据 | 处置 |
|---|---|---|---|
| `app/src/main/res/raw/think_lottie.json` | 聊天页底部输入卡 →「深度思考」芯片的选中/切换动画（`Composer.kt:561`） | 第五轮开发记录：从官方 2.9.0 APK 解压、逐字节校验；内部图层名 `think-ring-final` | 替换为 MIT 图标 + Compose 动画 |
| `app/src/main/res/raw/globe_lottie.json` | 聊天页底部输入卡 →「智能搜索」芯片动画（`Composer.kt:571`） | 同上；内部图层名 `meridian-0/1/2` | 同上 |
| `app/src/main/res/raw/auto_play_on_lottie.json` | **无代码引用（死资源）** | 官方 APK 资源 | 直接删除 |
| `app/src/main/res/raw/auto_play_off_lottie.json` | **无代码引用（死资源）** | 官方 APK 资源 | 直接删除 |
| `app/src/main/res/raw/expert_lottie.json` | **无代码引用（死资源）** | 官方 APK 资源 | 直接删除 |
| `app/src/main/res/raw/flash_lottie.json` | **无代码引用（死资源）** | 官方 APK 资源 | 直接删除 |

> 6 个文件中只有 `think_lottie` / `globe_lottie` 仍在使用；其余 4 个可无风险删除。

### 2.2 录音遮罩 AGSL（官方着色器原文）

| 文件 | 界面可见位置 | 证据 | 处置 |
|---|---|---|---|
| `app/src/main/java/.../ui/components/HoldOverlay.kt` 的 `FLUID_AGSL` | 聊天页长按麦克风「按住说话」时的全屏录音遮罩 | 代码注释自述「与官方 2.9.0 `raw/voice_mask`（`res/02.agsl`）原文一致（用户拍板直接照抄）」；头部 `Ported from iOS MR 613, commit 244b107`，未检索到该 iOS 工程的开源许可 | 按注释中的 uniform/参数规格 clean-room 重写，保留 CPU 回退路径 |

### 2.3 官方矢量图 / 位图（`ic_off_*` 等）

| 文件 | 界面可见位置 | 证据 | 处置 |
|---|---|---|---|
| `drawable/ic_globe_language_outline_16.xml` | 聊天页输入卡「智能搜索」芯片静态图标（`DsIcons.offGlobe16`） | 官方命名；开发记录写明「抄官方 `ic_globe_language_outline_16`」 | 换 `ic_ds_globe_language_outline14`（MIT）或重绘 |
| `drawable/ic_off_globe_language20.xml` | 设置 →「语言」行图标；语言选择面板（`SettingsScreen.kt:459/507`） | 官方命名/资源 | 换 `ic_ds_globe_language_outline14` |
| `drawable/ic_off_play_media24.xml` | 消息操作栏「朗读」图标（`DsWidgets.kt:623`） | 官方命名；与 `ic_play_media_outline_24.xml` pathData 完全相同 | 换 `ic_ds_play_media_outline16`（MIT）或重绘 |
| `drawable/ic_off_mute_audio24.xml` | 消息操作栏「停止朗读」图标（`DsWidgets.kt:630`） | 官方命名；与 `ic_mute_audio_outline_24.xml` pathData 完全相同 | 重绘通用「扬声器+斜线」矢量 |
| `drawable/ic_off_play_body24.xml` | 朗读播放中三层波纹动画的底层（`DsWidgets.kt:589`） | 官方命名/资源 | 用 `ic_ds_play_media_outline16` + Compose 波纹替代 |
| `drawable/ic_off_play_wave_inner24.xml` | 同上，内层波纹（`DsWidgets.kt:596`） | 官方命名/资源 | 同上 |
| `drawable/ic_off_play_wave_outer24.xml` | 同上，外层波纹（`DsWidgets.kt:604`） | 官方命名/资源 | 同上 |
| `drawable/ic_off_font_size_small.xml` / `ic_off_font_size_large.xml` | 设置 →「字体大小」页：预览两端、滑杆两端（`SettingsScreen.kt:1874/1880/3023/3029`） | 官方命名；开发记录写明「官方双矢量」 | 用两枚通用 A/a 文字图标重绘 |
| `drawable-*/ic_list_pen_regular.png` | 设置 →「服务协议」行图标（`SettingsScreen.kt:496`） | `DsIcons.kt` 注释：「官方仅提供位图序列」 | 换 `ic_ds_edit_outline16` / `ic_ds_pen_outline16` |
| `drawable/ic_off_like_fill24.xml` / `ic_off_dislike_fill24.xml` | **无代码引用（死资源）** | 官方命名/资源 | 直接删除 |
| `drawable/ic_play_media_outline_24.xml` / `ic_mute_audio_outline_24.xml` | 与上述 `ic_off_*` 重复的副本（pathData 相同） | 同一资源的重复拷贝 | 随对应项一并处理 |

### 2.4 官方协议全文

| 文件 | 界面可见位置 | 证据 | 处置 |
|---|---|---|---|
| `res/raw/agreement_user.txt` / `agreement_privacy.txt` | 设置 →「用户协议」「隐私政策」离线全文（右上角已有「在浏览器中打开」官方链接） | 开发记录：官方协议原文 | 改为仅保留官方链接；或取得转载许可并注明出处 |

## 3. 🟡 待确认 / 商标事项

| 资产 | 界面可见位置 | 状态 |
|---|---|---|
| `drawable/ic_whale.xml` / `ic_whale_tail.xml` / `ic_whale_wave.xml`、`mipmap-*/ic_launcher*` | 欢迎页、首次启动 Key 页、帮助页、分享卡片、应用图标 | **版权**：大概率自 MIT chat-demo 的鲸鱼资产拆分/描摹，可用；**商标**：鲸鱼尾巴仍是可识别品牌标识。建议：保留免责声明；上架前评估换独立标识 |
| `drawable-nodpi/voice_ink_{stella,tide}_{main,deep,edge,flow}.png` | 语音通话页流体球贴图 | 用户确认**自制**，无版权问题 |
| `res/raw/tide_intro.wav` / `stella_intro.wav` | 设置 → 语音 → 音色试听 | 与 `apps/web/public/voice/*.wav` **sha256 完全一致**，来自 MIT chat-demo，可用 |
| `drawable/ic_ds_*.xml`（68 个） | 全应用 UI 图标 | 由 `gen_icons.py` 从 `apps/web/src/components/base/icons.tsx`（MIT）生成，可用 |
| UI 尺寸/颜色/阈值/交互参数 | 全应用 | 功能/事实/参数，不受版权保护 |

## 4. MIT 授权范围声明

- 根目录 `LICENSE`（MIT）仅覆盖本项目**原创代码**。
- 上述 🔴 官方资产**不在 MIT 授权范围内**，版权归 DeepSeek 或原权利人所有；在替换完成前，仓库不得公开。
- `apps/web` 来自 MIT chat-demo 的部分保留其原始版权声明（`apps/web/LICENSE`）。
- MIT **不授予** DeepSeek 名称、鲸鱼图形等商标使用权。

## 5. 替换方案（建议）

1. **Lottie → Compose**：用现有 `ic_ds_think` / `ic_ds_globe` 静态图标 + `animateFloatAsState`（旋转/脉冲/环扩散）复刻动效；随后删除 `lottie-compose` 依赖与 `res/raw/*_lottie.json`。
2. **AGSL → clean-room**：按 `HoldOverlay.kt` 注释中的参数规格（arc/wash/caustic/glow/cancelMix）重写独立着色器；或统一走现有 CPU 半分辨率回退。
3. **官方矢量 → MIT 图标**：优先用 `ic_ds_*` 等价图标；无等价图标的（字体大小、静音）用 Compose Canvas 或新绘通用矢量。
4. **协议全文 → 官方链接**：设置页已有「在浏览器中打开」，可移除离线全文或取得许可。
5. **鲸鱼**：保留免责声明；若上架应用商店，建议换独立图形并仅以「ChatBot for DeepSeek」描述兼容服务。

## 6. 发版前自动检查（建议加入 CI）

```sh
# 1) 不应再有官方命名资源
! grep -rE "R\.(drawable|raw)\.ic_off_|R\.raw\.(think|globe|flash|expert|auto_play).*_lottie" \
    apps/android/app/src/main/java

# 2) 不应再有官方着色器来源声明
! grep -rn "res/02.agsl\|voice_mask.*原文一致" apps/android/app/src/main/java

# 3) 官方命名资源文件应为 0
test -z "$(find apps/android/app/src/main/res -name 'ic_off_*')"
```

## 7. 参考

- 第三方依赖与许可：[THIRD-PARTY.md](../THIRD-PARTY.md)
- Web 上游许可：[apps/web/LICENSE](../apps/web/LICENSE)
- 安全与密钥：[SECURITY.md](../SECURITY.md)
