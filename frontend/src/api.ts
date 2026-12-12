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

export interface LevelInfo {
  level: number
  xp: number
  levelStartXp: number
  nextLevelXp: number
}

export interface MemberProfile {
  userId: string
  displayName: string
  email: string
  role: MembershipRole
  memberCode: string
  coins: number
  level: LevelInfo
}

export type QuestCriterion = 'MANUAL' | 'VISITS' | 'SPEND_RON' | 'RECEIPT_MIN_RON'
export type QuestPeriod = 'ONCE' | 'WEEKLY' | 'MONTHLY'

export const CRITERION_LABELS: Record<QuestCriterion, string> = {
  MANUAL: 'Manual (personalul apasă +1)',
  VISITS: 'Număr de vizite (fiecare bon)',
  SPEND_RON: 'Total cheltuit (lei)',
  RECEIPT_MIN_RON: 'Bon de minim X lei',
}

export const PERIOD_LABELS: Record<QuestPeriod, string> = {
  ONCE: 'O singură dată',
  WEEKLY: 'În fiecare săptămână',
  MONTHLY: 'În fiecare lună',
}

/** Ce trebuie să facă clientul, în cuvinte. */
export function questRule(q: { criterion: QuestCriterion; target: number; minRon: number | null; period: QuestPeriod }): string {
  const when = q.period === 'WEEKLY' ? ' săptămâna asta' : q.period === 'MONTHLY' ? ' luna asta' : ''
  switch (q.criterion) {
    case 'VISITS':
      return `Vino de ${q.target} ori${when}`
    case 'SPEND_RON':
      return `Cheltuie ${q.target} lei${when}`
    case 'RECEIPT_MIN_RON':
      return q.target === 1 ? `Un bon de minim ${q.minRon} lei${when}` : `${q.target} bonuri de minim ${q.minRon} lei${when}`
    default:
      return q.target === 1 ? `Confirmat la casă${when}` : `De ${q.target} ori, confirmat la casă${when}`
  }
}

export interface Quest {
  id: string
  title: string
  description: string | null
  target: number
  progress: number
  completed: boolean
  xpReward: number
  coinReward: number
  criterion: QuestCriterion
  period: QuestPeriod
  minRon: number | null
}

export interface QuestAdmin {
  id: string
  title: string
  description: string | null
  target: number
  xpReward: number
  coinReward: number
  criterion: QuestCriterion
  period: QuestPeriod
  minRon: number | null
  active: boolean
}

export interface Reward {
  id: string
  name: string
  description: string | null
  cost: number
  active: boolean
}

export interface Redemption {
  id: string
  code: string
  rewardName: string
  cost: number
  status: 'ISSUED' | 'USED'
  createdAt: string
  usedAt: string | null
}

export interface LeaderboardEntry {
  rank: number
  userId: string
  displayName: string
  xp: number
  me: boolean
}

export interface Location {
  id: string
  name: string
  address: string | null
  createdAt: string
}

const API_URL = import.meta.env.VITE_API_URL ?? ''
// Aplicația clienților ține o sesiune separată, ca patronul și un client să poată fi deschiși
// în două taburi din același browser (util la test).
const SESSION_KEY = new URLSearchParams(window.location.search).has('app') ? 'phygitalhub.app-session' : 'phygitalhub.session'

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
  409: 'Conflict: acțiunea nu se poate face acum',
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
  /** Cont nou de client la firma curentă (din aplicația clienților). */
  register: async (body: { email: string; password: string; displayName?: string }) => {
    const s = await request<Session>('/api/register', { method: 'POST', body: JSON.stringify(body) })
    session.set(s)
    return s
  },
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

const post = (body?: unknown): RequestInit => ({ method: 'POST', body: body === undefined ? undefined : JSON.stringify(body) })
const patch = (body: unknown): RequestInit => ({ method: 'PATCH', body: JSON.stringify(body) })
const enc = encodeURIComponent

/** Aplicația clienților. */
export const appApi = {
  me: () => request<MemberProfile>('/api/app/me'),
  join: () => request<MemberProfile>('/api/app/join', post()),
  quests: () => request<Quest[]>('/api/gamification/quests'),
  leaderboard: () => request<{ top: LeaderboardEntry[]; me: LeaderboardEntry | null }>('/api/gamification/leaderboard'),
  rewards: () => request<Reward[]>('/api/loyalty/rewards'),
  redeem: (id: string) => request<Redemption>(`/api/loyalty/rewards/${id}/redeem`, post()),
  myRedemptions: () => request<Redemption[]>('/api/loyalty/my/redemptions'),
}

/** Dashboard-ul firmei: configurare (patron) și casa (patron + personal). */
export const adminApi = {
  quests: () => request<QuestAdmin[]>('/api/gamification/admin/quests'),
  createQuest: (body: {
    title: string
    description?: string
    target: number
    xpReward: number
    coinReward: number
    criterion: QuestCriterion
    period: QuestPeriod
    minRon?: number
  }) =>
    request<QuestAdmin>('/api/gamification/admin/quests', post(body)),
  setQuestActive: (id: string, active: boolean) => request<QuestAdmin>(`/api/gamification/admin/quests/${id}`, patch({ active })),
  rewards: () => request<Reward[]>('/api/loyalty/admin/rewards'),
  createReward: (body: { name: string; description?: string; cost: number }) =>
    request<Reward>('/api/loyalty/admin/rewards', post(body)),
  setRewardActive: (id: string, active: boolean) => request<Reward>(`/api/loyalty/admin/rewards/${id}`, patch({ active })),
  customers: () => request<MemberProfile[]>('/api/members'),
}

export const staffApi = {
  member: (code: string) => request<{ member: MemberProfile; quests: Quest[] }>(`/api/staff/members/${enc(code)}`),
  receipt: (code: string, ron: number) =>
    request<{ coinsAwarded: number; xpAwarded: number; completedQuests: Quest[]; member: MemberProfile }>(`/api/staff/members/${enc(code)}/receipt`, post({ ron })),
  bonus: (code: string, coins: number, reason: string) =>
    request<MemberProfile>(`/api/staff/members/${enc(code)}/bonus`, post({ coins, reason })),
  advanceQuest: (code: string, questId: string) =>
    request<{ quest: Quest; justCompleted: boolean }>(`/api/staff/members/${enc(code)}/quests/${questId}/progress`, post()),
  redemption: (code: string) => request<{ redemption: Redemption; customer: string }>(`/api/staff/redemptions/${enc(code)}`),
  useRedemption: (code: string) =>
    request<{ redemption: Redemption; customer: string }>(`/api/staff/redemptions/${enc(code)}/use`, post()),
}
