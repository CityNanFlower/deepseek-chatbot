# DeepSeek 账号登录 + 自动创建/填入 API key：可行性、合规与设计

> 调研时间：2026-11-16。方法：官方文档/条款原文、开放平台前端静态 bundle、公开教程。
> 边界：**未做任何真实登录、注册、充值或建 key**；平台内部接口只做静态代码阅读，未发起请求。
> 证据等级：**A**=官方文档/条款原文；**B**=官方前端静态资源（可复现但非承诺接口）；**C**=第三方教程（仅佐证）。

## 0. 结论速览

| 问题                          | 结论                                                                          | 等级 |
| ----------------------------- | ----------------------------------------------------------------------------- | ---- |
| 第三方 OAuth2/OIDC/扫码授权   | **没有公开能力**：文档、条款、开发者入口均无                                  | A    |
| key 管理 API（建/列/删/改名） | **无公开接口**；只有平台网页内部的 cookie 接口                                | A/B  |
| 「chatbot key」是官方概念吗   | **不是**：key 只有 Name 字段，无类型、无默认名                                | A/B  |
| 客户端代登录 + 自动建 key     | **技术上官方自己做了（未公开通道），第三方不可用**；照抄=违规                 | B    |
| 合规推荐                      | 用户自填 key，或引导跳转平台自建后粘贴；**不代登录、不代建 key、不读 cookie** | A    |

## 1. 登录方式（platform.deepseek.com）

