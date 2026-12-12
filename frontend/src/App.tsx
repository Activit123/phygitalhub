import { useEffect, useState, type FormEvent } from 'react'
import { api, MODULE_LABELS, type Location, type TenantConfig } from './api'

export default function App() {
  const [config, setConfig] = useState<TenantConfig | null>(null)
  const [locations, setLocations] = useState<Location[]>([])
  const [error, setError] = useState<string | null>(null)
  const [name, setName] = useState('')
  const [address, setAddress] = useState('')

  useEffect(() => {
    Promise.all([api.tenantConfig(), api.locations()])
      .then(([cfg, locs]) => {
        setConfig(cfg)
        setLocations(locs)
      })
      .catch((e: Error) => setError(e.message))
  }, [])

  // Branding-ul tenantului devine temă pentru tot dashboard-ul.
  useEffect(() => {
    const root = document.documentElement
    if (config?.branding.primaryColor) root.style.setProperty('--brand-primary', config.branding.primaryColor)
    if (config?.branding.secondaryColor) root.style.setProperty('--brand-secondary', config.branding.secondaryColor)
  }, [config])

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

  return (
    <main className="page">
      <header className="header">
        {config.branding.logoUrl && <img src={config.branding.logoUrl} alt="" className="logo" />}
        <div>
          <h1>{config.branding.appName ?? config.name}</h1>
          <p className="muted">Dashboard B2B · {config.slug}</p>
        </div>
        <a href="?platform" className="header-link">Toate firmele</a>
      </header>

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
        <form onSubmit={addLocation} className="form">
          <input placeholder="Nume locație" value={name} onChange={(e) => setName(e.target.value)} />
          <input placeholder="Adresă (opțional)" value={address} onChange={(e) => setAddress(e.target.value)} />
          <button type="submit">Adaugă</button>
        </form>
      </section>
    </main>
  )
}
