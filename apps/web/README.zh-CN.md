# Web 客户端（简体中文）

React + TypeScript + rspack + zustand + IndexedDB。面向**桌面/平板浏览器**；手机浏览器是轻量回退，不提供语音通话。

## 运行

```sh
pnpm install
pnpm dev      # http://localhost:8090
pnpm check    # type + lint
pnpm build    # dist/
```

## 与 App 的分工

- 保留：文字聊天、模式/预设、深度思考/搜索、附件、上下文管理器、用量、导入导出、分享、朗读、桌面快捷键。
- 不提供：实时语音通话、震动反馈、原生相机、系统级分享面板（用浏览器分享/下载替代）。
- 手机 Web：聊天/历史/导入导出/分享可用即可，不追求与 App 全功能对齐。

## 归档

导出固定 Portable v3（`export_format_version: 3`），扩展放 `x_deepseek_chatbot`；详见根目录 `docs/archive-portable-v3.md`。
