import { useState, type FormEvent } from 'react'
import { authApi } from './api'

/** Formular de autentificare (email + parolă). */
export default function Login({ title, subtitle, onLoggedIn }: { title: string; subtitle?: string; onLoggedIn: () => void }) {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await authApi.login(email.trim(), password)
      onLoggedIn()
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <main className="page narrow">
      <h1>{title}</h1>
      {subtitle && <p className="muted">{subtitle}</p>}
      <form onSubmit={submit} className="tenant-form">
        <label>
          Email
          <input type="email" required autoComplete="username" value={email} onChange={(e) => setEmail(e.target.value)} />
        </label>
        <label>
          Parolă
          <input type="password" required autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} />
        </label>
        {error && <p className="error">{error}</p>}
        <button type="submit" disabled={busy}>{busy ? 'Se verifică...' : 'Intră'}</button>
      </form>
    </main>
  )
}
