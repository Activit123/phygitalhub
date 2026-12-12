import { useCallback, useEffect, useState, type FormEvent } from 'react'
import Login from './Login'
import Shell, { StatCard, type NavItem } from './Shell'
import {
  ALL_MODULES,
  hubApi,
  MODULE_LABELS,
  platformApi,
  plansApi,
  REQUEST_STATUS_LABELS,
  session,
  STATUS_LABELS,
  type PlanInfo,
  type PlanRequest,
  type PlatformModule,
  type SubscriptionPlan,
  type Tenant,
  type TenantOverview,
  type TenantStatus,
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

type Tab = 'overview' | 'tenants' | 'requests' | 'new'

const fmt = (n: number) => n.toLocaleString('ro-RO')
const date = (s: string) => new Date(s).toLocaleDateString('ro-RO', { day: 'numeric', month: 'short', year: 'numeric' })

/**
 * Hub-ul echipei PhygitalHub: firmele client, cererile de abonament și crearea unei firme noi.
 * Accesibil doar administratorilor de platformă.
 */
export default function PlatformAdmin() {
  const [loggedIn, setLoggedIn] = useState(() => session.get() !== null)
  const [tenants, setTenants] = useState<TenantOverview[] | null>(null)
  const [requests, setRequests] = useState<PlanRequest[]>([])
  const [plans, setPlans] = useState<PlanInfo[]>([])
  const [error, setError] = useState<string | null>(null)
  const [tab, setTab] = useState<Tab>(() => (window.location.hash.slice(1) as Tab) || 'overview')

  const load = useCallback(() => {
    hubApi
      .overview()
      .then((list) => {
        setTenants(list)
        setError(null)
      })
      .catch((e: Error) => {
        setTenants(null)
        if (!session.get()) setLoggedIn(false)
        else setError(e.message)
      })
    hubApi.planRequests(true).then(setRequests).catch(() => setRequests([]))
  }, [])

  useEffect(() => {
    if (!loggedIn) return
    load()
    plansApi.all().then(setPlans).catch(() => setPlans([]))
  }, [loggedIn, load])

  useEffect(() => {
    document.title = 'PhygitalHub · Hub'
    document.documentElement.style.setProperty('--brand-primary', '#3b5bdb')
    document.documentElement.style.setProperty('--brand-secondary', '#f08c00')
  }, [])

  function navigate(t: Tab) {
    setTab(t)
    window.history.replaceState(null, '', `${window.location.search}#${t}`)
  }

  function logout() {
    session.clear()
    setTenants(null)
    setLoggedIn(false)
  }

  if (!loggedIn) return <Login title="PhygitalHub · Hub" subtitle="Doar pentru echipa platformei" onLoggedIn={() => setLoggedIn(true)} />
  if (!tenants && error)
    return (
      <main className="page narrow">
        <h1>PhygitalHub · Hub</h1>
        <p className="error">{error === 'Nu ai acces la această acțiune' ? 'Contul tău nu este administrator de platformă.' : error}</p>
        <button className="link" onClick={logout}>Ieșire</button>
      </main>
    )
  if (!tenants) return <main className="page"><p>Se încarcă...</p></main>

  const nav: NavItem<Tab>[] = [
    { id: 'overview', label: 'Prezentare', icon: '◧' },
    { id: 'tenants', label: 'Firme', icon: '▦' },
    { id: 'requests', label: 'Cereri', icon: '✉', badge: requests.length },
    { id: 'new', label: 'Firmă nouă', icon: '+' },
  ]

  return (
    <Shell brand="PhygitalHub" subtitle="Hub administrare" nav={nav} active={tab} onNavigate={navigate} user={session.get()?.user.email} onLogout={logout}>
      {tab === 'overview' && <HubOverview tenants={tenants} requests={requests} plans={plans} goto={navigate} />}
      {tab === 'tenants' && <TenantsTable tenants={tenants} plans={plans} onChanged={load} />}
      {tab === 'requests' && <RequestsPanel plans={plans} onChanged={load} />}
      {tab === 'new' && (
        <NewTenant
          plans={plans}
          onCreated={() => {
            load()
          }}
        />
      )}
    </Shell>
  )
}

function monthlyValue(t: TenantOverview, plans: PlanInfo[]) {
  if (t.status !== 'ACTIVE') return 0
  const p = plans.find((x) => x.plan === t.plan)
  return p ? p.priceEurPerLocation * Math.max(1, t.locations) : 0
}

function HubOverview({ tenants, requests, plans, goto }: { tenants: TenantOverview[]; requests: PlanRequest[]; plans: PlanInfo[]; goto: (t: Tab) => void }) {
  const active = tenants.filter((t) => t.status === 'ACTIVE')
  const customers = tenants.reduce((a, t) => a + t.customers, 0)
  const mrr = tenants.reduce((a, t) => a + monthlyValue(t, plans), 0)
  const byPlan = plans.map((p) => ({ p, n: active.filter((t) => t.plan === p.plan).length }))
  return (
    <section>
      <h1 className="page-title">Platforma, pe scurt</h1>
      <div className="stats">
        <StatCard label="Firme active" value={fmt(active.length)} hint={`${tenants.length - active.length} suspendate sau în configurare`} />
        <StatCard label="Clienți finali" value={fmt(customers)} hint="în toate firmele" />
        <StatCard label="Venit lunar estimat" value={`${fmt(mrr)} €`} hint="preț plan × locații (min. 1)" />
        <StatCard label="Cereri în așteptare" value={fmt(requests.length)} hint={requests.length ? 'de aprobat în Cereri' : 'nimic de făcut'} />
      </div>
      {requests.length > 0 && (
        <div className="card-box pending">
          <strong>{requests.length === 1 ? 'O firmă așteaptă' : `${requests.length} firme așteaptă`} aprobarea unui abonament.</strong>{' '}
          <button className="link" onClick={() => goto('requests')}>Vezi cererile</button>
        </div>
      )}
      <div className="card-box">
        <h2>Firme pe planuri</h2>
        <div className="plan-split">
          {byPlan.map(({ p, n }) => (
            <div key={p.plan}>
              <span className="stat-value">{n}</span>
              <span className="muted small">{p.label} · {p.priceFrom ? 'de la ' : ''}{p.priceEurPerLocation} €/locație</span>
            </div>
          ))}
        </div>
      </div>
      <div className="card-box">
        <div className="row">
          <h2>Cele mai noi firme</h2>
          <button className="link" onClick={() => goto('tenants')}>Toate firmele</button>
        </div>
        <ul className="list plain">
          {tenants.slice(0, 5).map((t) => (
            <li key={t.id} className="tenant-row">
              <span className="swatch" style={{ background: t.primaryColor ?? '#ccc' }} />
              <span className="tenant-info"><strong>{t.name}</strong> <span className="muted small">· {t.plan} · {t.customers} clienți · din {date(t.createdAt)}</span></span>
            </li>
          ))}
        </ul>
      </div>
    </section>
  )
}

function TenantsTable({ tenants, plans, onChanged }: { tenants: TenantOverview[]; plans: PlanInfo[]; onChanged: () => void }) {
  const [editing, setEditing] = useState<TenantOverview | null>(null)
  const [q, setQ] = useState('')
  const shown = tenants.filter((t) => `${t.name} ${t.slug}`.toLowerCase().includes(q.toLowerCase()))
  return (
    <section>
      <div className="row">
        <h1 className="page-title">Firme</h1>
        <input className="search" placeholder="Caută firmă..." value={q} onChange={(e) => setQ(e.target.value)} />
      </div>
      <table className="table">
        <thead>
          <tr><th>Firmă</th><th>Plan</th><th>Stare</th><th>Module</th><th>Clienți</th><th>Locații</th><th>Echipă</th><th /></tr>
        </thead>
        <tbody>
          {shown.map((t) => (
            <tr key={t.id}>
              <td>
                <span className="tenant-cell">
                  <span className="swatch sm" style={{ background: t.primaryColor ?? '#ccc' }} />
                  <span><strong>{t.name}</strong><div className="muted small">{t.slug}</div></span>
                </span>
              </td>
              <td>{plans.find((p) => p.plan === t.plan)?.label ?? t.plan}{t.pendingRequest && <span className="pill pending" title="Cerere de abonament în așteptare">cerere</span>}</td>
              <td><span className={`pill ${t.status.toLowerCase()}`}>{STATUS_LABELS[t.status]}</span></td>
              <td className="small">{t.modules.map((m) => MODULE_LABELS[m]).join(', ') || '—'}</td>
              <td>{fmt(t.customers)}</td>
              <td>{t.locations}</td>
              <td>{t.staff + 1}</td>
              <td>
                <span className="actions">
                  <a href={`?tenant=${t.slug}`}>Dashboard</a>
                  <a href={`?app&tenant=${t.slug}`} target="_blank" rel="noreferrer">App</a>
                  <button className="link" onClick={() => setEditing(t)}>Editează</button>
                </span>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
      {editing && (
        <EditTenant
          tenant={editing}
          plans={plans}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null)
            onChanged()
          }}
        />
      )}
    </section>
  )
}

function EditTenant({ tenant, plans, onClose, onSaved }: { tenant: TenantOverview; plans: PlanInfo[]; onClose: () => void; onSaved: () => void }) {
  const [name, setName] = useState(tenant.name)
  const [plan, setPlan] = useState<SubscriptionPlan>(tenant.plan)
  const [status, setStatus] = useState<TenantStatus>(tenant.status)
  const [modules, setModules] = useState<PlatformModule[]>(tenant.modules)
  const [error, setError] = useState<string | null>(null)
  const planInfo = plans.find((p) => p.plan === plan)

  async function save(e: FormEvent) {
    e.preventDefault()
    setError(null)
    try {
      await hubApi.updateTenant(tenant.id, { name: name.trim(), plan, status, modules })
      onSaved()
    } catch (err) {
      setError((err as Error).message)
    }
  }

  return (
    <div className="modal-bg" onClick={onClose}>
      <form className="modal tenant-form" onSubmit={save} onClick={(e) => e.stopPropagation()}>
        <div className="row"><h2>Editează {tenant.name}</h2><button type="button" className="link" onClick={onClose}>Închide</button></div>
        <label>Nume<input required value={name} onChange={(e) => setName(e.target.value)} /></label>
        <div className="colors">
          <label>
            Plan
            <select value={plan} onChange={(e) => setPlan(e.target.value as SubscriptionPlan)}>
              {plans.map((p) => <option key={p.plan} value={p.plan}>{p.label}</option>)}
            </select>
          </label>
          <label>
            Stare
            <select value={status} onChange={(e) => setStatus(e.target.value as TenantStatus)}>
              {(Object.keys(STATUS_LABELS) as TenantStatus[]).map((s) => <option key={s} value={s}>{STATUS_LABELS[s]}</option>)}
            </select>
          </label>
        </div>
        <fieldset>
          <legend>Module active</legend>
          {ALL_MODULES.map((m) => (
            <label key={m} className="checkbox">
              <input type="checkbox" checked={modules.includes(m)} onChange={() => setModules((x) => (x.includes(m) ? x.filter((y) => y !== m) : [...x, m]))} />
              {MODULE_LABELS[m]}
              {planInfo && !planInfo.modules.includes(m) && <span className="muted small"> (în afara planului)</span>}
            </label>
          ))}
        </fieldset>
        {status === 'SUSPENDED' && <p className="banner-warn small">Suspendată: aplicația clienților se oprește, patronul vede doar abonamentul.</p>}
        {error && <p className="error">{error}</p>}
        <button type="submit">Salvează</button>
      </form>
    </div>
  )
}

function RequestsPanel({ plans, onChanged }: { plans: PlanInfo[]; onChanged: () => void }) {
  const [pending, setPending] = useState<PlanRequest[]>([])
  const [history, setHistory] = useState<PlanRequest[]>([])
  const [notes, setNotes] = useState<Record<string, string>>({})
  const [error, setError] = useState<string | null>(null)
  const label = (p: SubscriptionPlan) => plans.find((x) => x.plan === p)?.label ?? p

  const load = useCallback(() => {
    hubApi.planRequests(true).then(setPending).catch((e: Error) => setError(e.message))
    hubApi.planRequests(false).then((all) => setHistory(all.filter((r) => r.status !== 'PENDING'))).catch(() => setHistory([]))
  }, [])
  useEffect(load, [load])

  async function decide(r: PlanRequest, approve: boolean) {
    setError(null)
    try {
      if (approve) await hubApi.approve(r.id, notes[r.id])
      else await hubApi.reject(r.id, notes[r.id])
      load()
      onChanged()
    } catch (err) {
      setError((err as Error).message)
    }
  }

  return (
    <section>
      <h1 className="page-title">Cereri de abonament</h1>
      <p className="muted">La aprobare se schimbă planul și se pornesc modulele cerute; aplicația firmei le arată imediat. Factura o trimiți separat.</p>
      {error && <p className="error">{error}</p>}
      {pending.length === 0 && <p className="card-box muted">Nicio cerere în așteptare.</p>}
      {pending.map((r) => (
        <div key={r.id} className="card-box request">
          <div className="row">
            <strong>{r.tenantName}</strong>
            <span className="muted small">{date(r.createdAt)} · {r.requestedBy}</span>
          </div>
          <p><span className="pill">{label(r.currentPlan)}</span> → <span className="pill chosen">{label(r.requestedPlan)}</span></p>
          <p className="small">Module cerute: {r.requestedModules.map((m) => MODULE_LABELS[m]).join(', ') || '—'}</p>
          {r.note && <p className="small quote">„{r.note}”</p>}
          <div className="form">
            <input placeholder="Notă pentru firmă (opțional)" value={notes[r.id] ?? ''} onChange={(e) => setNotes({ ...notes, [r.id]: e.target.value })} />
            <button type="button" onClick={() => decide(r, true)}>Aprobă</button>
            <button type="button" className="btn-outline" onClick={() => decide(r, false)}>Respinge</button>
          </div>
        </div>
      ))}
      {history.length > 0 && (
        <>
          <h2>Istoric</h2>
          <table className="table">
            <thead><tr><th>Firmă</th><th>Schimbare</th><th>Stare</th><th>Decis</th><th>Notă</th></tr></thead>
            <tbody>
              {history.map((r) => (
                <tr key={r.id}>
                  <td>{r.tenantName}</td>
                  <td>{label(r.currentPlan)} → {label(r.requestedPlan)}</td>
                  <td><span className={`pill ${r.status.toLowerCase()}`}>{REQUEST_STATUS_LABELS[r.status]}</span></td>
                  <td className="small">{r.decidedAt ? date(r.decidedAt) : ''}</td>
                  <td className="small">{r.decisionNote ?? ''}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      )}
    </section>
  )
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

function NewTenant({ plans, onCreated }: { plans: PlanInfo[]; onCreated: () => void }) {
  const [form, setForm] = useState(emptyForm)
  const [saving, setSaving] = useState(false)
  const [created, setCreated] = useState<Tenant | null>(null)
  const [error, setError] = useState<string | null>(null)
  const planInfo = plans.find((p) => p.plan === form.plan)

  function toggleModule(m: PlatformModule) {
    setForm((f) => ({ ...f, modules: f.modules.includes(m) ? f.modules.filter((x) => x !== m) : [...f.modules, m] }))
  }

  async function submit(e: FormEvent) {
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
      setCreated(tenant)
      setForm(emptyForm)
      onCreated()
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setSaving(false)
    }
  }

  return (
    <section>
      <h1 className="page-title">Firmă nouă</h1>
      {created && (
        <p className="success">
          Am creat <strong>{created.name}</strong>. Patronul intră pe <a href={`?tenant=${created.slug}`}>dashboard-ul firmei</a>, iar clienții folosesc{' '}
          <a href={`?app&tenant=${created.slug}`}>aplicația clienților</a>.
        </p>
      )}
      <form onSubmit={submit} className="tenant-form">
        <div className="colors">
          <label>
            Nume firmă
            <input
              required
              value={form.name}
              onChange={(e) => setForm((f) => ({ ...f, name: e.target.value, slug: f.slugTouched ? f.slug : slugify(e.target.value) }))}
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
        </div>
        <div className="colors">
          <label>
            Plan
            <select
              value={form.plan}
              onChange={(e) => {
                const plan = e.target.value as SubscriptionPlan
                const info = plans.find((p) => p.plan === plan)
                setForm((f) => ({ ...f, plan, modules: f.modules.filter((m) => !info || info.modules.includes(m)) }))
              }}
            >
              {plans.map((p) => <option key={p.plan} value={p.plan}>{p.label} · {p.priceFrom ? 'de la ' : ''}{p.priceEurPerLocation} €/locație</option>)}
            </select>
          </label>
          <label>
            Logo (URL, opțional)
            <input value={form.logoUrl} onChange={(e) => setForm((f) => ({ ...f, logoUrl: e.target.value }))} placeholder="https://..." />
          </label>
        </div>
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
          <legend>Patronul firmei</legend>
          <label>
            Email
            <input type="email" required value={form.ownerEmail} onChange={(e) => setForm((f) => ({ ...f, ownerEmail: e.target.value }))} />
          </label>
          <label>
            Parolă inițială
            <input type="password" minLength={8} autoComplete="new-password" value={form.ownerPassword} onChange={(e) => setForm((f) => ({ ...f, ownerPassword: e.target.value }))} />
            <span className="muted small">Minim 8 caractere. Lasă gol dacă emailul are deja cont.</span>
          </label>
        </fieldset>
        <fieldset>
          <legend>Module</legend>
          {ALL_MODULES.map((m) => (
            <label key={m} className="checkbox">
              <input type="checkbox" checked={form.modules.includes(m)} onChange={() => toggleModule(m)} />
              {MODULE_LABELS[m]}
              {planInfo && !planInfo.modules.includes(m) && <span className="muted small"> (în afara planului)</span>}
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
  )
}
