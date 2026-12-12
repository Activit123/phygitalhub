import { useCallback, useEffect, useState, type FormEvent } from 'react'
import {
  ApiError,
  api,
  appApi,
  authApi,
  session,
  type LeaderboardEntry,
  type MemberProfile,
  type Quest,
  type Redemption,
  type Reward,
  type TenantConfig,
  questRule,
} from './api'
import Qr from './Qr'

type Tab = 'home' | 'quests' | 'rewards' | 'ranking' | 'profile'

/**
 * Aplicația pe care o folosesc clienții firmei, pe telefon. Culorile, numele și meniul de jos
 * vin din configurația firmei: un modul dezactivat nu apare deloc.
 */
export default function CustomerApp() {
  const [config, setConfig] = useState<TenantConfig | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [loggedIn, setLoggedIn] = useState(() => session.get() !== null)
  const [me, setMe] = useState<MemberProfile | null>(null)
  const [notMember, setNotMember] = useState(false)
  const [tab, setTab] = useState<Tab>('home')

  useEffect(() => {
    api.tenantConfig().then(setConfig).catch((e: Error) => setError(e.message))
  }, [])

  useEffect(() => {
    const root = document.documentElement
    if (config?.branding.primaryColor) root.style.setProperty('--brand-primary', config.branding.primaryColor)
    if (config?.branding.secondaryColor) root.style.setProperty('--brand-secondary', config.branding.secondaryColor)
    if (config) document.title = config.branding.appName ?? config.name
  }, [config])

  const refreshMe = useCallback(() => {
    appApi
      .me()
      .then((p) => {
        setMe(p)
        setNotMember(false)
      })
      .catch((e: ApiError) => {
        if (!session.get()) setLoggedIn(false)
        else if (e.status === 403 || e.status === 404) setNotMember(true)
        else setError(e.message)
      })
  }, [])

  useEffect(() => {
    if (!loggedIn) return
    refreshMe()
    // Monedele și XP-ul se schimbă când clientul e la casă: reîmprospătăm cât timp aplicația e deschisă.
    const timer = window.setInterval(() => document.visibilityState === 'visible' && refreshMe(), 8000)
    return () => window.clearInterval(timer)
  }, [loggedIn, refreshMe])

  if (error) return <div className="phone"><p className="error pad">Nu am putut încărca aplicația: {error}</p></div>
  if (!config) return <div className="phone"><p className="pad muted">Se încarcă...</p></div>

  const appName = config.branding.appName ?? config.name
  const loyalty = config.modules.includes('LOYALTY')
  const gamification = config.modules.includes('GAMIFICATION')

  if (config.active === false)
    return (
      <div className="phone">
        <div className="hero">
          <h1>{appName}</h1>
          <p>Aplicația e momentan indisponibilă. Monedele și nivelul tău rămân salvate.</p>
        </div>
      </div>
    )

  if (!loggedIn) return <Welcome config={config} appName={appName} onDone={() => setLoggedIn(true)} />

  function logout() {
    session.clear()
    setMe(null)
    setNotMember(false)
    setTab('home')
    setLoggedIn(false)
  }

  if (notMember)
    return (
      <div className="phone">
        <div className="pad">
          <h1>{appName}</h1>
          <p>Ești conectat ca {session.get()?.user.email}, dar nu ești încă în clubul {config.name}.</p>
          <button className="btn" onClick={() => appApi.join().then(() => refreshMe()).catch((e: Error) => setError(e.message))}>
            Intră în club
          </button>
          <p><button className="link" onClick={logout}>Alt cont</button></p>
        </div>
      </div>
    )
  if (!me) return <div className="phone"><p className="pad muted">Se încarcă...</p></div>

  const tabs: { id: Tab; label: string; icon: string; show: boolean }[] = [
    { id: 'home', label: 'Acasă', icon: '⌂', show: true },
    { id: 'quests', label: 'Quest-uri', icon: '★', show: gamification },
    { id: 'rewards', label: 'Premii', icon: '🎁', show: loyalty },
    { id: 'ranking', label: 'Clasament', icon: '🏆', show: gamification },
    { id: 'profile', label: 'Profil', icon: '☺', show: true },
  ]

  return (
    <div className="phone">
      <header className="app-top">
        {config.branding.logoUrl && <img src={config.branding.logoUrl} alt="" className="app-logo" />}
        <strong>{appName}</strong>
        {loyalty && <span className="coins-pill">🪙 {me.coins}</span>}
      </header>
      <div className="app-body">
        {tab === 'home' && <Home me={me} loyalty={loyalty} gamification={gamification} goto={setTab} />}
        {tab === 'quests' && <Quests />}
        {tab === 'rewards' && <Rewards coins={me.coins} onChange={refreshMe} />}
        {tab === 'ranking' && <Ranking />}
        {tab === 'profile' && <Profile me={me} config={config} onLogout={logout} />}
      </div>
      <nav className="app-nav">
        {tabs.filter((t) => t.show).map((t) => (
          <button key={t.id} className={t.id === tab ? 'active' : ''} onClick={() => setTab(t.id)}>
            <span aria-hidden>{t.icon}</span>
            {t.label}
          </button>
        ))}
      </nav>
    </div>
  )
}

