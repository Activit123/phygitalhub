import { useCallback, useEffect, useState, type FormEvent } from 'react'
import {
  adminApi,
  CRITERION_LABELS,
  PERIOD_LABELS,
  questRule,
  staffApi,
  type MemberProfile,
  type Quest,
  type QuestAdmin,
  type QuestCriterion,
  type QuestPeriod,
  type Redemption,
  type Reward,
} from './api'

/** Casa: personalul caută clientul după codul de membru și îi dă monede, XP și progres la quest-uri. */
export function CasaPanel({ loyalty, gamification }: { loyalty: boolean; gamification: boolean }) {
  const [code, setCode] = useState('')
  const [member, setMember] = useState<MemberProfile | null>(null)
  const [quests, setQuests] = useState<Quest[]>([])
  const [ron, setRon] = useState('')
  const [bonus, setBonus] = useState('')
  const [reason, setReason] = useState('')
  const [voucher, setVoucher] = useState('')
  const [found, setFound] = useState<{ redemption: Redemption; customer: string } | null>(null)
  const [msg, setMsg] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)

  async function run<T>(fn: () => Promise<T>, ok?: (r: T) => string | null) {
    setError(null)
    setMsg(null)
    try {
      const r = await fn()
      if (ok) setMsg(ok(r))
      return r
    } catch (e) {
      setError((e as Error).message)
    }
  }

  async function find(e?: FormEvent) {
    e?.preventDefault()
    if (!code.trim()) return
    const r = await run(() => staffApi.member(code.trim()))
    if (r) {
      setMember(r.member)
      setQuests(r.quests)
    } else {
      setMember(null)
    }
  }

  async function receipt(e: FormEvent) {
    e.preventDefault()
    if (!member) return
    const r = await run(
      () => staffApi.receipt(member.memberCode, Number(ron)),
      (r) =>
        `Bon înregistrat: +${r.coinsAwarded} monede${r.xpAwarded ? `, +${r.xpAwarded} XP` : ''}` +
        (r.completedQuests.length ? `. Quest terminat: ${r.completedQuests.map((q) => `„${q.title}”`).join(', ')}!` : ''),
    )
    if (r) {
      setMember(r.member)
      setRon('')
      const fresh = await staffApi.member(member.memberCode).catch(() => null)
      if (fresh) setQuests(fresh.quests)
    }
  }

  async function giveBonus(e: FormEvent) {
    e.preventDefault()
    if (!member) return
    const r = await run(() => staffApi.bonus(member.memberCode, Number(bonus), reason.trim()), () => `Bonus de ${bonus} monede acordat`)
    if (r) {
      setMember(r)
      setBonus('')
      setReason('')
    }
  }

  async function advance(q: Quest) {
    if (!member) return
    const r = await run(
      () => staffApi.advanceQuest(member.memberCode, q.id),
      (r) => (r.justCompleted ? `Quest terminat: „${q.title}”! Clientul primește premiul.` : `Progres la „${q.title}”: ${r.quest.progress}/${r.quest.target}`),
    )
    if (r) {
      // reîncărcăm clientul (XP și monede noi) fără să ștergem mesajul de mai sus
      const fresh = await staffApi.member(member.memberCode).catch(() => null)
      if (fresh) {
        setMember(fresh.member)
        setQuests(fresh.quests)
      }
    }
  }

  async function lookupVoucher(e: FormEvent) {
    e.preventDefault()
    if (!voucher.trim()) return
    setFound((await run(() => staffApi.redemption(voucher.trim()))) ?? null)
  }

  async function useVoucher() {
    if (!found) return
    const r = await run(() => staffApi.useRedemption(found.redemption.code), (r) => `Premiul „${r.redemption.rewardName}” a fost dat lui ${r.customer}`)
    if (r) setFound(r)
  }

  return (
    <section>
      <h1 className="page-title">Casa</h1>
      <p className="muted small">Clientul îți arată codul de membru din aplicație (sub codul QR).</p>
      <form onSubmit={find} className="form">
        <input placeholder="Cod de membru, ex. K7M2QX9A" value={code} onChange={(e) => setCode(e.target.value.toUpperCase())} />
        <button type="submit">Caută clientul</button>
      </form>
      {msg && <p className="success">{msg}</p>}
      {error && <p className="error">{error}</p>}

      {member && (
        <div className="panel">
          <div className="row">
            <strong>{member.displayName}</strong>
            <span className="muted small">{member.email}</span>
          </div>
          <p className="small">
            {loyalty && <>🪙 {member.coins} monede · </>}
            {gamification && <>Nivel {member.level.level} · {member.level.xp} XP</>}
          </p>
          {loyalty && (
            <form onSubmit={receipt} className="form">
              <input type="number" min={1} placeholder="Valoare bon (lei)" value={ron} onChange={(e) => setRon(e.target.value)} />
              <button type="submit" disabled={!ron}>Înregistrează bonul</button>
            </form>
          )}
          {loyalty && (
            <form onSubmit={giveBonus} className="form">
              <input type="number" min={1} placeholder="Monede bonus" value={bonus} onChange={(e) => setBonus(e.target.value)} />
              <input placeholder="Motiv (ex. zi de naștere)" value={reason} onChange={(e) => setReason(e.target.value)} />
              <button type="submit" disabled={!bonus || !reason.trim()}>Dă bonus</button>
            </form>
          )}
          {gamification && quests.length > 0 && (
            <ul className="list">
              {quests.map((q) => (
                <li key={q.id} className="row">
                  <span>
                    {q.completed ? '✓ ' : ''}{q.title} <span className="muted small">{q.progress}/{q.target} · {questRule(q)}</span>
                  </span>
                  {!q.completed && q.criterion === 'MANUAL' && <button className="link" onClick={() => advance(q)}>+1 progres</button>}
                  {!q.completed && q.criterion !== 'MANUAL' && <span className="muted small">automat, din bon</span>}
                </li>
              ))}
            </ul>
          )}
        </div>
      )}

      {loyalty && (
        <>
          <h3>Validează un premiu</h3>
          <form onSubmit={lookupVoucher} className="form">
            <input placeholder="Codul premiului, ex. 4HT7QA" value={voucher} onChange={(e) => setVoucher(e.target.value.toUpperCase())} />
            <button type="submit">Verifică</button>
          </form>
          {found && (
            <div className="panel row">
              <span>
                <strong>{found.redemption.rewardName}</strong> pentru {found.customer}
                <span className="muted small"> · {found.redemption.status === 'USED' ? 'deja folosit' : 'valabil'}</span>
              </span>
              {found.redemption.status === 'ISSUED' && <button className="link" onClick={useVoucher}>Dă premiul</button>}
            </div>
          )}
        </>
      )}
    </section>
  )
}