官方条款把开放平台定义为「使用 DeepSeek 的**统一账号**」（即与 chat.deepseek.com/App 同一账号体系）[A: 开放平台服务协议 2.1](https://cdn.deepseek.com/policies/zh-CN/deepseek-open-platform-terms-of-service.html)。

| 方式                          | 证据                                                                                                                                                                                  | 等级 |
| ----------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---- |
| 微信扫码                      | 前端 i18n `signInWithWechat:"使用微信扫码登录"`；[腾讯云教程](https://developer.cloud.tencent.com/article/2727785)、[智坞教程](https://zhidock.com/docs/api-key-deepseek/) 均描述扫码 | B/C  |
| 手机号 + 短信验证码           | 接口 `login_by_mobile_sms`、`create_sms_verification_code`；隐私政策收集手机号（实名制）                                                                                              | B/A  |
| 邮箱 + 验证码/密码            | 接口 `create_email_verification_code`、`register`；i18n `signInWithPassword:"密码登录"`；用户协议写「手机号码或第三方账号注册」                                                       | B/A  |
| Google                        | 平台首页 meta 文案 "Log in with Google"；i18n `signInWithGoogle*`                                                                                                                     | A/B  |
| Apple                         | 前端存在 `signInWithApple` 分支                                                                                                                                                       | B    |
| GitHub                        | **未找到公开资料**（前端全量检索无 GitHub 登录字样）                                                                                                                                  | —    |
| 面向第三方的扫码授权/开放登录 | **未找到公开资料**；文档与条款无 OAuth/OIDC/scope/应用注册概念                                                                                                                        | A    |

补充：条款允许用「第三方账号」注册，隐私政策提到「从第三方登录服务获取的账号信息」与 cookies，说明第三方登录是**平台作为 OAuth 客户端**去接 Google/Apple/微信，而不是平台对外提供 OAuth 服务端。

## 2. key 管理 API 与 key 形态

**公开文档没有 key 管理接口。** 文档站 49 篇（sitemap）只覆盖 chat/responses/messages/FIM、`GET /models`、[`GET /user/balance`](https://api-docs.deepseek.com/zh-cn/api/get-user-balance)、Files、search/fetch/OCR/TTS/ASR，没有任何 create/list/delete/rename API key 的条目（[sitemap](https://api-docs.deepseek.com/sitemap.xml)）。

**平台网页用的是内部接口**（B，仅静态可见，未调用）：
`/api/v0/users/get_api_keys`、`/api/v0/users/edit_api_keys`、`/api/v0/users/get_user_summary`、`/api/v0/usage/by_api_key/*`。
这些走登录 cookie，**未文档化、无 scope、无版本承诺**；第三方脚本调用即「未授权访问账号」，见 §4。

key 形态（B，前端文案）：

- 创建弹窗只有 **Name** 一个字段，可自定义、可留空；列表列是 Name / Key(脱敏) / Tracking ID / 创建日期 / 最新使用日期；**无「类型」字段**。
- **明文只在创建时显示一次**，之后无法再看，只能重建。
- **必须先完成实名认证**（个人或企业）才能创建：`apiKeyIdentityVerificationWarning:"你还未完成实名认证，请认证后再创建 API Key"`。
- 单账号有 key 数量上限（文案为变量插值）。
- 官方提醒："不要与他人共享你的 API key，或将其暴露在浏览器或其他客户端代码中"。

**「chatbot key」结论：不是官方术语。** 已检索的平台前端资源（入口 bundle + 两个主 chunk）无 `chatbot` 字样，官方文档也无该 key 类型/默认名（未找到公开资料）。合理推测是第三方教程/项目把「给聊天客户端用的 key」口头命名成 chatbot，或自建后端的代号；官方开源 demo [chat-demo](https://github.com/deepseek-ai/chat-demo) 存的是 localStorage `chat-demo:api-key`，也不叫 chatbot。**对外文档不要用这个词暗示官方能力。**

## 3. 登录态机制与一条未公开的授权通道

公开可查（A，[开放平台隐私政策](https://cdn.deepseek.com/policies/zh-CN/deepseek-open-platform-privacy-policy.html)）：使用 cookies 与第三方 cookies；分配**设备 ID、用户 ID**，多设备登录时用于「连续的登录体验及安全核验」；用 IP 识别异常登录。具体 cookie 名（如会话键名）**未找到公开资料**，本报告不猜。

前端静态资源里还能看到（B，未公开、未文档化）：

- 会话接口：`/auth-api/v0/users/login`、`login_by_mobile_sms`、`register`、`logout_all_sessions`；设备票据 `/auth_token/check_device|list|revoke`。
- 一条 **DeepSeek Harness 专用授权流**：路由 `HARNESS_AUTHORIZE / HARNESS_AUTHORIZED`，`POST /auth-api/v0/dsh/auth_approve`（入参 `authorize_id`，返回 `callback_url`），文案 "Sign up and log in to DeepSeek Harness with your current DeepSeek account"、"登录 DeepSeek 账号获取专属 API Key"、"Save and continue"，并提示 "Only sign in with a client you trust…"。
- 含义：**「用 DeepSeek 账号登录客户端并发放专属 key」在官方第一方产品里已经存在**，但只服务其自家 Harness 客户端，无任何第三方申请入口、scope 说明或条款授权。第三方复刻＝使用未公开接口，风险自负。

## 4. 合规红线（条款原文）

| 行为                                     | 条款依据                                                                                                 | 判定                   |
| ---------------------------------------- | -------------------------------------------------------------------------------------------------------- | ---------------------- |
| 代用户登录其账号                         | 用户协议 2.3(4)「不得以任何形式将账号转让、出借、出租或提供给他人使用」；2.3(1) 不得「代他人注册或使用」 | 违规                   |
| 托管/共享一把 key 给多用户               | 开放平台协议 2.4「不要与他人共享或对外公开您的 API key，不要将其暴露在浏览器或其他客户端代码中」         | 违规（费用与损失自担） |
| 用用户 cookie 调内部接口建 key           | 用户协议 3.5(1)「访问未经授权的服务器/账号」；开放平台协议要求妥善保管凭证                               | 违规，且属未授权访问   |
| 客户端内自动点击平台页面                 | 3.5(3) 禁止「机器人、爬虫、其他自动设置」抓取/复制服务内容；3.5(1) 禁止未授权探测                        | 高风险违规             |
| 逆向内部接口/前端逻辑绕过限制            | 3.5(3) 禁止反向工程、反编译                                                                              | 违规                   |
| 使用他人账号的登录态做产品功能（非本人） | 用户协议 2.3(2) 账号行为责任归账号持有人                                                                 | 不可控风险             |

后果（A）：平台可「警示提醒、限期改正、限制账号功能、暂停使用、关闭账号、禁止重新注册、删除相关内容」，无需事先通知；涉嫌违法还会报送主管部门（[用户协议 8.2](https://cdn.deepseek.com/policies/zh-CN/deepseek-terms-of-use.html)；开放平台协议同名条款）。共享 key 还常见「连坐」：同 key/同设备指纹/同 IP 段批量异常会一起被风控。

## 5. 方案对比

| 方案                                | 做法                                                                             | 优点                               | 缺点                                                                                                                                                               | 难度 |
| ----------------------------------- | -------------------------------------------------------------------------------- | ---------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ---- |
| a 用户自填 key（现状）              | 设置里粘贴                                                                       | 零合规风险、零后端、官方 demo 同款 | 门槛高、流失大、key 明文在本地                                                                                                                                     | S    |
| b 引导跳转 + 粘贴                   | 按钮 deeplink 到 `platform.deepseek.com/api_keys`，回来自动校验 `/models` 后保存 | 合规、转化明显提升                 | 仍有复制粘贴；需处理未实名用户                                                                                                                                     | S    |
| c 内嵌 WebView 让用户自己登录并复制 | 只做展示，不读 cookie/DOM                                                        | 少跳浏览器，体验顺                 | 平台可能拦 WebView/UA；**绝不能注入 JS 或抓取页面**，否则等于 c 变违规；登录后 key 仍需用户手动复制                                                                | M    |
| d 浏览器扩展读已登录页              | 扩展抓取当次创建的 key                                                           | 体验最顺                           | 违反 2.4（暴露在客户端）、3.5；商店审核与信任风险                                                                                                                  | M    |
| e 自建后端代理，存运营方一把 key    | BFF 转发，前端不带 key                                                           | 体验最好、可限额、可审计           | 成本与滥用全自负；需内容安全/大模型登记/AI 标识（官方明确要求，[build_a_chatbot](https://api-docs.deepseek.com/zh-cn/guides/build_a_chatbot)）；key 泄露即全站停摆 | L    |
| f 假设有 OAuth：只用身份            | 登录拿 openid，key 仍用户自建                                                    | 身份与计费解耦，最理想             | **官方无此能力**（未找到公开资料），只能等开放                                                                                                                     | —    |
| g 本地 agent 自动化                 | 用户电脑小程序驱动浏览器建 key                                                   | 全自动                             | 仍是自动化操作平台 UI，违规；跨平台维护成本高                                                                                                                      | L    |

## 6. 推荐设计：身份与 key 托管拆开

1. **身份层**：自建账号（邮箱/手机号/第三方登录由你方自己接），**不要**试图拿 DeepSeek 账号当登录凭证——官方没有开放 OAuth，任何「DeepSeek 登录」都只能是用户在自己浏览器里完成的一次性动作，不能当身份源。
2. **key 层**：key 属于用户，存在客户端本地（Keychain/加密存储），明文不进你的服务器、不进日志、不进崩溃上报；只在内存里用于请求。
3. **入口层**：`创建 API Key` 按钮 → 打开 `https://platform.deepseek.com/api_keys`（带上「复制后回来粘贴」的引导图）→ 回来用 `GET /models` 校验 → 保存。未实名用户提前提示「需在平台完成实名认证」。
4. **服务端只做可选增强**：确实要免 key 体验时，用方案 e 的**运营方自有 key + 配额 + 内容安全**，并明确告知用户「额度由平台方提供、对话经我方服务器」；绝不复用用户 key。
5. **审计与撤销**：记录 key 的 Tracking ID/名称便于用户自查；提供「一键清除本地 key」；不实现 key 轮换自动化（无公开 API）。

## 7. 技术上最多能做到哪一步

- **第一方（DeepSeek 自家客户端）**：登录 → 发放/保存专属 key，官方已实现（未公开通道，B）。
- **第三方合规上限**：只能「引导 + 用户手动完成」。可做到：deeplink 直达、WebView 展示登录页、复制粘贴、`/models` 自动校验、本地加密存储。
- **做不到且不该做**：无 OAuth 的「一键登录」；用 cookie 调内部接口建 key；读取登录态页面；共享一把 key 当公共额度。
- 若未来官方开放 OAuth：只拿身份（openid + 昵称/邮箱），key 仍走用户自建；身份、计费、额度三者解耦。

## 8. 未找到公开资料 / 未确认

- 官方 OAuth2/OIDC/扫码授权、第三方应用注册与 scope：未找到。
- 公开的 key 管理 API：未找到。
- 官方 App/网页具体 cookie 名、会话时长、设备登录上限：未找到（隐私政策只描述设备 ID/用户 ID 与跨设备登录）。
- 「chatbot key」的官方定义或默认命名：未找到。
- Harness 授权流是否对合作方开放、有无审核：未找到（前端无申请入口、条款无提及）。

## 9. 参考

- 开放平台：https://platform.deepseek.com/ ｜ API keys 页：https://platform.deepseek.com/api_keys
- API 文档：https://api-docs.deepseek.com/zh-cn/ ｜余额：https://api-docs.deepseek.com/zh-cn/api/get-user-balance ｜Chatbot 指南：https://api-docs.deepseek.com/zh-cn/guides/build_a_chatbot
- 用户协议：https://cdn.deepseek.com/policies/zh-CN/deepseek-terms-of-use.html
- 开放平台服务协议：https://cdn.deepseek.com/policies/zh-CN/deepseek-open-platform-terms-of-service.html
- 开放平台隐私政策：https://cdn.deepseek.com/policies/zh-CN/deepseek-open-platform-privacy-policy.html
- 官方 demo：https://github.com/deepseek-ai/chat-demo
- 前端静态资源（B，哈希会变）：https://fe-static.deepseek.com/platform/static/719.be73d6234f.js
- 第三方教程（C）：https://developer.cloud.tencent.com/article/2727785 ｜ https://zhidock.com/docs/api-key-deepseek/
