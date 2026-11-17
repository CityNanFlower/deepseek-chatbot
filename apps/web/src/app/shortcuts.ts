/**
 * 全局快捷键体系（v1：Esc）。
 *
 * 设计约定（新增任何浮层/层级必须遵守）：
 * 1. 打开期间调用 `pushEscLayer(handler)` 注册处理器，关闭/卸载时执行返回的清理函数；
 * 2. 处理器按**后进先出**执行（最后打开的层最先收到 Esc），返回 `true` 表示已消费；
 * 3. Esc 的统一语义 = **返回上一级**：浮层（菜单/下拉/抽屉/确认框）→ 设置内层级
 *    （编辑器等）→ 子页面父级 → 根页关闭；与双端返回按钮走同一套层级解析；
 * 4. 返回 `false` 表示让行（例如分享选择的 Esc 在设置弹窗打开时让给设置处理）；
 * 5. App 只绑定一次捕获阶段监听（`bindEscShortcuts`），组件不要再自建 window Esc 监听。
 */
type EscLayer = {
  handle: () => boolean
}

const layers: EscLayer[] = []

/** 注册一层 Esc 处理（后进先出）；返回清理函数，在关闭/卸载时调用 */
export const pushEscLayer = (handle: () => boolean): (() => void) => {
  const layer: EscLayer = { handle }
  layers.push(layer)
  return () => {
    const index = layers.indexOf(layer)
    if (index !== -1) {
      layers.splice(index, 1)
    }
  }
}

/** App 挂载时绑定一次：捕获阶段拦截，命中最上层已消费就停止传播 */
export const bindEscShortcuts = (): (() => void) => {
  const onKeyDown = (event: KeyboardEvent) => {
    if (event.key !== 'Escape') {
      return
    }
    for (let index = layers.length - 1; index >= 0; index -= 1) {
      if (layers[index].handle()) {
        event.stopPropagation()
        event.preventDefault()
        return
      }
    }
  }
  window.addEventListener('keydown', onKeyDown, true)
  return () => window.removeEventListener('keydown', onKeyDown, true)
}