export function QuestsPanel({ loyalty }: { loyalty: boolean }) {
  const [items, setItems] = useState<QuestAdmin[]>([])
  const empty = { title: '', description: '', target: '1', xpReward: '50', coinReward: '0', criterion: 'MANUAL' as QuestCriterion, period: 'ONCE' as QuestPeriod, minRon: '50' }
  const [form, setForm] = useState(empty)
  const [error, setError] = useState<string | null>(null)
  const load = useCallback(() => adminApi.quests().then(setItems).catch((e: Error) => setError(e.message)), [])
  useEffect(() => {
    load()
  }, [load])

  async function create(e: FormEvent) {
    e.preventDefault()
    setError(null)
    try {
      await adminApi.createQuest({
        title: form.title.trim(),
        description: form.description.trim() || undefined,
        target: Number(form.target),
        xpReward: Number(form.xpReward),
        coinReward: Number(form.coinReward),
        criterion: form.criterion,
        period: form.period,
        minRon: form.criterion === 'RECEIPT_MIN_RON' ? Number(form.minRon) : undefined,
      })
      setForm(empty)
      load()
    } catch (err) {
      setError((err as Error).message)
    }
  }

  async function toggle(q: QuestAdmin) {
    await adminApi.setQuestActive(q.id, !q.active).catch((e: Error) => setError(e.message))
    load()
  }

  return (
    <section>
      <h1 className="page-title">Quest-uri</h1>
      <p className="muted small">Provocări pe care clienții le termină în timp. Personalul adaugă progresul de la casă.</p>
      <ul className="list">
        {items.map((q) => (
          <li key={q.id} className={`row ${q.active ? '' : 'inactive'}`}>
            <span>
              <strong>{q.title}</strong>
              <span className="muted small"> · {questRule(q)} · +{q.xpReward} XP{q.coinReward ? ` · +${q.coinReward} monede` : ''}</span>
            </span>
            <button className="link" onClick={() => toggle(q)}>{q.active ? 'Oprește' : 'Pornește'}</button>
          </li>
        ))}
        {items.length === 0 && <li className="muted">Niciun quest încă</li>}
      </ul>
      <form onSubmit={create} className="tenant-form">
        <label>Titlu<input required value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} placeholder="ex. Explorator: joacă 3 jocuri noi" /></label>
        <label>Descriere<input value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} /></label>
        <div className="colors">
          <label>
            Cum se rezolvă
            <select value={form.criterion} onChange={(e) => setForm({ ...form, criterion: e.target.value as QuestCriterion })}>
              {(Object.keys(CRITERION_LABELS) as QuestCriterion[])
                .filter((c) => loyalty || c === 'MANUAL')
                .map((c) => <option key={c} value={c}>{CRITERION_LABELS[c]}</option>)}
            </select>
          </label>
          <label>
            Se repetă
            <select value={form.period} onChange={(e) => setForm({ ...form, period: e.target.value as QuestPeriod })}>
              {(Object.keys(PERIOD_LABELS) as QuestPeriod[]).map((p) => <option key={p} value={p}>{PERIOD_LABELS[p]}</option>)}
            </select>
          </label>
          {form.criterion === 'RECEIPT_MIN_RON' && (
            <label>Bon minim (lei)<input type="number" min={1} required value={form.minRon} onChange={(e) => setForm({ ...form, minRon: e.target.value })} /></label>
          )}
        </div>
        {!loyalty && <p className="muted small">Criteriile automate folosesc bonurile de la casă și apar când firma are modulul Loialitate.</p>}
        <div className="colors">
          <label>{form.criterion === 'SPEND_RON' ? 'Total lei' : form.criterion === 'VISITS' ? 'Număr de vizite' : 'De câte ori'}<input type="number" min={1} required value={form.target} onChange={(e) => setForm({ ...form, target: e.target.value })} /></label>
          <label>XP la final<input type="number" min={0} required value={form.xpReward} onChange={(e) => setForm({ ...form, xpReward: e.target.value })} /></label>
          <label>Monede la final<input type="number" min={0} required value={form.coinReward} onChange={(e) => setForm({ ...form, coinReward: e.target.value })} /></label>
        </div>
        {error && <p className="error">{error}</p>}
        <p className="muted small">Clientul va vedea: „{questRule({ criterion: form.criterion, target: Number(form.target) || 1, minRon: Number(form.minRon) || null, period: form.period })}”</p>
        <button type="submit">Adaugă quest</button>
      </form>
    </section>
  )
}

