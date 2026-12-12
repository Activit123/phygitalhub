import { useEffect, useState, type FormEvent } from 'react'
import Login from './Login'
import {
  ALL_MODULES,
  MODULE_LABELS,
  platformApi,
  session,
  type PlatformModule,
  type SubscriptionPlan,
  type Tenant,
} from './api'

/** "La Bârlog Cafe" -> "la-barlog-cafe" */
export function slugify(name: string): string {
  return name
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, 63)
}

const emptyForm = {
  name: '',
  slug: '',
  slugTouched: false,
  plan: 'STARTER' as SubscriptionPlan,
  logoUrl: '',
  primaryColor: '#3b5bdb',
  secondaryColor: '#f08c00',
  modules: ['LOYALTY', 'GAMIFICATION'] as PlatformModule[],
  ownerEmail: '',
  ownerPassword: '',
}

/**
 * Administrarea platformei (echipa PhygitalHub): lista firmelor client și crearea uneia noi.
 * Accesibilă doar administratorilor de platformă.
 */
export default function PlatformAdmin() {
  const [loggedIn, setLoggedIn] = useState(() => session.get() !== null)
  const [tenants, setTenants] = useState<Tenant[] | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [form, setForm] = useState(emptyForm)
  const [saving, setSaving] = useState(false)
  const [created, setCreated] = useState<Tenant | null>(null)

  useEffect(() => {
    if (!loggedIn) return
    platformApi
      .tenants()
      .then((list) => {
        setTenants(list.sort((a, b) => a.name.localeCompare(b.name)))
        setError(null)
      })
      .catch((e: Error) => {
        setTenants(null)
        if (!session.get()) setLoggedIn(false)
        else setError(e.message)
      })
  }, [loggedIn])

  function logout() {
    session.clear()
    setTenants(null)
    setLoggedIn(false)
  }

  function toggleModule(m: PlatformModule) {
    setForm((f) => ({
      ...f,
      modules: f.modules.includes(m) ? f.modules.filter((x) => x !== m) : [...f.modules, m],
    }))
  }

  async function createTenant(e: FormEvent) {
    e.preventDefault()
    setSaving(true)
    setError(null)
    try {
      const tenant = await platformApi.createTenant({
        name: form.name.trim(),
        slug: form.slug,
        plan: form.plan,
        branding: {
          appName: form.name.trim(),
          logoUrl: form.logoUrl.trim() || undefined,
          primaryColor: form.primaryColor,
          secondaryColor: form.secondaryColor,
        },
        modules: form.modules,
        owner: { email: form.ownerEmail.trim(), password: form.ownerPassword || undefined },
      })
      setTenants((prev) => [...(prev ?? []), tenant].sort((a, b) => a.name.localeCompare(b.name)))
      setCreated(tenant)
      setForm(emptyForm)
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setSaving(false)
    }
  }

  if (!loggedIn) return <Login title="Administrare PhygitalHub" subtitle="Doar pentru echipa platformei" onLoggedIn={() => setLoggedIn(true)} />
  if (!tenants && error)
    return (
      <main className="page">
        <h1>Administrare PhygitalHub</h1>
        <p className="error">{error === 'Nu ai acces la această acțiune' ? 'Contul tău nu este administrator de platformă.' : error}</p>
        <button className="link" onClick={logout}>Ieșire</button>
      </main>
    )

  if (!tenants) return <main className="page"><p>Se încarcă...</p></main>

  return (
    <main className="page">
      <header className="header">
        <div>
          <h1>Administrare PhygitalHub</h1>
          <p className="muted">{tenants.length} firme client</p>
        </div>
        <div className="header-right">
          <span className="muted small">{session.get()?.user.email}</span>
          <button className="link" onClick={logout}>Ieșire</button>
        </div>
      </header>

      <section>
        <h2>Firme</h2>
        <ul className="list">
          {tenants.map((t) => (
            <li key={t.id} className="tenant-row">
              <span className="swatch" style={{ background: t.branding.primaryColor ?? '#ccc' }} />
              <div className="tenant-info">
                <strong>{t.name}</strong>
                <span className="muted"> · {t.slug} · {t.plan}</span>
                <div className="muted small">{t.modules.map((m) => MODULE_LABELS[m] ?? m).join(', ') || 'Niciun modul'}</div>
              </div>
              <a href={`?tenant=${t.slug}`}>Dashboard</a> · <a href={`?app&tenant=${t.slug}`}>App clienți</a>
            </li>
          ))}
        </ul>
      </section>

      <section>
        <h2>Firmă nouă</h2>
        {created && (
          <p className="success">
            Am creat <strong>{created.name}</strong>. Administratorul se poate autentifica pe{' '}
            <a href={`?tenant=${created.slug}`}>dashboard-ul firmei</a>, iar clienții folosesc{' '}
            <a href={`?app&tenant=${created.slug}`}>aplicația clienților</a>.
          </p>
        )}
        <form onSubmit={createTenant} className="tenant-form">
          <label>
            Nume firmă
            <input
              required
              value={form.name}
              onChange={(e) =>
                setForm((f) => ({ ...f, name: e.target.value, slug: f.slugTouched ? f.slug : slugify(e.target.value) }))
              }
              placeholder="ex. Board Game Café Iași"
            />
          </label>
          <label>
            Adresă (slug)
            <input
              required
              pattern="[a-z0-9]([a-z0-9-]{1,61}[a-z0-9])?"
              title="Litere mici, cifre și cratimă, minim 3 caractere"
              value={form.slug}
              onChange={(e) => setForm((f) => ({ ...f, slug: e.target.value.toLowerCase(), slugTouched: true }))}
            />
            <span className="muted small">Devine {form.slug || '<slug>'}.phygitalhub.app</span>
          </label>
          <label>
            Plan
            <select value={form.plan} onChange={(e) => setForm((f) => ({ ...f, plan: e.target.value as SubscriptionPlan }))}>
              <option value="STARTER">Starter</option>
              <option value="PRO">Pro</option>
              <option value="ENTERPRISE">Enterprise</option>
            </select>
          </label>
          <label>
            Logo (URL, opțional)
            <input value={form.logoUrl} onChange={(e) => setForm((f) => ({ ...f, logoUrl: e.target.value }))} placeholder="https://..." />
          </label>
          <div className="colors">
            <label>
              Culoare principală
              <input type="color" value={form.primaryColor} onChange={(e) => setForm((f) => ({ ...f, primaryColor: e.target.value }))} />
            </label>
            <label>
              Culoare secundară
              <input type="color" value={form.secondaryColor} onChange={(e) => setForm((f) => ({ ...f, secondaryColor: e.target.value }))} />
            </label>
          </div>
          <fieldset className="owner">
            <legend>Administratorul firmei</legend>
            <label>
              Email
              <input type="email" required value={form.ownerEmail} onChange={(e) => setForm((f) => ({ ...f, ownerEmail: e.target.value }))} />
            </label>
            <label>
              Parolă inițială
              <input
                type="password"
                minLength={8}
                autoComplete="new-password"
                value={form.ownerPassword}
                onChange={(e) => setForm((f) => ({ ...f, ownerPassword: e.target.value }))}
              />
              <span className="muted small">Minim 8 caractere. Lasă gol dacă emailul are deja cont.</span>
            </label>
          </fieldset>
          <fieldset>
            <legend>Module</legend>
            {ALL_MODULES.map((m) => (
              <label key={m} className="checkbox">
                <input type="checkbox" checked={form.modules.includes(m)} onChange={() => toggleModule(m)} />
                {MODULE_LABELS[m]}
              </label>
            ))}
          </fieldset>
          <div className="preview" style={{ borderColor: form.primaryColor }}>
            <strong>{form.name || 'Numele firmei'}</strong>
            <span className="chip" style={{ background: form.primaryColor }}>Previzualizare</span>
            <span className="chip" style={{ background: form.secondaryColor }}>Buton</span>
          </div>
          {error && <p className="error">{error}</p>}
          <button type="submit" disabled={saving}>{saving ? 'Se creează...' : 'Creează firma'}</button>
        </form>
      </section>
    </main>
  )
}
