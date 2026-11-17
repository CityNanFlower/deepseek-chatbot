import { create } from 'zustand'

/** 移动端键盘拉起或附件面板展开时，隐藏输入框下方的 AI 生成提示行 */
export const useCaveatHidden = create(() => ({ hidden: false }))

export const setCaveatHidden = (hidden: boolean) => useCaveatHidden.setState({ hidden })
