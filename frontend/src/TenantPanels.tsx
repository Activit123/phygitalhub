import { useCallback, useEffect, useState, type FormEvent } from 'react'
import {
  api,
  MODULE_LABELS,
  plansApi,
  REQUEST_STATUS_LABELS,
  session,
  tenantApi,
  type Location,
  type MembershipRole,
  type PlanInfo,
  type PlanRequest,
  type PlatformModule,
  type StaffMember,
  type TenantConfig,
  type TenantSettings,
  type TenantStats,
} from './api'
import Qr from './Qr'
import { Bars, StatCard } from './Shell'

/** Modulele care au deja funcționalitate construită; restul sunt în dezvoltare. */
export const BUILT_MODULES: PlatformModule[] = ['LOYALTY', 'GAMIFICATION']

const fmt = (n: number) => n.toLocaleString('ro-RO')
const date = (s: string) => new Date(s).toLocaleDateString('ro-RO', { day: 'numeric', month: 'short', year: 'numeric' })

export function appUrl(slug: string) {
  return `${window.location.origin}${window.location.pathname}?app&tenant=${slug}`
}

export function OverviewPanel({ config, role }: { config: TenantConfig; role: MembershipRole }) {
  const [stats, setStats] = useState<TenantStats | null>(null)
  const [error, setError] = useState<string | null>(null)
  useEffect(() => {
    tenantApi.stats().then(setStats).catch((e: Error) => setError(e.message))
  }, [])
  const loyalty = config.modules.includes('LOYALTY')
  const gamification = config.modules.includes('GAMIFICATION')
  const url = appUrl(config.slug)

  return (
    <section>
      <h1 className="page-title">Bună! Iată cum merge {config.name} luna asta</h1>
      {error && <p className="error">{error}</p>}
      {stats && (
        <>
          <div className="stats">
            <StatCard label="Clienți în club" value={fmt(stats.customers)} hint={`+${stats.newCustomersThisMonth} luna asta`} />
            {loyalty && <StatCard label="Vizite luna asta" value={fmt(stats.visitsThisMonth)} hint="bonuri înregistrate la casă" />}
            {loyalty && <StatCard label="Încasat prin club" value={`${fmt(stats.ronThisMonth)} lei`} hint="suma bonurilor luna asta" />}
            {loyalty && <StatCard label="Monede date" value={fmt(stats.coinsIssuedThisMonth)} hint={`${stats.rewardsRedeemedThisMonth} premii luate`} />}
            {gamification && <StatCard label="Quest-uri terminate" value={fmt(stats.questsCompletedThisMonth)} hint={`${stats.activeQuests} quest-uri active`} />}
          </div>
          {loyalty && (
            <div className="card-box">
              <div className="row">
                <h2>Vizite în ultimele 14 zile</h2>
                <span className="muted small">{fmt(stats.last14Days.reduce((a, d) => a + d.visits, 0))} vizite</span>
              </div>
              <Bars
                label="Vizite pe zi"
                data={stats.last14Days.map((d) => ({
                  key: new Date(d.date).getDate().toString(),
                  value: d.visits,
                  title: `${date(d.date)}: ${d.visits} vizite, ${d.ron} lei`,
                }))}
              />
            </div>
          )}
        </>
      )}
      {(loyalty || gamification) && (
        <div className="card-box app-promo">
          <Qr value={url} size={132} />
          <div>
            <h2>Aplicația clienților</h2>
            <p className="small">
              Clienții scanează codul (de pe masă, de la casă sau de pe un afiș), își fac cont și strâng monede și XP.
              {role === 'OWNER' && ' Culorile și numele le schimbi din Aspect.'}
            </p>
            <p className="small"><a href={url} target="_blank" rel="noreferrer">{url}</a></p>
          </div>
        </div>
      )}
      {config.modules.length === 0 && <p className="muted">Firma nu are module active. Le pornești din Abonament.</p>}
    </section>
  )
}

export function LocationsPanel({ role }: { role: MembershipRole }) {
  const [items, setItems] = useState<Location[]>([])
  const [name, setName] = useState('')
  const [address, setAddress] = useState('')
  const [error, setError] = useState<string | null>(null)
  useEffect(() => {
    api.locations().then(setItems).catch((e: Error) => setError(e.message))
  }, [])

  async function add(e: FormEvent) {
    e.preventDefault()
    setError(null)
    try {
      const created = await api.createLocation({ name: name.trim(), address: address.trim() || undefined })
      setItems((prev) => [...prev, created].sort((a, b) => a.name.localeCompare(b.name)))
      setName('')
      setAddress('')
    } catch (err) {
      setError((err as Error).message)
    }
  }

  return (
    <section>
      <h1 className="page-title">Locații</h1>
      <ul className="list">
        {items.map((l) => (
          <li key={l.id}><strong>{l.name}</strong>{l.address && <span className="muted"> · {l.address}</span>}</li>
        ))}
        {items.length === 0 && <li className="muted">Nicio locație încă</li>}
      </ul>
      {role === 'OWNER' && (
        <form onSubmit={add} className="form">
          <input required placeholder="Nume locație" value={name} onChange={(e) => setName(e.target.value)} />
          <input placeholder="Adresă (opțional)" value={address} onChange={(e) => setAddress(e.target.value)} />
          <button type="submit">Adaugă</button>
        </form>
      )}
      {error && <p className="error">{error}</p>}
    </section>
  )
}

