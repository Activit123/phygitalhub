#!/usr/bin/env node
/**
 * Creează firme de test pe un PhygitalHub local, cu date realiste: clienți, quest-uri, premii, bonuri,
 * un casier, o cerere de upgrade și o firmă suspendată. Doar pentru demo/local, nu pentru producție.
 *
 *   node scripts/seed-demo.mjs [API_URL] [ADMIN_EMAIL] [ADMIN_PASSWORD]
 *   ex. node scripts/seed-demo.mjs http://localhost:8080 admin@demo.local 'parola'
 *
 * Toate conturile create au parola Demo-2026! . Rularea a doua oară sare peste firmele existente.
 */
const API = process.argv[2] ?? 'http://localhost:8080'
const ADMIN = process.argv[3] ?? process.env.PHYGITALHUB_ADMIN_EMAIL
const ADMIN_PW = process.argv[4] ?? process.env.PHYGITALHUB_ADMIN_PASSWORD
const PW = 'Demo-2026!'
if (!ADMIN || !ADMIN_PW) {
  console.error('Dă emailul și parola adminului de platformă: node scripts/seed-demo.mjs URL EMAIL PAROLA')
  process.exit(1)
}

async function call(path, { token, tenant, method = 'GET', body } = {}) {
  const headers = { 'Content-Type': 'application/json' }
  if (token) headers.Authorization = `Bearer ${token}`
  if (tenant) headers['X-Tenant'] = tenant
  const res = await fetch(API + path, { method, headers, body: body ? JSON.stringify(body) : undefined })
  const text = await res.text()
  if (!res.ok) throw Object.assign(new Error(`${method} ${path} → ${res.status} ${text}`), { status: res.status })
  return text ? JSON.parse(text) : null
}
const login = async (email, password) => (await call('/api/auth/login', { method: 'POST', body: { email, password } })).token
const rnd = (a, b) => a + Math.floor(Math.random() * (b - a + 1))

const FIRMS = [
  {
    slug: 'board-cafe-iasi', name: 'Board Game Café Iași', plan: 'PRO', colors: ['#7c3aed', '#f97316'], coinsPerRon: 1,
    quests: [
      { title: 'Vino de 3 ori săptămâna asta', target: 3, xpReward: 60, coinReward: 30, criterion: 'VISITS', period: 'WEEKLY' },
      { title: 'Explorator: joacă 5 jocuri noi', description: 'Arată personalului jocul ales', target: 5, xpReward: 150, coinReward: 50 },
      { title: 'Seară mare', description: 'Un bon de peste 200 lei', target: 1, xpReward: 80, coinReward: 20, criterion: 'RECEIPT_MIN_RON', minRon: 200 },
    ],
    rewards: [['Limonadă gratuită', 60], ['Desert la alegere', 120], ['O oră de joc gratis', 250], ['Tricou Board Café', 600]],
    customers: ['Ana', 'Bogdan', 'Carmen', 'Dan', 'Elena', 'Florin', 'Gabriela', 'Horia', 'Ioana', 'Luca', 'Maria', 'Radu'],
    locations: [['Centru', 'Str. Lăpușneanu 12, Iași'], ['Palas', 'Palas Mall, Iași']],
    staff: 'Andrei',
  },
  {
    slug: 'escape-x', name: 'Escape X București', plan: 'ENTERPRISE', colors: ['#111827', '#ef4444'], coinsPerRon: 2,
    quests: [
      { title: 'Toate camerele', description: 'Termină toate cele 4 camere', target: 4, xpReward: 300, coinReward: 200 },
      { title: 'Cheltuie 500 lei luna asta', target: 500, xpReward: 120, coinReward: 50, criterion: 'SPEND_RON', period: 'MONTHLY' },
    ],
    rewards: [['Indiciu gratuit', 80], ['Fotografie de echipă printată', 150], ['10% reducere la următoarea cameră', 400]],
    customers: ['Alex', 'Bianca', 'Cosmin', 'Diana', 'Eduard', 'Irina', 'Mihnea'],
    locations: [['Floreasca', 'Calea Floreasca 100, București']],
    pendingRequest: null,
  },
  {
    slug: 'cafea-buna', name: 'Cafea Bună', plan: 'STARTER', colors: ['#92400e', '#16a34a'], coinsPerRon: 1,
    quests: [
      { title: 'A 5-a cafea', target: 5, xpReward: 40, coinReward: 25, criterion: 'VISITS' },
      { title: 'Prima vizită', target: 1, xpReward: 20, coinReward: 10, criterion: 'VISITS' },
    ],
    rewards: [['Espresso gratuit', 40], ['Cappuccino mare', 70], ['Croissant', 50]],
    customers: ['Teodora', 'Vlad', 'Sorin', 'Oana', 'Paul'],
    locations: [['Cafea Bună', 'Bd. Eroilor 5, Cluj-Napoca']],
    pendingRequest: { plan: 'PRO', modules: ['LOYALTY', 'GAMIFICATION', 'MENU_ORDERS'], note: 'Vrem comenzi din aplicație și a doua cafenea' },
  },
  {
    slug: 'vr-arena', name: 'VR Arena Timișoara', plan: 'PRO', colors: ['#0ea5e9', '#a855f7'], coinsPerRon: 1,
    quests: [
      { title: 'Jucător de weekend', description: 'Vino 2 sâmbete', target: 2, xpReward: 100, coinReward: 40 },
      { title: 'Cheltuie 300 lei', target: 300, xpReward: 90, coinReward: 30, criterion: 'SPEND_RON' },
    ],
    rewards: [['15 minute VR gratuit', 100], ['Băutură energizantă', 45]],
    customers: ['Cristi', 'Denisa', 'Matei', 'Sara'],
    locations: [['Iulius Town', 'Iulius Town, Timișoara']],
  },
  {
    slug: 'pizza-zar', name: 'Pizzeria Zar (suspendată)', plan: 'STARTER', colors: ['#b91c1c', '#facc15'], coinsPerRon: 1,
    quests: [{ title: 'A 10-a pizza', target: 10, xpReward: 100, coinReward: 100, criterion: 'VISITS' }],
    rewards: [['Pizza mică gratuită', 300]],
    customers: ['George', 'Lavinia'],
    locations: [['Pizzeria Zar', 'Str. Mare 1, Brașov']],
    suspend: true,
  },
]

