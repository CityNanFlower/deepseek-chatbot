import { create } from 'zustand'

/**
 * 设置内「最内层返回」处理器（双端返回键共用）。
 *
 * 约定：任何设置内子视图若自带内部层级（例如预设管理里的编辑器、后续可能的详情页），
 * 必须在挂载期间通过 `setInnerBack` 注册「返回上一级」动作，卸载/层级变化时清空或更新。
 * 桌面标题栏的返回键与移动端页头的返回键都会**优先**调用它，其次才按分组/子页父级返回，
 * 避免「点进某一项后返回直接把设置退出去」这类层级错乱。
 */
type SettingsBackState = {
  innerBack: (() => void) | null
  setInnerBack: (handler: (() => void) | null) => void
}

export const useSettingsBack = create<SettingsBackState>((set) => ({
  innerBack: null,
  setInnerBack: (innerBack) => set({ innerBack }),
}))

/** 非组件环境（返回键回调）读取当前最内层处理器 */
export const getInnerBack = (): (() => void) | null => useSettingsBack.getState().innerBack
