import { create } from 'zustand'

/** 帮助与反馈：独立全屏页，仅从头像菜单进入 */
export const useHelpPage = create<{ open: boolean }>(() => ({ open: false }))

export const openHelpPage = () => useHelpPage.setState({ open: true })
export const closeHelpPage = () => useHelpPage.setState({ open: false })
