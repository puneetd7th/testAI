import { create } from 'zustand'
import { persist } from 'zustand/middleware'

export const useAuthStore = create(
  persist(
    (set) => ({
      token: null,
      user: null,
      isAuthenticated: false,
      login: (token, user) => {
        localStorage.setItem('token', token)
        set({ token, user, isAuthenticated: true })
      },
      logout: () => {
        localStorage.removeItem('token')
        set({ token: null, user: null, isAuthenticated: false })
      },
    }),
    { name: 'sentryai-auth' }
  )
)

export const useChatStore = create((set, get) => ({
  sessions: [],
  activeSessionId: null,
  messages: [],
  streaming: false,
  streamBuffer: '',

  setSessions: (sessions) => set({ sessions }),
  setActiveSession: (id) => set({ activeSessionId: id, messages: [], streamBuffer: '' }),
  setMessages: (messages) => set({ messages }),
  addMessage: (msg) => set((s) => ({ messages: [...s.messages, msg] })),
  setStreaming: (v) => set({ streaming: v }),
  appendStream: (chunk) => set((s) => ({ streamBuffer: s.streamBuffer + chunk })),
  finalizeStream: () => {
    const { streamBuffer, messages } = get()
    if (!streamBuffer) return
    set({
      messages: [...messages, { id: Date.now(), role: 'ASSISTANT', content: streamBuffer }],
      streamBuffer: '',
      streaming: false,
    })
  },
  clearStream: () => set({ streamBuffer: '', streaming: false }),

  addSession: (session) => set((s) => ({ sessions: [session, ...s.sessions] })),
  removeSession: (id) =>
    set((s) => ({ sessions: s.sessions.filter((x) => x.id !== id) })),
  updateSessionTitle: (id, title) =>
    set((s) => ({
      sessions: s.sessions.map((x) => (x.id === id ? { ...x, title } : x)),
    })),
}))
