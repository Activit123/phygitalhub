import { useCallback, useEffect, useState } from 'react'
import { api, authApi, session, type MembershipRole, type TenantConfig } from './api'
import { CasaPanel, CustomersPanel, QuestsPanel, RewardsPanel } from './DashboardPanels'
import Login from './Login'
import Shell, { type NavItem } from './Shell'
import { AppearancePanel, appUrl, LocationsPanel, OverviewPanel, SubscriptionPanel, TeamPanel } from './TenantPanels'

const DASHBOARD_ROLES: MembershipRole[] = ['OWNER', 'STAFF']

type Tab = 'overview' | 'casa' | 'quests' | 'rewards' | 'customers' | 'locations' | 'team' | 'appearance' | 'subscription'

/** Dashboard-ul firmei: patronul vede tot, personalul doar casa, clienții și cifrele. */
export default function App() {
  const [config, setConfig] = useState<TenantConfig | null>(null)
  const [loggedIn, setLoggedIn] = useState(() => session.get() !== null)
  const [role, setRole] = useState<MembershipRole | null | undefined>(undefined)
  const [error, setError] = useState<string | null>(null)
  const [tab, setTab] = useState<Tab>(() => (window.location.hash.slice(1) as Tab) || 'overview')

  const loadConfig = useCallback(() => {
    api.tenantConfig().then(setConfig).catch((e: Error) => setError(e.message))
  }, [])
  useEffect(loadConfig, [loadConfig])

  useEffect(() => {
    if (!loggedIn) return
    authApi
      .me()
      .then((me) => setRole(me.role))
      .catch((e: Error) => {
        if (!session.get()) setLoggedIn(false)
        else setError(e.message)
      })
  }, [loggedIn])

  // Branding-ul firmei devine tema dashboard-ului.
  useEffect(() => {
    const root = document.documentElement
    if (config?.branding.primaryColor) root.style.setProperty('--brand-primary', config.branding.primaryColor)
    if (config?.branding.secondaryColor) root.style.setProperty('--brand-secondary', config.branding.secondaryColor)
    if (config) document.title = `${config.branding.appName ?? config.name} · Dashboard`
  }, [config])

  function navigate(t: Tab) {
    setTab(t)
    window.history.replaceState(null, '', `${window.location.search}#${t}`)
  }

  function logout() {
    session.clear()
    setRole(undefined)
    setLoggedIn(false)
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
  if (!loggedIn) return <Login title={appName} subtitle="Dashboard pentru echipa firmei" onLoggedIn={() => setLoggedIn(true)} />
  if (role === undefined) return <main className="page"><p>Se încarcă...</p></main>

  const user = session.get()?.user
  if (!role || !DASHBOARD_ROLES.includes(role))
    return (
      <main className="page narrow">
        <h1>{appName}</h1>
        <p className="error">Contul {user?.email} nu face parte din echipa acestei firme.</p>
        <p><a href={appUrl(config.slug)}>Deschide aplicația clienților</a> · <button className="link" onClick={logout}>Ieșire</button></p>
      </main>
    )

  const loyalty = config.modules.includes('LOYALTY')
  const gamification = config.modules.includes('GAMIFICATION')
  const owner = role === 'OWNER'
  const all: (NavItem<Tab> & { show: boolean })[] = [
    { id: 'overview', label: 'Prezentare', icon: '◧', show: true },
    { id: 'casa', label: 'Casa', icon: '⌁', show: loyalty || gamification },
    { id: 'customers', label: 'Clienți', icon: '☺', show: loyalty || gamification },
    { id: 'quests', label: 'Quest-uri', icon: '★', show: owner && gamification },
    { id: 'rewards', label: 'Recompense', icon: '🎁', show: owner && loyalty },
    { id: 'locations', label: 'Locații', icon: '⌖', show: true },
    { id: 'team', label: 'Echipă', icon: '◎', show: owner },
    { id: 'appearance', label: 'Aspect', icon: '◐', show: owner },
    { id: 'subscription', label: 'Abonament', icon: '◆', show: owner },
  ]
  const nav = all.filter((n) => n.show)
  const current = nav.some((n) => n.id === tab) ? tab : 'overview'

  return (
    <Shell
      brand={appName}
      subtitle={owner ? 'Patron' : 'Personal'}
      logoUrl={config.branding.logoUrl}
      nav={nav}
      active={current}
      onNavigate={navigate}
      user={user?.email}
      extra={user?.platformAdmin ? <a href="?platform" className="small">← Hub PhygitalHub</a> : undefined}
      onLogout={logout}
    >
      {config.active === false && (
        <p className="banner-warn">Firma este suspendată. Aplicația clienților și modulele sunt oprite.</p>
      )}
      {current === 'overview' && <OverviewPanel config={config} role={role} />}
      {current === 'casa' && <CasaPanel loyalty={loyalty} gamification={gamification} />}
      {current === 'customers' && <CustomersPanel loyalty={loyalty} gamification={gamification} />}
      {current === 'quests' && <QuestsPanel loyalty={loyalty} />}
      {current === 'rewards' && <RewardsPanel />}
      {current === 'locations' && <LocationsPanel role={role} />}
      {current === 'team' && <TeamPanel />}
      {current === 'appearance' && <AppearancePanel onSaved={loadConfig} />}
      {current === 'subscription' && <SubscriptionPanel onChanged={loadConfig} />}
    </Shell>
  )
}
