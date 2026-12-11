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

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const res = await fetch(`${API_URL}${path}`, {
    ...init,
    headers: { 'Content-Type': 'application/json', ...tenantHeaders(), ...init.headers },
  })
  if (!res.ok) {
    throw new Error(`${res.status} ${res.statusText}`)
  }
  return res.json() as Promise<T>
}

export const api = {
  tenantConfig: () => request<TenantConfig>('/api/tenant/config'),
  locations: () => request<Location[]>('/api/locations'),
  createLocation: (body: { name: string; address?: string }) =>
    request<Location>('/api/locations', { method: 'POST', body: JSON.stringify(body) }),
}
