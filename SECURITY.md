# 安全说明

## 支持范围

- 当前维护版本：**0.1.x**（Android / Web）。
- 安全修复会优先进入最新版本；旧版本不保证回补。

## 报告漏洞

- 请使用 GitHub 的 **Private vulnerability reporting / Security Advisories**（仓库 Security 标签页），不要公开 Issue。
- 请勿在 Issue、截图或日志中粘贴 API Key、完整会话内容或个人信息。
- 报告请包含：版本、平台、复现步骤、影响范围；如可能附最小复现。
- 维护者会尽快确认；修复发布前请勿公开细节。

## API Key 与凭据

- 本项目是 **BYOK** 客户端：Key 由用户自己提供，不代登录、不代注册、不上传 Key。
- **Web**：Key 存在浏览器 `localStorage`；不会写入归档导出、分享内容或日志。
- **Android**：Key 使用 Android Keystore + AES-256-GCM 加密后存入独立的 `deepseek-secret.xml`：
  - 该文件已从**云备份**与**换机迁移**中排除；
  - Keystore 密钥本身不参与备份；
  - 解密失败（换机/清除 Keystore）时删除密文并要求重新输入，绝不回退明文；
  - Key 不进入归档、分享卡、日志、崩溃上报。
- 分享链接（若启用）：内容在客户端 AES-256-GCM 加密，密钥只放在 URL `#fragment`，服务端只存密文；TTL/deleteToken 可撤销。

## 数据存储与备份

- 会话、附件、设置默认只存本机，不上传开发者服务器。
- 归档导出（Portable v3 ZIP）只含会话与图片附件；**不含 API Key、设置、非图片附件原件**。
- 系统备份：
  - 云备份：仅会话 + 设置（附件体积不可控，排除）；
  - 换机迁移：会话 + 图片 + 附件（同样不含 Key 密文）。
- 卸载会清除本机会话；需要保留请先使用应用内「导出全部会话」。

## 网络请求

- 访问用户配置的 DeepSeek API（对话/搜索/文件/语音/余额）。
- **时区解析**：为让 `latest_reminder` 的日期/星期与服务端一致，可能依次请求 `ipapi.co`、`worldtimeapi.org`、`cloudflare.com`，仅获取出口 IP 所在时区；不发送任何会话内容，结果仅进程内缓存，失败回退设备时区。
- 检查更新访问 GitHub Releases API；不上报任何设备或会话信息。
- 本项目**没有**第三方统计、广告或崩溃上报 SDK。
- 应用内不请求第三方 favicon 服务；来源图标在本地绘制。

## 日志

- 不记录 API Key、请求头、完整对话内容。
- 部分 ROM（华为/EMUI 等）默认吞掉 `Log.d`；诊断优先使用落库字段或本地文件，不依赖日志。

## 依赖与构建

- Release 构建启用 R8 与资源收缩；签名密钥 `keystore.properties` / `*.jks` 不入库。
- CI 执行单元测试、构建、secret 扫描；发现密钥误提交会阻止合并。
