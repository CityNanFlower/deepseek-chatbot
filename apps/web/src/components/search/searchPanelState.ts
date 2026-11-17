import { create } from 'zustand'
import type { Source } from '../../services/chat/view.js'

/** 右侧「搜索结果」面板：同一入口再次点击收起，换入口时替换内容 */
type SearchPanelState = {
  /** 打开面板的入口，用于判断再次点击是否收起 */
  entry: string | null
  sources: Source[]
}

export const useSearchPanel = create<SearchPanelState>(() => ({ entry: null, sources: [] }))

export const toggleSearchPanel = (entry: string, sources: Source[]) =>
  useSearchPanel.setState((state) => (state.entry === entry ? { entry: null } : { entry, sources }))

// 收起时保留 sources，让退出动画期间面板仍有内容
export const closeSearchPanel = () => useSearchPanel.setState({ entry: null })
