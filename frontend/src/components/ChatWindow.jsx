import { useEffect, useRef } from 'react'
import { Bot } from 'lucide-react'
import MessageBubble from './MessageBubble'
import { useChatStore } from '../hooks/useStore'

const SUGGESTIONS = [
  'Analyze recent error logs from Splunk',
  'Summarize the uploaded document',
  'Diagnose why a user is facing login issues',
  'What is the health status of our services?',
]

export default function ChatWindow({ onSuggestion }) {
  const messages    = useChatStore((s) => s.messages)
  const streaming   = useChatStore((s) => s.streaming)
  const streamBuf   = useChatStore((s) => s.streamBuffer)
  const activeId    = useChatStore((s) => s.activeSessionId)
  const bottomRef   = useRef(null)

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [messages, streamBuf])

  if (!activeId && messages.length === 0) {
    return (
      <div className="chat-window">
        <div className="chat-empty">
          <div className="chat-empty-icon">🛡️</div>
          <h2>Welcome to SentryAI</h2>
          <p>
            Your intelligent AI assistant with RAG documents,
            MCP connectors, and multi-provider LLM support.
          </p>
          <div className="suggestion-chips">
            {SUGGESTIONS.map((s, i) => (
              <button key={i} className="chip" onClick={() => onSuggestion(s)}>{s}</button>
            ))}
          </div>
        </div>
      </div>
    )
  }

  return (
    <div className="chat-window" id="chat-window">
      {messages.map((msg) => (
        <MessageBubble key={msg.id || msg.createdAt} message={msg} />
      ))}

      {/* Streaming message in progress */}
      {streaming && streamBuf && (
        <MessageBubble 
          message={{ 
            role: 'ASSISTANT', 
            content: streamBuf,
            id: 'streaming-now'
          }} 
        />
      )}

      {/* Thinking indicator */}
      {streaming && !streamBuf && (
        <div className="msg-row assistant">
          <div className="msg-avatar assistant"><Bot size={16} /></div>
          <div className="msg-bubble assistant" style={{ color: 'var(--text-muted)', fontSize: '0.85rem' }}>
            <span className="spinner" style={{ marginRight: 8 }} />
            Thinking…
          </div>
        </div>
      )}

      <div ref={bottomRef} />
    </div>
  )
}
