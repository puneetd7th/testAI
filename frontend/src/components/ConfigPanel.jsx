import { useEffect, useState } from 'react'
import { X, CheckCircle, XCircle, Plus, Trash2, Info } from 'lucide-react'
import api, { adminApi } from '../services/api'
import toast from 'react-hot-toast'

export default function ConfigPanel({ onClose }) {
  const [providers, setProviders]   = useState([])
  const [health, setHealth]         = useState({})
  const [connectors, setConnectors] = useState([])
  const [documents, setDocuments]   = useState([])
  const [form, setForm]             = useState({ providerName: 'OPENAI', displayName: 'OpenAI GPT-4o', apiKey: '', modelName: 'gpt-4o' })
  const [connForm, setConnForm]     = useState({ name: '', type: 'REST_API', description: '', configJson: '{\n  "url": "",\n  "auth_type": "NONE"\n}' })
  const [saving, setSaving]         = useState(false)
  const [tab, setTab]               = useState('providers')

  useEffect(() => {
    adminApi.getProviders().then(r => setProviders(r.data)).catch(() => {})
    adminApi.getHealth().then(r => setHealth(r.data)).catch(() => {})
    adminApi.getConnectors().then(r => setConnectors(r.data)).catch(() => {})
    adminApi.getDocuments().then(r => setDocuments(r.data)).catch(() => {})
  }, [])

  const setActive = async (id) => {
    await adminApi.setActive(id)
    const r = await adminApi.getProviders()
    setProviders(r.data)
    toast.success('Active provider updated')
  }

  const saveProvider = async (e) => {
    e.preventDefault(); setSaving(true)
    try {
      await adminApi.upsertProvider(form)
      const r = await adminApi.getProviders()
      setProviders(r.data)
      toast.success('Provider saved')
    } catch { toast.error('Save failed') }
    finally { setSaving(false) }
  }

  const deleteProvider = async (id) => {
    await adminApi.deleteProvider(id)
    setProviders(p => p.filter(x => x.id !== id))
    toast.success('Provider removed')
  }

  const saveConnector = async (e) => {
    e.preventDefault(); setSaving(true)
    try {
      await api.post('/admin/connectors', connForm)
      const r = await adminApi.getConnectors()
      setConnectors(r.data)
      setConnForm({ name: '', type: 'REST_API', description: '', configJson: '{\n  "url": "",\n  "auth_type": "NONE"\n}' })
      toast.success('Connector saved')
    } catch { toast.error('Save failed') }
    finally { setSaving(false) }
  }

  const deleteConnector = async (id) => {
    try {
      await api.delete(`/admin/connectors/${id}`)
      setConnectors(c => c.filter(x => x.id !== id))
      toast.success('Connector removed')
    } catch { toast.error('Delete failed') }
  }

  const removeDocument = async (id) => {
    try {
      await adminApi.deleteDocument(id)
      setDocuments(d => d.filter(x => x.id !== id))
      toast.success('Document removed')
    } catch { toast.error('Remove failed') }
  }

  const update = (k) => (e) => setForm(f => ({ ...f, [k]: e.target.value }))

  const TABS = ['providers', 'connectors', 'library']

  return (
    <div className="config-panel" id="config-panel">
      <div className="config-panel-header">
        <h2>⚙️ Configuration</h2>
        <button id="config-close" className="btn-icon" onClick={onClose}><X size={18} /></button>
      </div>

      {/* Tab bar */}
      <div style={{ display: 'flex', borderBottom: '1px solid var(--border)', padding: '0 20px' }}>
        {TABS.map(t => (
          <button key={t} onClick={() => setTab(t)} style={{
            padding: '10px 14px', background: 'none', border: 'none',
            color: tab === t ? 'var(--accent-light)' : 'var(--text-muted)',
            borderBottom: tab === t ? '2px solid var(--accent)' : '2px solid transparent',
            cursor: 'pointer', fontSize: '0.85rem', fontWeight: 500, textTransform: 'capitalize',
          }}>{t}</button>
        ))}
      </div>

      <div className="config-panel-body">
        {tab === 'providers' && (
          <>
            <div className="config-section">
              <div className="config-section-title">LLM Providers</div>
              {providers.map(p => (
                <div key={p.id} className={`provider-card ${p.active ? 'active' : ''}`}>
                  <div className={`provider-dot ${p.active ? 'active' : ''}`} />
                  <div className="provider-info">
                    <div className="provider-name">{p.displayName}</div>
                    <div className="provider-model">{p.modelName || p.deploymentName || '—'}</div>
                  </div>
                  <div className={`health-dot ${health[p.providerName] ? 'ok' : 'err'}`} title={health[p.providerName] ? 'Healthy' : 'Unreachable'} />
                  {!p.active && (
                    <button className="btn-icon" title="Set active" onClick={() => setActive(p.id)}>
                      <CheckCircle size={15} style={{ color: 'var(--green)' }} />
                    </button>
                  )}
                  <button className="btn-icon" title="Remove" onClick={() => deleteProvider(p.id)}>
                    <Trash2 size={14} style={{ color: 'var(--red)' }} />
                  </button>
                </div>
              ))}
            </div>

            <div className="config-section">
              <div className="config-section-title">Add / Update Provider</div>
              <form onSubmit={saveProvider} style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
                <select 
                  className="form-input" 
                  value={form.providerName} 
                  onChange={(e) => {
                    const p = e.target.value;
                    let defaults = { providerName: p };
                    if (p === 'GEMINI') {
                      defaults.displayName = 'Google Gemini';
                      defaults.modelName = 'gemini-1.5-flash';
                    } else if (p === 'OPENAI') {
                      defaults.displayName = 'OpenAI GPT-4o';
                      defaults.modelName = 'gpt-4o';
                    } else if (p === 'OLLAMA') {
                      defaults.displayName = 'Ollama (Local)';
                      defaults.modelName = 'llama3.2';
                      defaults.endpointUrl = 'http://localhost:11434';
                    }
                    setForm(f => ({ ...f, ...defaults }));
                  }}
                >
                  <option value="OPENAI">OpenAI</option>
                  <option value="AZURE_OPENAI">Azure OpenAI</option>
                  <option value="GEMINI">Google Gemini</option>
                  <option value="OLLAMA">Ollama (Local)</option>
                </select>
                <input className="form-input" placeholder="Display name" value={form.displayName} onChange={update('displayName')} />
                
                {/* Model Selection Dropdown */}
                {form.providerName !== 'AZURE_OPENAI' ? (
                  <select className="form-input" value={form.modelName} onChange={update('modelName')}>
                    {form.providerName === 'GEMINI' && (
                      <>
                        <option value="gemini-1.5-flash">Gemini 1.5 Flash (Fast)</option>
                        <option value="gemini-1.5-pro">Gemini 1.5 Pro (Powerful)</option>
                        <option value="gemini-2.0-flash-exp">Gemini 2.0 Flash Exp</option>
                      </>
                    )}
                    {form.providerName === 'OPENAI' && (
                      <>
                        <option value="gpt-4o">GPT-4o (Smartest)</option>
                        <option value="gpt-4o-mini">GPT-4o Mini (Cheaper)</option>
                        <option value="gpt-4-turbo">GPT-4 Turbo</option>
                      </>
                    )}
                    {form.providerName === 'OLLAMA' && (
                      <>
                        <option value="llama3.2">Llama 3.2</option>
                        <option value="llama3.1">Llama 3.1</option>
                        <option value="mistral">Mistral</option>
                        <option value="phi3">Phi-3</option>
                      </>
                    )}
                  </select>
                ) : (
                  <input className="form-input" placeholder="Deployment name" value={form.modelName} onChange={update('modelName')} />
                )}

                <input className="form-input" placeholder="API Key" type="password" value={form.apiKey} onChange={update('apiKey')} />
                
                {form.providerName !== 'GEMINI' && form.providerName !== 'OPENAI' && (
                  <input className="form-input" placeholder="Endpoint URL" value={form.endpointUrl || ''} onChange={update('endpointUrl')} />
                )}
                <button id="save-provider" className="btn-primary" type="submit" disabled={saving}>
                  {saving ? 'Saving…' : 'Save Provider'}
                </button>
              </form>
            </div>
          </>
        )}

        {tab === 'connectors' && (
          <>
            <div className="config-section">
              <div className="config-section-title">Registered MCP Connectors</div>
              {connectors.map((c, i) => (
                <div key={i} className="provider-card">
                  <div className={`provider-dot ${c.enabled ? 'active' : ''}`} />
                  <div className="provider-info">
                    <div className="provider-name">{c.name} <span style={{fontSize: '0.6rem', color: 'var(--text-muted)'}}>({c.source})</span></div>
                    <div className="provider-model">{c.description?.substring(0, 60)}…</div>
                  </div>
                  {c.source === 'dynamic' && (
                    <button className="btn-icon" title="Remove" onClick={() => deleteConnector(c.id)}>
                      <Trash2 size={14} style={{ color: 'var(--red)' }} />
                    </button>
                  )}
                </div>
              ))}
              {connectors.length === 0 && (
                <p style={{ color: 'var(--text-muted)', fontSize: '0.85rem' }}>No connectors registered</p>
              )}
            </div>

            <div className="config-section">
              <div className="config-section-title">Add Dynamic Connector</div>
              <form onSubmit={saveConnector} style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
                <select 
                  className="form-input" 
                  value={connForm.type} 
                  onChange={(e) => setConnForm(f => ({ ...f, type: e.target.value }))}
                >
                  <option value="REST_API">Rest API (Generic)</option>
                  <option value="DATABASE">SQL Database</option>
                  <option value="SPLUNK">Splunk Logs</option>
                </select>
                <input className="form-input" placeholder="Connector Name (e.g. Jira-API)" value={connForm.name} onChange={(e) => setConnForm(f => ({...f, name: e.target.value}))} />
                <input className="form-input" placeholder="Description" value={connForm.description} onChange={(e) => setConnForm(f => ({...f, description: e.target.value}))} />
                <textarea 
                  className="form-input" 
                  placeholder='JSON Config (e.g. {"url": "https://api.example.com", "auth_type": "BEARER"})' 
                  value={connForm.configJson} 
                  onChange={(e) => setConnForm(f => ({...f, configJson: e.target.value}))}
                  rows={4}
                  style={{ fontFamily: 'monospace', fontSize: '0.75rem' }}
                />
                <button id="save-connector" className="btn-primary" type="submit" disabled={saving}>
                  {saving ? 'Saving…' : 'Save Connector'}
                </button>
              </form>
            </div>
          </>
        )}

        {tab === 'library' && (
          <>
            <div className="config-section">
              <div className="config-section-title">Knowledge Library (RAG)</div>
              {documents.length === 0 ? (
                <p style={{ color: 'var(--text-muted)', fontSize: '0.85rem' }}>No documents indexed yet</p>
              ) : (
                <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                  {documents.map(d => (
                    <div key={d.id} className="provider-card">
                      <div className="provider-info">
                        <div className="provider-name" title={d.fileName}>📄 {d.fileName}</div>
                        <div className="provider-model">
                          {(d.fileSize / 1024).toFixed(1)} KB • {new Date(d.createdAt).toLocaleDateString()}
                        </div>
                      </div>
                      <button className="btn-icon" title="Remove" onClick={() => removeDocument(d.id)}>
                        <Trash2 size={14} style={{ color: 'var(--red)' }} />
                      </button>
                    </div>
                  ))}
                </div>
              )}
            </div>
            <div className="config-section">
              <p className="hint">
                <Info size={12} style={{ marginRight: 4 }} />
                Documents here are indexed for semantic search and will be automatically referenced in chats.
              </p>
            </div>
          </>
        )}
      </div>
    </div>
  )
}