export function TeamPanel() {
  const [items, setItems] = useState<StaffMember[]>([])
  const [form, setForm] = useState({ email: '', displayName: '', password: '', role: 'STAFF' as MembershipRole })
  const [error, setError] = useState<string | null>(null)
  const [msg, setMsg] = useState<string | null>(null)
  const load = useCallback(() => tenantApi.staff().then(setItems).catch((e: Error) => setError(e.message)), [])
  useEffect(() => {
    load()
  }, [load])
  const me = items.find((i) => i.userId === session.get()?.user.id)

  async function add(e: FormEvent) {
    e.preventDefault()
    setError(null)
    setMsg(null)
    try {
      const s = await tenantApi.addStaff({
        email: form.email.trim(),
        displayName: form.displayName.trim() || undefined,
        password: form.password || undefined,
        role: form.role,
      })
      setMsg(`${s.email} poate intra acum în dashboard${form.password ? ' cu parola dată' : ' cu contul existent'}.`)
      setForm({ email: '', displayName: '', password: '', role: 'STAFF' })
      load()
    } catch (err) {
      setError((err as Error).message)
    }
  }

  async function remove(s: StaffMember) {
    if (!window.confirm(`Scoți pe ${s.displayName ?? s.email} din echipă?`)) return
    setError(null)
    try {
      await tenantApi.removeStaff(s.userId)
      load()
    } catch (err) {
      setError((err as Error).message)
    }
  }

  return (
    <section>
      <h1 className="page-title">Echipă</h1>
      <p className="muted">Personalul lucrează la Casa și vede clienții; patronii văd tot și schimbă setările.</p>
      <table className="table">
        <thead><tr><th>Nume</th><th>Rol</th><th>Din</th><th /></tr></thead>
        <tbody>
          {items.map((s) => (
            <tr key={s.userId}>
              <td>{s.displayName ?? s.email}<div className="muted small">{s.email}</div></td>
              <td>{s.role === 'OWNER' ? 'Patron' : 'Personal'}</td>
              <td className="small">{date(s.since)}</td>
              <td>{s !== me && <button className="link" onClick={() => remove(s)}>Scoate</button>}</td>
            </tr>
          ))}
        </tbody>
      </table>
      <h2>Adaugă în echipă</h2>
      <form onSubmit={add} className="tenant-form">
        <div className="colors">
          <label>Email<input type="email" required value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} /></label>
          <label>Nume<input value={form.displayName} onChange={(e) => setForm({ ...form, displayName: e.target.value })} /></label>
        </div>
        <div className="colors">
          <label>
            Parolă inițială
            <input type="password" minLength={8} autoComplete="new-password" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} />
            <span className="muted small">Minim 8 caractere. Gol dacă emailul are deja cont.</span>
          </label>
          <label>
            Rol
            <select value={form.role} onChange={(e) => setForm({ ...form, role: e.target.value as MembershipRole })}>
              <option value="STAFF">Personal (casă)</option>
              <option value="OWNER">Patron</option>
            </select>
          </label>
        </div>
        {msg && <p className="success">{msg}</p>}
        {error && <p className="error">{error}</p>}
        <button type="submit">Adaugă</button>
      </form>
    </section>
  )
}

