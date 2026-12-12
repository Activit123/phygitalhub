export type PlatformModule =
  | 'LOYALTY'
  | 'GAMIFICATION'
  | 'MENU_ORDERS'
  | 'AI_RECOMMENDATIONS'
  | 'SMART_TABLES'
  | 'SMART_LOCKERS'
  | 'XR'
  | 'ESCAPE_ROOM'

export interface TenantConfig {
  slug: string
  name: string
  branding: {
    appName: string | null
    logoUrl: string | null
    primaryColor: string | null
    secondaryColor: string | null
  }
  modules: PlatformModule[]
}

export type SubscriptionPlan = 'STARTER' | 'PRO' | 'ENTERPRISE'

export const ALL_MODULES: PlatformModule[] = [
  'LOYALTY',
  'GAMIFICATION',
  'MENU_ORDERS',
  'AI_RECOMMENDATIONS',
  'SMART_TABLES',
  'SMART_LOCKERS',
  'XR',
  'ESCAPE_ROOM',
]

export const MODULE_LABELS: Record<PlatformModule, string> = {
  LOYALTY: 'Loialitate',
  GAMIFICATION: 'Gamificare',
  MENU_ORDERS: 'Meniu și comenzi',
  AI_RECOMMENDATIONS: 'Recomandări AI',
  SMART_TABLES: 'Mese smart',
  SMART_LOCKERS: 'Lockere smart',
  XR: 'Realitate virtuală',
  ESCAPE_ROOM: 'Escape room',
}

export interface Tenant extends TenantConfig {
  id: string
  status: 'PENDING' | 'ACTIVE' | 'SUSPENDED'
  plan: SubscriptionPlan
}

export type MembershipRole = 'OWNER' | 'STAFF' | 'CUSTOMER'

export interface User {
  id: string
  email: string
  displayName: string | null
  platformAdmin: boolean
}

export interface Session {
  token: string
  expiresAt: string
  user: User
}

export interface CreateTenantRequest {
  slug: string
  name: string
  plan: SubscriptionPlan
  branding: {
    appName?: string
    logoUrl?: string
    primaryColor?: string
    secondaryColor?: string
  }
  modules: PlatformModule[]
  owner?: { email: string; password?: string; displayName?: string }
}

export interface Location {
  id: string
  name: string
  address: string | null
  createdAt: string
}

const API_URL = import.meta.env.VITE_API_URL ?? ''
const SESSION_KEY = 'phygitalhub.session'

/** Sesiunea (token-ul) e ținută în localStorage. */
export const session = {
  get(): Session | null {
    const raw = localStorage.getItem(SESSION_KEY)
    if (!raw) return null
    const s = JSON.parse(raw) as Session
    if (new Date(s.expiresAt).getTime() <= Date.now()) {
      localStorage.removeItem(SESSION_KEY)
      return null
    }
    return s
  },
  set(s: Session) {
    localStorage.setItem(SESSION_KEY, JSON.stringify(s))
  },
  clear() {
    localStorage.removeItem(SESSION_KEY)
  },
}

/**
 * Cu subdomenii per firmă, backend-ul citește tenantul din Host și nu trimitem nimic.
 * Până atunci (local și pe staging) îl trimitem în headerul X-Tenant, din `?tenant=<slug>` în URL,
 * altfel din VITE_DEV_TENANT. Headerul doar alege firma; accesul îl decide rolul din cont.
 */
export function devTenant(): string | null {
  const fromUrl = new URLSearchParams(window.location.search).get('tenant')
  return fromUrl || import.meta.env.VITE_DEV_TENANT || null
}

export class ApiError extends Error {
  constructor(
    public status: number,
    message: string,
  ) {
    super(message)
  }
}

const FRIENDLY: Record<number, string> = {
  401: 'Trebuie să te autentifici',
  403: 'Nu ai acces la această acțiune',
  409: 'Există deja (adresă sau email folosit)',
}

async function errorMessage(res: Response): Promise<string> {
  try {
    const body = await res.json()
    // Erorile Spring au `message`; filtrul de tenant răspunde doar cu `error`.
    if (typeof body.message === 'string' && body.message) return body.message
    if (body.status === undefined && typeof body.error === 'string') return body.error
  } catch {
    // corp gol sau ne-JSON
  }
  return FRIENDLY[res.status] ?? `${res.status} ${res.statusText}`
}

async function request<T>(path: string, init: RequestInit = {}, opts: { tenant?: boolean } = {}): Promise<T> {
  const headers: Record<string, string> = { 'Content-Type': 'application/json' }
  const s = session.get()
  if (s) headers.Authorization = `Bearer ${s.token}`
  const tenant = opts.tenant !== false ? devTenant() : null
  if (tenant) headers['X-Tenant'] = tenant
  const res = await fetch(`${API_URL}${path}`, { ...init, headers: { ...headers, ...init.headers } })
  if (!res.ok) {
    if (res.status === 401 && s) session.clear()
    throw new ApiError(res.status, await errorMessage(res))
  }
  return res.json() as Promise<T>
}

export const authApi = {
  login: async (email: string, password: string) => {
    const s = await request<Session>(
      '/api/auth/login',
      { method: 'POST', body: JSON.stringify({ email, password }) },
      { tenant: false },
    ).catch((e: ApiError) => {
      throw e.status === 401 ? new ApiError(401, 'Email sau parolă greșită') : e
    })
    session.set(s)
    return s
  },
  me: () => request<{ user: User; role: MembershipRole | null }>('/api/me'),
}

export const platformApi = {
  tenants: () => request<Tenant[]>('/api/platform/tenants', {}, { tenant: false }),
  createTenant: (body: CreateTenantRequest) =>
    request<Tenant>('/api/platform/tenants', { method: 'POST', body: JSON.stringify(body) }, { tenant: false }),
}

export const api = {
  tenantConfig: () => request<TenantConfig>('/api/tenant/config'),
  locations: () => request<Location[]>('/api/locations'),
  createLocation: (body: { name: string; address?: string }) =>
    request<Location>('/api/locations', { method: 'POST', body: JSON.stringify(body) }),
}
