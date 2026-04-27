import { useState } from 'react'
import { useNavigate, Link } from 'react-router-dom'
import { authApi } from '../services/api'
import { useAuthStore } from '../hooks/useStore'

export default function RegisterPage() {
  const [form, setForm]       = useState({ email: '', password: '', displayName: '' })
  const [error, setError]     = useState('')
  const [loading, setLoading] = useState(false)
  const login    = useAuthStore((s) => s.login)
  const navigate = useNavigate()

  const update = (k) => (e) => setForm(f => ({ ...f, [k]: e.target.value }))

  const handleSubmit = async (e) => {
    e.preventDefault()
    setError(''); setLoading(true)
    try {
      const { data } = await authApi.register(form.email, form.password, form.displayName)
      login(data.accessToken, { email: data.email, displayName: data.displayName, role: data.role, id: data.userId })
      navigate('/')
    } catch (err) {
      setError(err.response?.data?.message || 'Registration failed')
    } finally { setLoading(false) }
  }

  return (
    <div className="auth-page">
      <div className="auth-card">
        <div className="auth-logo">
          <div className="auth-logo-icon">🛡️</div>
          <h1>SentryAI</h1>
          <p>Create your account</p>
        </div>
        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label className="form-label">Name</label>
            <input id="reg-name" className="form-input" type="text"
              value={form.displayName} onChange={update('displayName')} required placeholder="Your name" />
          </div>
          <div className="form-group">
            <label className="form-label">Email</label>
            <input id="reg-email" className="form-input" type="email"
              value={form.email} onChange={update('email')} required placeholder="you@example.com" />
          </div>
          <div className="form-group">
            <label className="form-label">Password</label>
            <input id="reg-password" className="form-input" type="password"
              value={form.password} onChange={update('password')} required minLength={8} placeholder="Min 8 characters" />
          </div>
          {error && <div className="form-error">{error}</div>}
          <button id="reg-submit" className="btn-primary" type="submit" disabled={loading}>
            {loading ? 'Creating account…' : 'Create Account'}
          </button>
        </form>
        <p className="auth-switch">
          Already have an account? <Link to="/login">Sign in</Link>
        </p>
      </div>
    </div>
  )
}
