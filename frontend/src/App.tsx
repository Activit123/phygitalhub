import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { api, authApi, MODULE_LABELS, session, type Location, type MembershipRole, type TenantConfig } from './api'
import { CasaPanel, CustomersPanel, QuestsPanel, RewardsPanel } from './DashboardPanels'
import Login from './Login'

const DASHBOARD_ROLES: MembershipRole[] = ['OWNER', 'STAFF']

type Tab = 'overview' | 'casa' | 'quests' | 'rewards' | 'customers'

export default function App() {
  const [config, setConfig] = useState<TenantConfig | null>(null)
  const [loggedIn, setLoggedIn] = useState(() => session.get() !== null)
  const [role, setRole] = useState<MembershipRole | null | undefined>(undefined)
  const [locations, setLocations] = useState<Location[]>([])
  const [error, setError] = useState<string | null>(null)
  const [name, setName] = useState('')
  const [address, setAddress] = useState('')
  const [tab, setTab] = useState<Tab>('overview')

  // Configurația firmei e publică: o încărcăm și pe ecranul de login, pentru branding.
  useEffect(() => {
    api.tenantConfig().then(setConfig).catch((e: Error) => setError(e.message))
  }, [])

  const loadDashboard = useCallback(() => {
    authApi
      .me()
      .then(async (me) => {
        setRole(me.role)
        if (me.role && DASHBOARD_ROLES.includes(me.role)) setLocations(await api.locations())
      })
      .catch((e: Error) => {
        if (!session.get()) setLoggedIn(false)
        else setError(e.message)
      })
  }, [])

  useEffect(() => {
    if (loggedIn) loadDashboard()
  }, [loggedIn, loadDashboard])

  // Branding-ul tenantului devine temă pentru tot dashboard-ul.
  useEffect(() => {
    const root = document.documentElement
    if (config?.branding.primaryColor) root.style.setProperty('--brand-primary', config.branding.primaryColor)
    if (config?.branding.secondaryColor) root.style.setProperty('--brand-secondary', config.branding.secondaryColor)
  }, [config])

  function logout() {
    session.clear()
    setRole(undefined)
    setLoggedIn(false)
  }

  async function addLocation(e: FormEvent) {
    e.preventDefault()
    if (!name.trim()) return
    try {
      const created = await api.createLocation({ name: name.trim(), address: address.trim() || undefined })
      setLocations((prev) => [...prev, created].sort((a, b) => a.name.localeCompare(b.name)))
      setName('')
      setAddress('')
    } catch (err) {
      setError((err as Error).message)
    }
  }

  if (error)
    return (
      <main className="page">
        <p className="error">Nu am putut încărca datele: {error}</p>
        <p><a href="?platform">Mergi la administrarea platformei</a></p>
      </main>
    )
  if (!config) return <main className="page"><p>Se încarcă...</p></main>

  const appName = config.branding.appName ?? config.name
  if (!loggedIn) return <Login title={appName} subtitle="Dashboard pentru administratorii firmei" onLoggedIn={() => setLoggedIn(true)} />
  if (role === undefined) return <main className="page"><p>Se încarcă...</p></main>

  const user = session.get()?.user
  const header = (
    <header className="header">
      {config.branding.logoUrl && <img src={config.branding.logoUrl} alt="" className="logo" />}
      <div>
        <h1>{appName}</h1>
        <p className="muted">Dashboard B2B · {config.slug}</p>
      </div>
      <div className="header-right">
        {user?.platformAdmin && <a href="?platform">Toate firmele</a>}
        <span className="muted small">{user?.email}</span>
        <button className="link" onClick={logout}>Ieșire</button>
      </div>
    </header>
  )

  if (!role || !DASHBOARD_ROLES.includes(role))
    return (
      <main className="page">
        {header}
        <p className="error">Contul tău nu are acces la dashboard-ul acestei firme.</p>
      </main>
    )

  const loyalty = config.modules.includes('LOYALTY')
  const gamification = config.modules.includes('GAMIFICATION')
  const owner = role === 'OWNER'
  const appLink = `?app&tenant=${config.slug}`
  const tabs: { id: Tab; label: string; show: boolean }[] = [
    { id: 'overview', label: 'Prezentare', show: true },
    { id: 'casa', label: 'Casa', show: loyalty || gamification },
    { id: 'quests', label: 'Quest-uri', show: owner && gamification },
    { id: 'rewards', label: 'Recompense', show: owner && loyalty },
    { id: 'customers', label: 'Clienți', show: loyalty || gamification },
  ]

  return (
    <main className="page">
      {header}
      <nav className="tabs">
        {tabs.filter((t) => t.show).map((t) => (
          <button key={t.id} className={t.id === tab ? 'active' : ''} onClick={() => setTab(t.id)}>{t.label}</button>
        ))}
      </nav>

      {tab === 'casa' && <CasaPanel loyalty={loyalty} gamification={gamification} />}
      {tab === 'quests' && <QuestsPanel loyalty={loyalty} />}
      {tab === 'rewards' && <RewardsPanel />}
      {tab === 'customers' && <CustomersPanel loyalty={loyalty} gamification={gamification} />}
      {tab === 'overview' && <>
      {(loyalty || gamification) && (
        <section className="panel">
          <strong>Aplicația clienților</strong>
          <p className="small">
            Clienții își fac cont și văd monedele, nivelul și premiile aici:{' '}
            <a href={appLink} target="_blank" rel="noreferrer">{window.location.origin}{window.location.pathname}{appLink}</a>
          </p>
        </section>
      )}

      <section>
        <h2>Module active</h2>
        <ul className="chips">
          {config.modules.length === 0 && <li className="muted">Niciun modul activ</li>}
          {config.modules.map((m) => (
            <li key={m} className="chip">{MODULE_LABELS[m] ?? m}</li>
          ))}
        </ul>
      </section>

      <section>
        <h2>Locații</h2>
        <ul className="list">
          {locations.map((l) => (
            <li key={l.id}>
              <strong>{l.name}</strong>
              {l.address && <span className="muted"> · {l.address}</span>}
            </li>
          ))}
          {locations.length === 0 && <li className="muted">Nicio locație încă</li>}
        </ul>
        {role === 'OWNER' && (
          <form onSubmit={addLocation} className="form">
            <input placeholder="Nume locație" value={name} onChange={(e) => setName(e.target.value)} />
            <input placeholder="Adresă (opțional)" value={address} onChange={(e) => setAddress(e.target.value)} />
            <button type="submit">Adaugă</button>
          </form>
        )}
      </section>
      </>}
    </main>
  )
}
