import { useState, type ReactNode } from 'react'

export interface NavItem<T extends string> {
  id: T
  label: string
  icon: string
  badge?: number
}

/** Cadrul comun pentru dashboard-ul firmei și hub-ul de admin: meniu lateral, bară sus, conținut. */
export default function Shell<T extends string>({
  brand,
  subtitle,
  logoUrl,
  nav,
  active,
  onNavigate,
  user,
  extra,
  onLogout,
  children,
}: {
  brand: string
  subtitle: string
  logoUrl?: string | null
  nav: NavItem<T>[]
  active: T
  onNavigate: (id: T) => void
  user?: string
  extra?: ReactNode
  onLogout: () => void
  children: ReactNode
}) {
  // Pe telefon meniul se strânge într-un buton ☰.
  const [open, setOpen] = useState(false)
  const current = nav.find((n) => n.id === active)
  return (
    <div className="shell">
      <aside className={`side ${open ? 'open' : ''}`}>
        <div className="side-brand">
          {logoUrl ? <img src={logoUrl} alt="" /> : <span className="side-mark">{brand.slice(0, 1)}</span>}
          <div>
            <strong>{brand}</strong>
            <span className="side-sub">{subtitle}</span>
            <span className="side-current">{current?.label}</span>
          </div>
          <button className="menu-btn" aria-label="Meniu" aria-expanded={open} onClick={() => setOpen(!open)}>
            {open ? '✕' : '☰'}
            {!open && nav.some((n) => n.badge) && <span className="menu-dot" />}
          </button>
        </div>
        <nav>
          {nav.map((n) => (
            <button
              key={n.id}
              className={n.id === active ? 'active' : ''}
              onClick={() => {
                onNavigate(n.id)
                setOpen(false)
                window.scrollTo(0, 0)
              }}
            >
              <span className="ico" aria-hidden>{n.icon}</span>
              {n.label}
              {!!n.badge && <span className="nav-badge">{n.badge}</span>}
            </button>
          ))}
        </nav>
        <div className="side-foot">
          {extra}
          {user && <span className="muted small">{user}</span>}
          <button className="link" onClick={onLogout}>Ieșire</button>
        </div>
      </aside>
      <main className="content">{children}</main>
    </div>
  )
}

export function StatCard({ label, value, hint }: { label: string; value: ReactNode; hint?: string }) {
  return (
    <div className="stat">
      <span className="stat-label">{label}</span>
      <span className="stat-value">{value}</span>
      {hint && <span className="muted small">{hint}</span>}
    </div>
  )
}

/** Grafic simplu cu bare (fără bibliotecă): o bară pe zi. */
export function Bars({ data, label }: { data: { key: string; value: number; title: string }[]; label: string }) {
  const max = Math.max(1, ...data.map((d) => d.value))
  return (
    <div className="bars" role="img" aria-label={label}>
      {data.map((d) => (
        <div key={d.key} className="bar-col" title={d.title}>
          <span className="bar-val">{d.value || ''}</span>
          <div className="bar-track">
            <div className="bar-fill" style={{ height: `${(d.value / max) * 100}%` }} />
          </div>
          <span className="bar-key">{d.key}</span>
        </div>
      ))}
    </div>
  )
}