const admin = await login(ADMIN, ADMIN_PW)
const existing = new Set((await call('/api/platform/tenants', { token: admin })).map((t) => t.slug))
const summary = []

for (const f of FIRMS) {
  if (existing.has(f.slug)) {
    console.log(`• ${f.name}: există deja, sar peste`)
    continue
  }
  const ownerEmail = `patron@${f.slug}.demo`
  const tenant = await call('/api/platform/tenants', {
    token: admin, method: 'POST',
    body: {
      slug: f.slug, name: f.name, plan: f.plan,
      branding: { appName: f.name.replace(' (suspendată)', ''), primaryColor: f.colors[0], secondaryColor: f.colors[1] },
      modules: ['LOYALTY', 'GAMIFICATION'],
      owner: { email: ownerEmail, password: PW, displayName: 'Patron ' + f.name.split(' ')[0] },
    },
  })
  const owner = await login(ownerEmail, PW)
  const as = (path, body, method = 'POST') => call(path, { token: owner, tenant: f.slug, method, body })

  await as('/api/tenant/appearance', { appName: f.name.replace(' (suspendată)', ''), primaryColor: f.colors[0], secondaryColor: f.colors[1], coinsPerRon: f.coinsPerRon }, 'PATCH')
  for (const [name, address] of f.locations) await as('/api/locations', { name, address }).catch(() => {})
  for (const q of f.quests) await as('/api/gamification/admin/quests', q)
  for (const [name, cost] of f.rewards) await as('/api/loyalty/admin/rewards', { name, cost })
  const rewards = await as('/api/loyalty/admin/rewards', undefined, 'GET')
  const quests = await as('/api/gamification/admin/quests', undefined, 'GET')
  if (f.staff) await as('/api/tenant/staff', { email: `casier@${f.slug}.demo`, password: PW, displayName: f.staff, role: 'STAFF' })

  for (const name of f.customers) {
    const email = `${name.toLowerCase()}@${f.slug}.demo`
    const { token } = await call('/api/register', { tenant: f.slug, method: 'POST', body: { email, password: PW, displayName: name } })
    const me = await call('/api/app/me', { token, tenant: f.slug })
    for (let i = 0, n = rnd(1, 6); i < n; i++) await as(`/api/staff/members/${me.memberCode}/receipt`, { ron: rnd(15, 160) })
    for (const q of quests.filter((q) => q.criterion === 'MANUAL')) {
      for (let i = 0, n = rnd(0, q.target); i < n; i++) await as(`/api/staff/members/${me.memberCode}/quests/${q.id}/progress`).catch(() => {})
    }
    // unii clienți iau un premiu; unele premii sunt deja date la casă
    const cheap = rewards.filter((r) => r.active).sort((a, b) => a.cost - b.cost)[0]
    const mine = await call('/api/app/me', { token, tenant: f.slug })
    if (cheap && mine.coins >= cheap.cost && Math.random() < 0.6) {
      const red = await call(`/api/loyalty/rewards/${cheap.id}/redeem`, { token, tenant: f.slug, method: 'POST' })
      if (Math.random() < 0.5) await as(`/api/staff/redemptions/${red.code}/use`)
    }
  }
  if (f.pendingRequest) await as('/api/tenant/plan-requests', f.pendingRequest)
  if (f.suspend) await call(`/api/platform/tenants/${tenant.id}`, { token: admin, method: 'PATCH', body: { status: 'SUSPENDED' } })
  summary.push(f)
  console.log(`✓ ${f.name}: ${f.customers.length} clienți, ${f.quests.length} quest-uri, ${f.rewards.length} premii`)
}

console.log('\nConturi (parola pentru toate: ' + PW + ')')
for (const f of FIRMS) {
  console.log(`\n${f.name}  [${f.plan}]`)
  console.log(`  dashboard:  ?tenant=${f.slug}   patron@${f.slug}.demo${f.staff ? `   casier@${f.slug}.demo` : ''}`)
  console.log(`  aplicație:  ?app&tenant=${f.slug}   ${f.customers[0].toLowerCase()}@${f.slug}.demo`)
}
