## 概要

<!-- 这个 PR 解决什么问题？一句话说明。 -->

## 类型

- [ ] feat（新功能）
- [ ] fix（修复）
- [ ] refactor（重构，无行为变化）
- [ ] docs / chore / test

## 改动点

<!-- 关键文件与行为变化；有协议/归档/数据模型变化必须写明兼容性。 -->

## 验证

- [ ] `:shared:test` 通过
- [ ] `:app:assembleDebug` 通过（`EXIT=${PIPESTATUS[0]}` 已确认）
- [ ] Web 改动：`pnpm check && pnpm build` 通过
- [ ] 真机/模拟器验证（设备、构建号、步骤）
- [ ] UI 改动附截图（中英各一张更佳，已去除个人信息）

## 检查清单

- [ ] 新增用户可见文字已走 `tr()`，无英文环境露中文
- [ ] 持久化模型新增字段为 `T? = null`，旧会话可正常解析
- [ ] 未提交 API Key、`keystore.properties`、`local.properties`、构建产物
- [ ] 未引入官方 APK 提取资产；新资产已在 `THIRD-PARTY.md` 登记
- [ ] 核心逻辑有单测；bug 修复附复现数据或单测
- [ ] 未把新职责继续塞进 `ChatViewModel`
