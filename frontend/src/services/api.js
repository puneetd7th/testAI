import axios from 'axios'

const api = axios.create({ baseURL: '/api' })

// Attach JWT from localStorage
api.interceptors.request.use(cfg => {
  const token = localStorage.getItem('token')
  if (token) cfg.headers.Authorization = `Bearer ${token}`
  return cfg
})

// Auto-logout on 401
api.interceptors.response.use(
  r => r,
  err => {
    if (err.response?.status === 401) {
      localStorage.removeItem('token')
      window.location.href = '/login'
    }
    return Promise.reject(err)
  }
)

// ── Auth ──────────────────────────────────────────────────────────────
export const authApi = {
  login: (email, password) => api.post('/auth/login', { email, password }),
  register: (email, password, displayName) =>
    api.post('/auth/register', { email, password, displayName }),
}

// ── Chat ──────────────────────────────────────────────────────────────
export const chatApi = {
  send: (message, sessionId, provider) =>
    api.post('/chat', { message, sessionId, provider }),

  stream: (message, sessionId, onChunk, onDone, onError) => {
    const token = localStorage.getItem('token')
    const ctrl = new AbortController()
    
    fetch('/api/chat/stream', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token}`,
        Accept: 'text/event-stream',
      },
      body: JSON.stringify({ message, sessionId }),
      signal: ctrl.signal,
    }).then(async res => {
      if (!res.ok) throw new Error(`HTTP ${res.status}`)
      
      const reader = res.body.getReader()
      const decoder = new TextDecoder()
      let buffer = ''

      while (true) {
        const { done, value } = await reader.read()
        if (done) break

        buffer += decoder.decode(value, { stream: true })
        
        const lines = buffer.split('\n')
        buffer = lines.pop() // Keep the last (possibly incomplete) line in the buffer

        for (const line of lines) {
          const trimmedLine = line.trim()
          if (!trimmedLine) continue
          
          // Match "data: content" or "data:content"
          const match = line.match(/^data:\s?(.*)$/)
          if (match) {
            let data = match[1]
            
            // If the data is empty, it's often a newline sent from the server
            if (data === '' && line.endsWith(':')) {
               data = '\n';
            }

            // Sometimes the data itself is prefixed with "data:" if there's a double-wrap
            if (data.startsWith('data:')) {
              data = data.slice(5).trim()
            }

            if (data === '[DONE]') {
              onDone?.()
              return
            }
            onChunk(data)
          }
        }
      }
      onDone?.()
    }).catch(err => {
      // If the user aborted, we still want to finalize the stream
      if (err.name === 'AbortError') {
        onDone?.()
      } else {
        onError?.(err)
      }
    })
    
    return () => ctrl.abort()
  },

  getSessions: () => api.get('/chat/sessions'),
  createSession: (title) => api.post('/chat/sessions', { title }),
  getMessages: (sessionId) => api.get(`/chat/sessions/${sessionId}/messages`),
  deleteSession: (sessionId) => api.delete(`/chat/sessions/${sessionId}`),
  renameSession: (sessionId, title) => api.patch(`/chat/sessions/${sessionId}/title`, { title }),
}

// ── RAG ───────────────────────────────────────────────────────────────
export const ragApi = {
  upload: (file, sessionId) => {
    const fd = new FormData()
    fd.append('file', file)
    if (sessionId) fd.append('sessionId', sessionId)
    return api.post('/rag/upload', fd)
  },
}

// ── Admin ─────────────────────────────────────────────────────────────
export const adminApi = {
  getProviders: () => api.get('/admin/providers'),
  upsertProvider: (data) => api.post('/admin/providers', data),
  setActive: (id) => api.put(`/admin/providers/${id}/active`),
  deleteProvider: (id) => api.delete(`/admin/providers/${id}`),
  getHealth: () => api.get('/admin/providers/health'),
  getConnectors: () => api.get('/admin/connectors'),
  getDocuments: () => api.get('/rag/documents'),
  deleteDocument: (id) => api.delete(`/rag/documents/${id}`),
}

export default api