function Welcome({ config, appName, onDone }: { config: TenantConfig; appName: string; onDone: () => void }) {
  const [mode, setMode] = useState<'register' | 'login'>('register')
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      if (mode === 'register') await authApi.register({ email: email.trim(), password, displayName: name.trim() || undefined })
      else await authApi.login(email.trim(), password)
      onDone()
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="phone welcome">
      <div className="hero">
        {config.branding.logoUrl && <img src={config.branding.logoUrl} alt="" className="hero-logo" />}
        <h1>{appName}</h1>
        <p>
          {config.modules.includes('LOYALTY') && 'Strângi monede la fiecare vizită și le schimbi pe premii. '}
          {config.modules.includes('GAMIFICATION') && 'Urci în nivel, termini quest-uri și intri în clasament.'}
        </p>
        <ul className="perks">
          {config.modules.includes('LOYALTY') && <li>🪙 Monede la fiecare bon</li>}
          {config.modules.includes('LOYALTY') && <li>🎁 Premii pe care le alegi tu</li>}
          {config.modules.includes('GAMIFICATION') && <li>★ Quest-uri și niveluri</li>}
          {config.modules.includes('GAMIFICATION') && <li>🏆 Clasamentul lunii</li>}
        </ul>
      </div>
      <div className="pad welcome-form">
        <h2 className="welcome-title">{mode === 'register' ? 'Intră în club' : 'Bine ai revenit'}</h2>
        <div className="seg">
          <button className={mode === 'register' ? 'active' : ''} onClick={() => setMode('register')}>Cont nou</button>
          <button className={mode === 'login' ? 'active' : ''} onClick={() => setMode('login')}>Am cont</button>
        </div>
        <form onSubmit={submit} className="app-form">
          {mode === 'register' && (
            <label>Numele tău<input value={name} onChange={(e) => setName(e.target.value)} autoComplete="name" /></label>
          )}
          <label>Email<input type="email" required value={email} onChange={(e) => setEmail(e.target.value)} autoComplete="username" /></label>
          <label>
            Parolă
            <input
              type="password"
              required
              minLength={mode === 'register' ? 8 : undefined}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete={mode === 'register' ? 'new-password' : 'current-password'}
            />
          </label>
          {error && <p className="error">{error}</p>}
          <button className="btn" disabled={busy}>{busy ? 'Un moment...' : mode === 'register' ? 'Intră în club' : 'Intră'}</button>
        </form>
      </div>
    </div>
  )
}

function LevelBar({ me }: { me: MemberProfile }) {
  const { level, xp, levelStartXp, nextLevelXp } = me.level
  const pct = Math.round(((xp - levelStartXp) / (nextLevelXp - levelStartXp)) * 100)
  return (
    <div className="card level">
      <div className="row">
        <span className="badge">Nivel {level}</span>
        <span className="muted small">{xp} XP</span>
      </div>
      <div className="bar"><div style={{ width: `${pct}%` }} /></div>
      <p className="muted small">Încă {nextLevelXp - xp} XP până la nivelul {level + 1}</p>
    </div>
  )
}