export function AppearancePanel({ onSaved }: { onSaved: () => void }) {
  const [s, setS] = useState<TenantSettings | null>(null)
  const [form, setForm] = useState({ appName: '', logoUrl: '', primaryColor: '#3b5bdb', secondaryColor: '#f08c00', coinsPerRon: '1' })
  const [msg, setMsg] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  useEffect(() => {
    tenantApi.settings().then((x) => {
      setS(x)
      setForm({
        appName: x.appName ?? x.name,
        logoUrl: x.logoUrl ?? '',
        primaryColor: x.primaryColor ?? '#3b5bdb',
        secondaryColor: x.secondaryColor ?? '#f08c00',
        coinsPerRon: String(x.coinsPerRon),
      })
    }).catch((e: Error) => setError(e.message))
  }, [])

  async function save(e: FormEvent) {
    e.preventDefault()
    setError(null)
    setMsg(null)
    try {
      await tenantApi.appearance({
        appName: form.appName.trim() || undefined,
        logoUrl: form.logoUrl.trim() || undefined,
        primaryColor: form.primaryColor,
        secondaryColor: form.secondaryColor,
        coinsPerRon: Number(form.coinsPerRon),
      })
      setMsg('Salvat. Aplicația clienților folosește noul aspect de acum.')
      onSaved()
    } catch (err) {
      setError((err as Error).message)
    }
  }

  if (!s) return <section>{error ? <p className="error">{error}</p> : <p className="muted">Se încarcă...</p>}</section>
  const name = form.appName || s.name
  return (
    <section>
      <h1 className="page-title">Aspect</h1>
      <div className="split">
        <form onSubmit={save} className="tenant-form">
          <label>Numele aplicației<input value={form.appName} onChange={(e) => setForm({ ...form, appName: e.target.value })} /></label>
          <label>Logo (URL imagine)<input value={form.logoUrl} placeholder="https://..." onChange={(e) => setForm({ ...form, logoUrl: e.target.value })} /></label>
          <div className="colors">
            <label>Culoare principală<input type="color" value={form.primaryColor} onChange={(e) => setForm({ ...form, primaryColor: e.target.value })} /></label>
            <label>Culoare secundară<input type="color" value={form.secondaryColor} onChange={(e) => setForm({ ...form, secondaryColor: e.target.value })} /></label>
          </div>
          <label>
            Monede pentru fiecare leu de pe bon
            <input type="number" min={1} max={100} value={form.coinsPerRon} onChange={(e) => setForm({ ...form, coinsPerRon: e.target.value })} />
            <span className="muted small">Un bon de 50 lei dă {50 * (Number(form.coinsPerRon) || 0)} monede.</span>
          </label>
          {msg && <p className="success">{msg}</p>}
          {error && <p className="error">{error}</p>}
          <button type="submit">Salvează</button>
        </form>
        <div className="mini-phone" aria-label="Previzualizare aplicație">
          <div className="mini-top" style={{ background: form.primaryColor }}>
            {form.logoUrl && <img src={form.logoUrl} alt="" />}
            <strong>{name}</strong>
            <span>🪙 120</span>
          </div>
          <div className="mini-body">
            <p><strong>Salut, Ana!</strong></p>
            <div className="mini-card">
              <span className="mini-badge" style={{ background: form.primaryColor }}>Nivel 3</span>
              <div className="mini-bar"><div style={{ width: '60%', background: form.secondaryColor }} /></div>
            </div>
            <div className="mini-card" style={{ background: `color-mix(in srgb, ${form.secondaryColor} 14%, #fff)` }}>🪙 120 monede</div>
            <button className="mini-btn" style={{ background: form.primaryColor }}>Ia premiul</button>
          </div>
        </div>
      </div>
    </section>
  )
}

