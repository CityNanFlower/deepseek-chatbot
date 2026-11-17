# 安全说明

- 这是 BYOK 客户端：API Key 由用户自己提供，仅保存在本机。
- Web：Key 存在 `localStorage`，不会写入归档导出、分享内容或日志。
- Android：Key 使用 Android Keystore + AES-GCM 加密后存储；不参与备份/导出。
- 会话归档不包含 API Key、设置、非图片附件原件。
- 分享链接（若启用）：内容在客户端 AES-256-GCM 加密，密钥只放在 URL `#fragment`，服务端只存密文；TTL/deleteToken 可撤销。
- 漏洞或隐私问题请勿公开 Issue 贴 Key/会话内容；请通过仓库 Security 私下联系维护者。