function Home({ me, loyalty, gamification, goto }: { me: MemberProfile; loyalty: boolean; gamification: boolean; goto: (t: Tab) => void }) {
  const [quests, setQuests] = useState<Quest[]>([])
  useEffect(() => {
    if (gamification) appApi.quests().then(setQuests).catch(() => setQuests([]))
  }, [gamification, me.level.xp])
  const open = quests.filter((q) => !q.completed).slice(0, 2)

  return (
    <div className="home-grid">
      <div className="home-main">
      <h2 className="hello">Salut, {me.displayName}!</h2>
      {gamification && <LevelBar me={me} />}
      {loyalty && (
        <div className="card coins" onClick={() => goto('rewards')}>
          <span className="big">🪙 {me.coins}</span>
          <span className="muted small">monede · vezi premiile →</span>
        </div>
      )}
      {open.length > 0 && (
        <>
          <h3>Quest-uri în curs</h3>
          {open.map((q) => <QuestCard key={q.id} q={q} />)}
          <button className="link" onClick={() => goto('quests')}>Toate quest-urile →</button>
        </>
      )}
      </div>
      <div className="home-side">
        <div className="card member-card">
          <Qr value={me.memberCode} size={150} />
          <div>
            <p className="muted small">Cardul tău de membru</p>
            <p className="code">{me.memberCode}</p>
            <p className="muted small">Arată-l la casă ca să primești monede și progres la quest-uri.</p>
          </div>
        </div>
      </div>
    </div>
  )
}

function QuestCard({ q }: { q: Quest }) {
  return (
    <div className={`card quest ${q.completed ? 'done' : ''}`}>
      <div className="row">
        <strong>{q.completed ? '✓ ' : ''}{q.title}</strong>
        <span className="muted small">{q.progress}/{q.target}</span>
      </div>
      <p className="small">{questRule(q)}</p>
      {q.description && <p className="muted small">{q.description}</p>}
      <div className="bar"><div style={{ width: `${Math.round((q.progress / q.target) * 100)}%` }} /></div>
      <p className="small">
        Premiu: {q.xpReward > 0 && <>+{q.xpReward} XP</>} {q.coinReward > 0 && <>+{q.coinReward} 🪙</>}
      </p>
    </div>
  )
}

function Quests() {
  const [quests, setQuests] = useState<Quest[] | null>(null)
  useEffect(() => {
    appApi.quests().then(setQuests).catch(() => setQuests([]))
  }, [])
  if (!quests) return <p className="muted">Se încarcă...</p>
  return (
    <>
      <h2>Quest-uri</h2>
      <p className="muted small">Progresul se adaugă la casă, când arăți cardul de membru. Cele săptămânale și lunare o iau de la capăt în fiecare perioadă.</p>
      {quests.length === 0 && <p className="muted">Firma nu are încă quest-uri.</p>}
      <div className="card-grid">
        {[...quests].sort((a, b) => Number(a.completed) - Number(b.completed)).map((q) => <QuestCard key={q.id} q={q} />)}
      </div>
    </>
  )
}

