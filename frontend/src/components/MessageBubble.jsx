import ReactMarkdown from 'react-markdown'
import remarkGfm from 'remark-gfm'
import { Prism as SyntaxHighlighter } from 'react-syntax-highlighter'
import { oneDark } from 'react-syntax-highlighter/dist/esm/styles/prism'
import { Wrench, FileText, Bot, User } from 'lucide-react'

export default function MessageBubble({ message }) {
  const isUser = message.role === 'USER'
  const toolCalls = message.toolCallsJson ? JSON.parse(message.toolCallsJson) : []
  const ragSources = message.ragSourcesJson ? JSON.parse(message.ragSourcesJson) : []

  return (
    <div className={`msg-row ${isUser ? 'user' : 'assistant'}`}>
      <div className={`msg-avatar ${isUser ? 'user' : 'assistant'}`}>
        {isUser ? <User size={16} /> : <Bot size={16} />}
      </div>
      <div className={`msg-bubble ${isUser ? 'user' : 'assistant'}`}>
        {/* Tool calls */}
        {toolCalls.length > 0 && (
          <div className="tool-calls">
            {toolCalls.map((tc, i) => (
              <span key={i} className={`tool-badge ${tc.success === false ? 'error' : ''}`}>
                <Wrench size={12} />
                {tc.skillName} {tc.success === false ? '(failed)' : ''}
              </span>
            ))}
          </div>
        )}

        {/* Message content with Markdown */}
        <ReactMarkdown
          remarkPlugins={[remarkGfm]}
          components={{
            code({ node, inline, className, children, ...props }) {
              const match = /language-(\w+)/.exec(className || '')
              return !inline && match ? (
                <SyntaxHighlighter
                  style={oneDark}
                  language={match[1]}
                  PreTag="div"
                  {...props}
                >
                  {String(children).replace(/\n$/, '')}
                </SyntaxHighlighter>
              ) : (
                <code className={className} {...props}>{children}</code>
              )
            }
          }}
        >
          {message.content}
        </ReactMarkdown>

        {/* RAG sources */}
        {ragSources.length > 0 && (
          <div className="rag-sources">
            <div className="rag-sources-label">Sources</div>
            <div className="rag-source-list">
              {ragSources.map((src, i) => (
                <span key={i} className="rag-chip">
                  <FileText size={11} />
                  {src.fileName} ({(src.score * 100).toFixed(0)}%)
                </span>
              ))}
            </div>
          </div>
        )}
      </div>
    </div>
  )
}
