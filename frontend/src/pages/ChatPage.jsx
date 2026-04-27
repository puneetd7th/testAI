import { useState } from 'react'
import { Settings } from 'lucide-react'
import Sidebar from '../components/Sidebar'
import ChatWindow from '../components/ChatWindow'
import InputBar from '../components/InputBar'
import ConfigPanel from '../components/ConfigPanel'
import { useChatStore } from '../hooks/useStore'

export default function ChatPage() {
  const [showConfig, setShowConfig]   = useState(false)
  const [provider, setProvider]       = useState('OPENAI')
  const activeId  = useChatStore((s) => s.activeSessionId)
  const sessions  = useChatStore((s) => s.sessions)

  const activeSession = sessions.find(s => s.id === activeId)

  const handleSuggestion = (text) => {
    // Pre-fill the input bar via a custom event
    const el = document.getElementById('chat-input')
    if (el) {
      const nativeInputValueSetter = Object.getOwnPropertyDescriptor(window.HTMLTextAreaElement.prototype, 'value').set
      nativeInputValueSetter.call(el, text)
      el.dispatchEvent(new Event('input', { bubbles: true }))
      el.focus()
    }
  }

  return (
    <div className="app-layout">
      <Sidebar onOpenConfig={() => setShowConfig(true)} />

      <div className="main-area">
        {/* Header */}
        <div className="main-header">
          <div className="main-header-title">
            {activeSession?.title || 'SentryAI Chat'}
          </div>
          <div className="header-actions">
            <span className="provider-badge">{provider}</span>
            <button
              id="btn-header-settings"
              className="btn-icon"
              onClick={() => setShowConfig(v => !v)}
              title="Settings"
            >
              <Settings size={17} />
            </button>
          </div>
        </div>

        <ChatWindow onSuggestion={handleSuggestion} />
        <InputBar selectedProvider={provider} />
      </div>

      {/* Config panel overlay */}
      {showConfig && (
        <>
          <div
            onClick={() => setShowConfig(false)}
            style={{
              position: 'fixed', inset: 0,
              background: 'rgba(0,0,0,0.4)', zIndex: 99,
            }}
          />
          <ConfigPanel onClose={() => setShowConfig(false)} />
        </>
      )}
    </div>
  )
}