function Rewards({ coins, onChange }: { coins: number; onChange: () => void }) {
  const [rewards, setRewards] = useState<Reward[] | null>(null)
  const [mine, setMine] = useState<Redemption[]>([])
  const [shown, setShown] = useState<Redemption | null>(null)
  const [error, setError] = useState<string | null>(null)

  const load = useCallback(() => {
    appApi.rewards().then(setRewards).catch((e: Error) => setError(e.message))
    appApi.myRedemptions().then(setMine).catch(() => setMine([]))
  }, [])
  useEffect(load, [load])

  async function redeem(r: Reward) {
    if (!window.confirm(`Schimbi ${r.cost} monede pe „${r.name}”?`)) return
    setError(null)
    try {
      const red = await appApi.redeem(r.id)
      setShown(red)
      onChange()
      load()
    } catch (e) {
      setError((e as Error).message)
    }
  }

  if (shown)
    return (
      <div className="voucher">
        <h2>{shown.rewardName}</h2>
        <Qr value={shown.code} size={200} />
        <p className="code">{shown.code}</p>
        <p className="muted small">Arată codul la casă. Se poate folosi o singură dată.</p>
        <button
          className="btn"
          onClick={() => {
            setShown(null)
            load()
          }}
        >
          Gata
        </button>
      </div>
    )

  const unused = mine.filter((m) => m.status === 'ISSUED')
  const used = mine.filter((m) => m.status === 'USED')
  return (
    <>
      <h2>Premii</h2>
      <p className="muted small">Ai {coins} monede.</p>
      {error && <p className="error">{error}</p>}
      {rewards?.length === 0 && <p className="muted">Firma nu are încă premii.</p>}
      <div className="card-grid">
        {rewards?.map((r) => (
          <div key={r.id} className="card reward">
            <div>
              <strong>{r.name}</strong>
              {r.description && <p className="muted small">{r.description}</p>}
              {coins < r.cost && <p className="muted small">Îți mai trebuie {r.cost - coins} monede</p>}
            </div>
            <button className="btn small-btn" disabled={coins < r.cost} onClick={() => redeem(r)}>🪙 {r.cost}</button>
          </div>
        ))}
      </div>
      {unused.length > 0 && (
        <>
          <h3>De folosit</h3>
          {unused.map((m) => (
            <button key={m.id} className="card reward as-button" onClick={() => setShown(m)}>
              <span>{m.rewardName}</span>
              <span className="code small">{m.code}</span>
            </button>
          ))}
        </>
      )}
      {used.length > 0 && (
        <>
          <h3>Folosite</h3>
          {used.map((m) => (
            <div key={m.id} className="card reward used">
              <span>{m.rewardName}</span>
              <span className="muted small">{m.usedAt ? new Date(m.usedAt).toLocaleDateString('ro-RO') : ''}</span>
            </div>
          ))}
        </>
      )}
    </>
  )
}

function Ranking() {
  const [data, setData] = useState<{ top: LeaderboardEntry[]; me: LeaderboardEntry | null } | null>(null)
  useEffect(() => {
    appApi.leaderboard().then(setData).catch(() => setData({ top: [], me: null }))
  }, [])
  if (!data) return <p className="muted">Se încarcă...</p>
  const month = new Date().toLocaleDateString('ro-RO', { month: 'long' })
  const meInTop = data.top.some((e) => e.me)
  return (
    <>
      <h2>Clasamentul lunii {month}</h2>
      <p className="muted small">După XP-ul strâns luna aceasta.</p>
      {data.top.length === 0 && <p className="muted">Nimeni nu are încă XP luna aceasta. Poți fi primul!</p>}
      <ol className="ranking">
        {data.top.map((e) => (
          <li key={e.userId} className={e.me ? 'me' : ''}>
            <span className="rank">{e.rank <= 3 ? ['🥇', '🥈', '🥉'][e.rank - 1] : e.rank}</span>
            <span className="name">{e.displayName}{e.me && ' (tu)'}</span>
            <span>{e.xp} XP</span>
          </li>
        ))}
      </ol>
      {data.me && !meInTop && (
        <ol className="ranking">
          <li className="me">
            <span className="rank">{data.me.rank}</span>
            <span className="name">Tu</span>
            <span>{data.me.xp} XP</span>
          </li>
        </ol>
      )}
    </>
  )
}

function Profile({ me, config, onLogout }: { me: MemberProfile; config: TenantConfig; onLogout: () => void }) {
  return (
    <>
      <h2>Profil</h2>
      <div className="card">
        <p><strong>{me.displayName}</strong></p>
        <p className="muted small">{me.email}</p>
        <p className="muted small">Cod de membru: <span className="code small">{me.memberCode}</span></p>
      </div>
      <p className="muted small">Ești client la {config.name}.</p>
      <button className="btn secondary" onClick={onLogout}>Ieșire din cont</button>
    </>
  )
}
