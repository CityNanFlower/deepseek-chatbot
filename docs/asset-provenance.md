# 资产来源与开源合规清单

> 状态：**开源前审计（随仓库公开）**。本文件记录第三方/官方资产的来源、界面可见位置与处置状态。
> 以下为工程审计判断，不构成法律意见。

## 1. 结论摘要

- **可以按 MIT 分发**：项目原创代码，以及从 MIT 许可的官方 [chat-demo](https://github.com/deepseek-ai/chat-demo) 派生/生成的资产（保留 `apps/web/LICENSE` 与 `THIRD-PARTY.md`）。
- **已清理**：从 DeepSeek 官方 **Android APK** 提取的 Lottie、录音遮罩 AGSL、专用矢量/位图已全部替换或删除（见 §2）。当前代码不再引用 `ic_off_*`、`*_lottie`、官方 `voice_mask` 着色器。
- **商标与版权是两件事**：鲸鱼图形版权上来自 MIT 资产，但“鲸鱼尾巴”仍是可识别的 DeepSeek 品牌标识；MIT 不授予商标权。应用名 **ChatBot for DeepSeek**（描述性使用）+ 免责声明可降低混淆风险，但不能 100% 消除。

## 2. ✅ 已清理项（本轮）

### 2.1 Lottie 动画（原官方 APK 资源）

| 原文件 | 原界面位置 | 处置 |
|---|---|---|
| `res/raw/think_lottie.json` | 输入卡「深度思考」芯片切换动画 | **删除**；改为 `Composer.kt` 自写 Compose 动画：每个椭圆两个 174° 半圆环，先 ring2 逆时针、再 ring1 顺时针，尺寸不变，120ms 交叉淡化 |
| `res/raw/globe_lottie.json` | 输入卡「智能搜索」芯片动画 | **删除**；改为自写 Compose 动画：MIT globe 图标 + 仅三条经线绕中轴转，每次 +180°、600ms，外圆/赤道固定 |
| `auto_play_on/off_lottie.json`、`expert_lottie.json`、`flash_lottie.json` | 无代码引用（死资源） | **删除** |

- 同时移除 `lottie-compose` 依赖；`DsWidgets.kt` 的 `tintedLottieSpec` 已删除。

### 2.2 录音遮罩 AGSL（原官方着色器）

| 原位置 | 处置 |
|---|---|
| `HoldOverlay.kt` 的 `FLUID_AGSL`（自述与官方 `res/02.agsl` 原文一致） | **删除**；所有 API 统一走自写 CPU 半分辨率位图 `buildLegacyMask`（arc + wash + armed 交叉淡化），不再编译/调用官方着色器 |

- `VoiceSphere.kt` 的 `FLUID_SPHERE_AGSL` 为自写流体球着色器（用户确认自制），保留。

### 2.3 官方专用矢量 / 位图

| 原资产 | 原界面位置 | 处置 |
|---|---|---|
| `ic_think_outline_16` / `ic_search_web` / `ic_globe_language_outline_16` / `ic_flash_outline_16` / `ic_expert_outline_16` | 模式/思考/搜索芯片 | 改用 MIT `ic_ds_*` 图标 |
| `ic_off_globe_language20` / `ic_globe_language_regular` | 设置→语言行 | 改用 `ic_ds_globe_language_outline14` |
| `ic_list_pen_regular.png`（5 密度） | 设置→服务协议行 | 改用 `ic_ds_edit_outline16` |
| `ic_off_play_media24` / `ic_off_mute_audio24` / `ic_off_play_body24` / `ic_off_play_wave_inner|outer24` | 消息操作栏朗读/静音 | 改用 MIT `IconPlayMediaOutline16` 拆出的喇叭主体/内波/外波（`ReadAloudIcon`，播放 2→1→0→1→2，静音斜线左上→右下划入/右下→左上退出） |
| `ic_off_font_size_small|large` | 设置→字体大小 | 改为 Compose 自绘 `A/a`（`FontGlyph`） |
| `ic_menu/new_chat/phone/user/data/sun/moon/info/help/wand` 等 | 抽屉/设置/欢迎页 | 改用 MIT `ic_ds_*` 图标 |
| `ic_off_like_fill24` / `ic_off_dislike_fill24` 等 | 无引用 | **删除** |

- 共删除 **56 个文件**（50 个官方图标/位图 + 6 个 Lottie）；`DsIcons.kt` 中原官方属性已改为 MIT 图标或移除。

### 2.4 Web 官方品牌资源

| 原文件 | 原界面位置 | 处置 |
|---|---|---|
| `apps/web/public/brand/deepseek-whale.svg` | Web 欢迎页鲸鱼图 | **删除**；改用自有 `WhaleMark`（`components/brand/WhaleMark.tsx`，MIT 代码） |
| `apps/web/public/brand/deepseek-wordmark.svg` | Web 侧边栏「deepseek」字标 | **删除**；侧边栏改为 `WhaleMark` + 两行文字「ChatBot / for DeepSeek」 |

## 3. 🟡 保留项（低风险 / 需说明）

| 资产 | 界面位置 | 说明 |
|---|---|---|
| `ic_trash/pin/checklist/select_all/download/photo/camera/paperclip/plus/unpin/close/checked` 等 13 个通用图标 | 设置/附件/多选/来源面板 | 简单几何形状（删除、图钉、勾选、相机等），采用通用画法；未使用官方插画/品牌图形。若要求“零官方命名资源”，可后续逐个替换 |
| `res/raw/agreement_user.txt` / `agreement_privacy.txt` | 设置→用户协议/隐私政策离线全文 | 官方公开协议文本；设置页右上角已提供「在浏览器中打开」官方链接。公开可读不等于授权转载，但风险低；保留并注明出处 |
| `drawable/ic_whale*.xml`、`mipmap-*/ic_launcher*` | Android 欢迎页、Key 页、帮助页、分享卡、应用图标 | **版权**：自 MIT chat-demo 的鲸鱼资产拆分/描摹，可用；**商标**：鲸鱼尾巴仍是可识别品牌标识。Web 已改用自有 WhaleMark 且不再分发官方字标；Android 保留免责声明，上架应用商店前建议评估换独立标识 |
| `drawable-nodpi/voice_ink_{stella,tide}_{main,deep,edge,flow}.png` | 语音通话流体球贴图 | 用户确认**自制**，无版权问题 |
| `res/raw/tide_intro.wav` / `stella_intro.wav` | 设置→语音→音色试听 | 与 `apps/web/public/voice/*.wav` **sha256 完全一致**，来自 MIT chat-demo，可用 |
| `drawable/ic_ds_*.xml`（87 个） | 全应用 UI 图标 | 由 `gen_icons.py` 从 `apps/web/src/components/base/icons.tsx`（MIT）生成；其中 3 个朗读喇叭/音波由 MIT `IconPlayMediaOutline16` 的三段 path 拆出，可用 |

## 4. MIT 授权范围声明

- 根目录 `LICENSE`（MIT）仅覆盖本项目**原创代码**。
- 官方协议文本、鲸鱼品牌标识等第三方内容**不在 MIT 授权范围内**；`THIRD-PARTY.md` 已注明。
- `apps/web` 来自 MIT chat-demo 的部分保留其原始版权声明（`apps/web/LICENSE`）。
- MIT **不授予** DeepSeek 名称、鲸鱼图形等商标使用权。

## 5. 发版前自动检查

CI 应保证：

```sh
# 1) 不再引用官方提取资源
! grep -rE "R\.(drawable|raw)\.ic_off_|R\.raw\.(think|globe|flash|expert|auto_play).*_lottie" \
    apps/android/app/src/main/java

# 2) 不再有官方着色器来源声明
! grep -rn "res/02.agsl\|voice_mask.*原文一致" apps/android/app/src/main/java

# 3) 不再有 Lottie 依赖
! grep -rn "lottie" apps/android/app/build.gradle.kts apps/android/gradle/libs.versions.toml

# 4) i18n
python3 apps/android/tools/i18n_check.py
node apps/web/tools/i18n_check.mjs
```

## 6. 参考

- 第三方依赖与许可：[THIRD-PARTY.md](../THIRD-PARTY.md)
- Web 上游许可：[apps/web/LICENSE](../apps/web/LICENSE)
- 安全与密钥：[SECURITY.md](../SECURITY.md)
