import { create } from 'zustand'
import { useSettings } from '../../services/settings.js'

/** 设置弹窗的分组：通用 / 账号 / 数据 / 服务协议 / 个性预设 / 开发工具 */
export type SettingsSection =
  | 'general'
  | 'account'
  | 'data'
  | 'agreement'
  | 'personalize'
  | 'developer'

/** 移动端可直接打开的二级页 */
export type SettingsMobileSub = 'context' | 'help' | null

/** 默认选中分组：对齐官方 web 端落在「通用设置」 */
export const defaultSettingsSection: SettingsSection = 'general'

/** 设置弹窗：侧边栏底部、没有 API Key 时的操作与 401 提示都可以打开；section 为打开时选中的分组 */
export const useSettingsDialog = create<{
  open: boolean
  section: SettingsSection
  mobileSub: SettingsMobileSub
  /** 上下文与记忆是否由会话内状态卡打开（用于预选当前会话；从设置进入时不预选） */
  contextFromSession: boolean
}>(() => ({
  open: false,
  section: defaultSettingsSection,
  mobileSub: null,
  contextFromSession: false,
}))

export const openSettings = (section: SettingsSection) =>
  useSettingsDialog.setState({ open: true, section, mobileSub: null, contextFromSession: false })

/** 移动端从上下文状态卡直接进入「上下文与记忆」二级页；桌面端落到开发工具分组 */
export const openContextManager = () =>
  useSettingsDialog.setState({
    open: true,
    section: 'developer',
    mobileSub: 'context',
    contextFromSession: true,
  })

export const closeSettings = () => useSettingsDialog.setState({ open: false, mobileSub: null })

/** 没有 API Key 时打开设置并选中 API Key 所在的「账号管理」，返回是否已有 Key */
export const ensureApiKey = () => {
  if (useSettings.getState().apiKey) {
    return true
  }
  openSettings('account')
  return false
}
