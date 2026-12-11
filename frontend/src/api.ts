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
}

export interface Location {
  id: string
  name: string
  address: string | null
  createdAt: string
}

const API_URL = import.meta.env.VITE_API_URL ?? ''

/**
 * În producție tenantul vine din subdomeniu (backend-ul îl citește din Host).
 * În dezvoltare (localhost) îl trimitem explicit în headerul X-Tenant:
 * din `?tenant=<slug>` în URL, altfel din VITE_DEV_TENANT.
 */
function tenantHeaders(): Record<string, string> {
  const fromUrl = import.meta.env.DEV ? new URLSearchParams(window.location.search).get('tenant') : null
  const devTenant = fromUrl || import.meta.env.VITE_DEV_TENANT
  return devTenant ? { 'X-Tenant': devTenant } : {}
}

export class ApiError extends Error {
  constructor(
    public status: number,
    message: string,
  ) {
    super(message)
  }
}

async function errorMessage(res: Response): Promise<string> {
  try {
    const body = await res.json()
    return body.error || body.detail || body.message || `${res.status} ${res.statusText}`
  } catch {
    return `${res.status} ${res.statusText}`
  }
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const res = await fetch(`${API_URL}${path}`, {
    ...init,
    headers: { 'Content-Type': 'application/json', ...tenantHeaders(), ...init.headers },
  })
  if (!res.ok) {
    throw new ApiError(res.status, await errorMessage(res))
  }
  return res.json() as Promise<T>
}

/** Cererile echipei PhygitalHub: fără tenant, cu cheia de platformă. */
async function platformRequest<T>(path: string, key: string, init: RequestInit = {}): Promise<T> {
  const res = await fetch(`${API_URL}${path}`, {
    ...init,
    headers: { 'Content-Type': 'application/json', 'X-Platform-Key': key, ...init.headers },
  })
  if (!res.ok) {
    const message =
      res.status === 403
        ? 'Cheie de platformă greșită'
        : res.status === 409
          ? 'Adresa (slug) este deja folosită de altă firmă'
          : await errorMessage(res)
    throw new ApiError(res.status, message)
  }
  return res.json() as Promise<T>
}

export const platformApi = {
  tenants: (key: string) => platformRequest<Tenant[]>('/api/platform/tenants', key),
  createTenant: (key: string, body: CreateTenantRequest) =>
    platformRequest<Tenant>('/api/platform/tenants', key, { method: 'POST', body: JSON.stringify(body) }),
}

export const api = {
  tenantConfig: () => request<TenantConfig>('/api/tenant/config'),
  locations: () => request<Location[]>('/api/locations'),
  createLocation: (body: { name: string; address?: string }) =>
    request<Location>('/api/locations', { method: 'POST', body: JSON.stringify(body) }),
}
