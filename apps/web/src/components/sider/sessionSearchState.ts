import { create } from 'zustand'

/** 侧边栏搜索面板开关与关键词；收起态胶囊 tab 与展开态头部共用。 */
export const useSessionSearch = create<{ open: boolean; query: string }>(() => ({
  open: false,
  query: '',
}))

export const setSessionSearchOpen = (open: boolean) => useSessionSearch.setState({ open })

export const setSessionSearchQuery = (query: string) => useSessionSearch.setState({ query })
