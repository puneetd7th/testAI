import { useState, useRef, useEffect } from 'react'
import { Send, Paperclip, Square, Zap } from 'lucide-react'
import { ragApi, chatApi } from '../services/api'
import { useChatStore, useAuthStore } from '../hooks/useStore'
import toast from 'react-hot-toast'

export default function InputBar({ selectedProvider }) {
  const [text, setText]         = useState('')
  const [uploading, setUploading] = useState(false)
  const textRef  = useRef(null)
  const fileRef  = useRef(null)
  const stopRef  = useRef(null)

  const user        = useAuthStore((s) => s.user)
  const streaming   = useChatStore((s) => s.streaming)
  const activeId    = useChatStore((s) => s.activeSessionId)
  const addSession  = useChatStore((s) => s.addSession)
  const setActive   = useChatStore((s) => s.setActiveSession)
  const addMessage  = useChatStore((s) => s.addMessage)
  const setStreaming = useChatStore((s) => s.setStreaming)
  const appendStream = useChatStore((s) => s.appendStream)
  const finalizeStream = useChatStore((s) => s.finalizeStream)
  const createSession = useChatStore((s) => s.setActive)

  // Auto-resize textarea
  useEffect(() => {
    const el = textRef.current
    if (!el) return
    el.style.height = 'auto'
    el.style.height = Math.min(el.scrollHeight, 180) + 'px'
  }, [text])

  const resolveSession = async () => {
    if (activeId) return activeId
    const { data } = await chatApi.createSession('New Chat')
    addSession(data)
    setActive(data.id)
    return data.id
  }

  const sendMessage = async () => {
    const msg = text.trim()
    if (!msg || streaming) return
    setText('')

    const sessionId = await resolveSession()

    // Optimistically add user message
    addMessage({ id: Date.now(), role: 'USER', content: msg })
    setStreaming(true)

    // Stream response
    const stop = chatApi.stream(
      msg, sessionId,
      (chunk) => appendStream(chunk),
      () => finalizeStream(),
      (err) => {
        finalizeStream()
        if (err.name !== 'AbortError') toast.error('Stream error — retrying with sync…')
      }
    )
    stopRef.current = stop
  }

  const stopStream = () => {
    stopRef.current?.()
    finalizeStream()
  }

  const handleKeyDown = (e) => {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault()
      sendMessage()
    }
  }

  const handleFileUpload = async (e) => {
    const file = e.target.files[0]
    if (!file) return
    setUploading(true)
    try {
      const sessionId = await resolveSession()
      await ragApi.upload(file, sessionId)
      toast.success(`"${file.name}" uploaded and indexed!`)
    } catch { toast.error('Upload failed') }
    finally { setUploading(false); e.target.value = '' }
  }

  return (
    <div className="input-area">
      <div className="input-inner">
        <div className="input-box">
          <textarea
            ref={textRef}
            id="chat-input"
            value={text}
            onChange={(e) => setText(e.target.value)}
            onKeyDown={handleKeyDown}
            placeholder="Message SentryAI…"
            rows={1}
            disabled={streaming}
          />
          <div className="input-actions">
            <button
              id="btn-upload"
              className="btn-icon"
              onClick={() => fileRef.current?.click()}
              title="Upload document"
              disabled={uploading}
            >
              {uploading ? <span className="spinner" /> : <Paperclip size={18} />}
            </button>
            <input
              ref={fileRef}
              type="file"
              style={{ display: 'none' }}
              accept=".pdf,.txt,.docx,.md,.png,.jpg,.jpeg,.gif,.webp"
              onChange={handleFileUpload}
            />
            {streaming ? (
              <button id="btn-stop" className="btn-send" onClick={stopStream} title="Stop">
                <Square size={16} />
              </button>
            ) : (
              <button
                id="btn-send"
                className="btn-send"
                onClick={sendMessage}
                disabled={!text.trim()}
                title="Send (Enter)"
              >
                <Send size={16} />
              </button>
            )}
          </div>
        </div>
        <div className="input-meta">
          <Zap size={12} />
          <span>Provider: <strong style={{ color: 'var(--accent-light)' }}>{selectedProvider || 'Default'}</strong></span>
          <span>· Shift+Enter for new line · Enter to send</span>
        </div>
      </div>
    </div>
  )
}