export function RewardsPanel() {
  const [items, setItems] = useState<Reward[]>([])
  const [form, setForm] = useState({ name: '', description: '', cost: '100' })
  const [error, setError] = useState<string | null>(null)
  const load = useCallback(() => adminApi.rewards().then(setItems).catch((e: Error) => setError(e.message)), [])
  useEffect(() => {
    load()
  }, [load])

  async function create(e: FormEvent) {
    e.preventDefault()
    setError(null)
    try {
      await adminApi.createReward({ name: form.name.trim(), description: form.description.trim() || undefined, cost: Number(form.cost) })
      setForm({ name: '', description: '', cost: '100' })
      load()
    } catch (err) {
      setError((err as Error).message)
    }
  }

  async function toggle(r: Reward) {
    await adminApi.setRewardActive(r.id, !r.active).catch((e: Error) => setError(e.message))
    load()
  }

  return (
    <section>
      <h1 className="page-title">Recompense</h1>
      <p className="muted small">Ce pot lua clienții pe monede. Clientul primește un cod pe care îl validezi la casă.</p>
      <ul className="list">
        {items.map((r) => (
          <li key={r.id} className={`row ${r.active ? '' : 'inactive'}`}>
            <span><strong>{r.name}</strong><span className="muted small"> · {r.cost} monede</span></span>
            <button className="link" onClick={() => toggle(r)}>{r.active ? 'Ascunde' : 'Arată'}</button>
          </li>
        ))}
        {items.length === 0 && <li className="muted">Nicio recompensă încă</li>}
      </ul>
      <form onSubmit={create} className="tenant-form">
        <label>Nume<input required value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} placeholder="ex. Limonadă gratuită" /></label>
        <label>Descriere<input value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} /></label>
        <label>Cost în monede<input type="number" min={1} required value={form.cost} onChange={(e) => setForm({ ...form, cost: e.target.value })} /></label>
        {error && <p className="error">{error}</p>}
        <button type="submit">Adaugă recompensă</button>
      </form>
    </section>
  )
}

export function CustomersPanel({ loyalty, gamification }: { loyalty: boolean; gamification: boolean }) {
  const [items, setItems] = useState<MemberProfile[] | null>(null)
  const [error, setError] = useState<string | null>(null)
  useEffect(() => {
    adminApi.customers().then(setItems).catch((e: Error) => setError(e.message))
  }, [])
  return (
    <section>
      <h1 className="page-title">Clienți</h1>
      {error && <p className="error">{error}</p>}
      <table className="table">
        <thead>
          <tr>
            <th>Nume</th>
            <th>Cod</th>
            {gamification && <th>Nivel</th>}
            {gamification && <th>XP</th>}
            {loyalty && <th>Monede</th>}
          </tr>
        </thead>
        <tbody>
          {items?.map((m) => (
            <tr key={m.userId}>
              <td>{m.displayName}<div className="muted small">{m.email}</div></td>
              <td className="code small">{m.memberCode}</td>
              {gamification && <td>{m.level.level}</td>}
              {gamification && <td>{m.level.xp}</td>}
              {loyalty && <td>{m.coins}</td>}
            </tr>
          ))}
        </tbody>
      </table>
      {items?.length === 0 && <p className="muted">Niciun client încă. Trimite-le linkul aplicației.</p>}
    </section>
  )
}