export function SubscriptionPanel({ onChanged }: { onChanged: () => void }) {
  const [s, setS] = useState<TenantSettings | null>(null)
  const [plans, setPlans] = useState<PlanInfo[]>([])
  const [history, setHistory] = useState<PlanRequest[]>([])
  const [choice, setChoice] = useState<PlanInfo | null>(null)
  const [wanted, setWanted] = useState<PlatformModule[]>([])
  const [note, setNote] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [msg, setMsg] = useState<string | null>(null)

  const load = useCallback(() => {
    tenantApi.settings().then(setS).catch((e: Error) => setError(e.message))
    tenantApi.planRequests().then(setHistory).catch(() => setHistory([]))
  }, [])
  useEffect(() => {
    load()
    plansApi.all().then(setPlans).catch(() => setPlans([]))
  }, [load])

  async function toggleModule(m: PlatformModule) {
    if (!s) return
    setError(null)
    const next = s.modules.includes(m) ? s.modules.filter((x) => x !== m) : [...s.modules, m]
    try {
      setS(await tenantApi.setModules(next))
      onChanged()
    } catch (err) {
      setError((err as Error).message)
    }
  }

  function pick(p: PlanInfo) {
    setChoice(p)
    setWanted(p.modules.filter((m) => BUILT_MODULES.includes(m) || s?.modules.includes(m)))
    setMsg(null)
    setError(null)
  }

  async function send(e: FormEvent) {
    e.preventDefault()
    if (!choice) return
    setError(null)
    try {
      await tenantApi.requestPlan({ plan: choice.plan, modules: wanted, note: note.trim() || undefined })
      setMsg('Cererea a fost trimisă. Echipa PhygitalHub o aprobă și modulele apar automat în aplicație.')
      setChoice(null)
      setNote('')
      load()
    } catch (err) {
      setError((err as Error).message)
    }
  }

  async function cancel(r: PlanRequest) {
    await tenantApi.cancelRequest(r.id).catch((e: Error) => setError(e.message))
    load()
  }

  if (!s) return <section>{error ? <p className="error">{error}</p> : <p className="muted">Se încarcă...</p>}</section>
  const limit = (used: number, max: number | null) => (max === null ? `${used} (nelimitat)` : `${used} din ${max}`)
  const allModules = Object.keys(MODULE_LABELS) as PlatformModule[]

  return (
    <section>
      <h1 className="page-title">Abonament și module</h1>
      {s.status !== 'ACTIVE' && (
        <p className="banner-warn">Firma este suspendată: aplicația clienților și modulele sunt oprite. Contactează echipa PhygitalHub.</p>
      )}
      <div className="card-box">
        <div className="row">
          <div>
            <span className="muted small">Planul tău</span>
            <h2 className="plan-name">{s.plan.label}</h2>
          </div>
          <div className="usage">
            <span>Locații: <strong>{limit(s.usage.locations, s.usage.maxLocations)}</strong></span>
            <span>Personal: <strong>{limit(s.usage.staff, s.usage.maxStaff)}</strong></span>
          </div>
        </div>
        <h3>Module</h3>
        <div className="module-grid">
          {allModules.map((m) => {
            const inPlan = s.plan.modules.includes(m) || s.modules.includes(m)
            const on = s.modules.includes(m)
            return (
              <label key={m} className={`module ${on ? 'on' : ''} ${inPlan ? '' : 'locked'}`}>
                <input type="checkbox" checked={on} disabled={!inPlan || s.status !== 'ACTIVE'} onChange={() => toggleModule(m)} />
                <span>
                  <strong>{MODULE_LABELS[m]}</strong>
                  <span className="muted small">
                    {!inPlan ? 'Necesită upgrade' : BUILT_MODULES.includes(m) ? (on ? 'Activ în aplicație' : 'Oprit') : 'În curând'}
                  </span>
                </span>
              </label>
            )
          })}
        </div>
        {error && <p className="error">{error}</p>}
      </div>

      {s.pendingRequest ? (
        <div className="card-box pending">
          <strong>Cerere în așteptare: {s.plan.label} → {plans.find((p) => p.plan === s.pendingRequest!.requestedPlan)?.label ?? s.pendingRequest.requestedPlan}</strong>
          <p className="small">Trimisă pe {date(s.pendingRequest.createdAt)}. Te anunțăm când e aprobată.</p>
          <button className="link" onClick={() => cancel(s.pendingRequest!)}>Anulează cererea</button>
        </div>
      ) : (
        <>
          <h2>Schimbă planul</h2>
          {msg && <p className="success">{msg}</p>}
          <div className="plans">
            {plans.map((p) => (
              <div key={p.plan} className={`plan ${p.plan === s.plan.plan ? 'current' : ''} ${choice?.plan === p.plan ? 'chosen' : ''}`}>
                <h3>{p.label}</h3>
                <p className="price">{p.priceFrom ? 'de la ' : ''}{p.priceEurPerLocation} €<span className="muted small"> / locație / lună</span></p>
                <ul>{p.features.map((f) => <li key={f}>{f}</li>)}</ul>
                {p.plan === s.plan.plan ? (
                  <span className="muted small">Planul actual</span>
                ) : (
                  <button className="btn-outline" onClick={() => pick(p)}>Alege {p.label}</button>
                )}
              </div>
            ))}
          </div>
          {choice && (
            <form onSubmit={send} className="tenant-form">
              <strong>Cerere pentru {choice.label}</strong>
              <fieldset>
                <legend>Ce module vrei active după aprobare</legend>
                {choice.modules.map((m) => (
                  <label key={m} className="checkbox">
                    <input type="checkbox" checked={wanted.includes(m)} onChange={() => setWanted((w) => (w.includes(m) ? w.filter((x) => x !== m) : [...w, m]))} />
                    {MODULE_LABELS[m]}{!BUILT_MODULES.includes(m) && <span className="muted small"> (în curând)</span>}
                  </label>
                ))}
              </fieldset>
              <label>Mesaj pentru echipa PhygitalHub (opțional)<input value={note} onChange={(e) => setNote(e.target.value)} placeholder="ex. deschidem a doua locație în martie" /></label>
              {error && <p className="error">{error}</p>}
              <button type="submit">Trimite cererea</button>
            </form>
          )}
        </>
      )}

      {history.length > 0 && (
        <>
          <h2>Istoric cereri</h2>
          <table className="table">
            <thead><tr><th>Data</th><th>Schimbare</th><th>Stare</th><th>Răspuns</th></tr></thead>
            <tbody>
              {history.map((r) => (
                <tr key={r.id}>
                  <td className="small">{date(r.createdAt)}</td>
                  <td>{r.currentPlan} → {r.requestedPlan}</td>
                  <td><span className={`pill ${r.status.toLowerCase()}`}>{REQUEST_STATUS_LABELS[r.status]}</span></td>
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
