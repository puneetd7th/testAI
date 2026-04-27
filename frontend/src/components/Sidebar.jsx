import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { MessageSquare, Plus, Trash2, Settings, LogOut, Bot } from 'lucide-react'
import { chatApi } from '../services/api'
import { useAuthStore, useChatStore } from '../hooks/useStore'

export default function Sidebar({ onOpenConfig }) {
  const user         = useAuthStore((s) => s.user)
  const logout       = useAuthStore((s) => s.logout)
  const sessions     = useChatStore((s) => s.sessions)
  const activeId     = useChatStore((s) => s.activeSessionId)
  const setSessions  = useChatStore((s) => s.setSessions)
  const setActive    = useChatStore((s) => s.setActiveSession)
  const addSession   = useChatStore((s) => s.addSession)
  const removeSession= useChatStore((s) => s.removeSession)
  const setMessages  = useChatStore((s) => s.setMessages)
  const navigate     = useNavigate()

  useEffect(() => {
    chatApi.getSessions().then(r => setSessions(r.data)).catch(() => {})
  }, [])

  const handleNewChat = async () => {
    const { data } = await chatApi.createSession('New Chat')
    addSession(data)
    setActive(data.id)
    setMessages([])
  }

  const handleSelect = async (id) => {
    setActive(id)
    const { data } = await chatApi.getMessages(id)
    setMessages(data)
  }

  const handleDelete = async (e, id) => {
    e.stopPropagation()
    await chatApi.deleteSession(id)
    removeSession(id)
    if (activeId === id) { setActive(null); setMessages([]) }
  }

  const handleLogout = () => { logout(); navigate('/login') }

  const initials = user?.displayName?.split(' ').map(w => w[0]).join('').toUpperCase().slice(0, 2) || '?'

  return (
    <aside className="sidebar">
      <div className="sidebar-header">
        <div className="sidebar-logo">
          <div className="sidebar-logo-icon">🛡️</div>
          SentryAI
        </div>
        <button id="btn-new-chat" className="btn-new-chat" onClick={handleNewChat}>
          <Plus size={16} /> New Chat
        </button>
      </div>

      <div className="sidebar-sessions">
        {sessions.length === 0 && (
          <p style={{ padding: '16px 12px', fontSize: '0.82rem', color: 'var(--text-muted)' }}>
            No conversations yet
          </p>
        )}
        {sessions.map(s => (
          <div
            key={s.id}
            id={`session-${s.id}`}
            className={`session-item ${s.id === activeId ? 'active' : ''}`}
            onClick={() => handleSelect(s.id)}
          >
            <MessageSquare size={14} style={{ flexShrink: 0 }} />
            <span className="session-title">{s.title}</span>
            <button
              className="session-delete"
              onClick={(e) => handleDelete(e, s.id)}
              title="Delete"
            >
              <Trash2 size={13} />
            </button>
          </div>
        ))}
      </div>

      <div className="sidebar-footer">
        <div className="sidebar-user">
          <div className="sidebar-avatar">{initials}</div>
          <div>
            <div style={{ fontWeight: 600, color: 'var(--text-secondary)', fontSize: '0.82rem' }}>
              {user?.displayName}
            </div>
            <div style={{ fontSize: '0.72rem' }}>{user?.role}</div>
          </div>
        </div>
        <div style={{ display: 'flex', gap: 4 }}>
          {user?.role === 'ADMIN' && (
            <button id="btn-config" className="btn-icon" onClick={onOpenConfig} title="Settings">
              <Settings size={16} />
            </button>
          )}
          <button id="btn-logout" className="btn-icon" onClick={handleLogout} title="Logout">
            <LogOut size={16} />
          </button>
        </div>
      </div>
    </aside>
  )
}
