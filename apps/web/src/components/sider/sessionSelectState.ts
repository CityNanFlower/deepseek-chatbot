import { create } from 'zustand'

type SessionSelectState = {
  selecting: boolean
  selected: string[]
}

export const useSessionSelect = create<SessionSelectState>(() => ({
  selecting: false,
  selected: [],
}))

export const startSessionSelect = (id?: string) =>
  useSessionSelect.setState({ selecting: true, selected: id ? [id] : [] })

export const exitSessionSelect = () => useSessionSelect.setState({ selecting: false, selected: [] })

export const toggleSessionSelected = (id: string) =>
  useSessionSelect.setState((state) => ({
    selected: state.selected.includes(id)
      ? state.selected.filter((item) => item !== id)
      : [...state.selected, id],
  }))
