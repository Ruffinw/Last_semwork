import { CalendarClock, CheckCircle2, Coins, Gauge, Plus, Repeat2, Target } from 'lucide-react'
import { useEffect, useMemo, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { Modal } from '../components/Modal'
import { Empty, ErrorNotice, Loading, PageHeader, Progress, Segmented } from '../components/UI'
import { useWorkspace } from '../hooks/useWorkspace'
import { api } from '../lib/api'
import { date, money } from '../lib/format'

const monthStart = () => new Date().toISOString().slice(0, 7) + '-01'

export function PlanningPage() {
  const { currentSpace } = useWorkspace()
  const [searchParams, setSearchParams] = useSearchParams()
  const requestedTab = searchParams.get('tab')
  const tab = ['budgets', 'goals', 'recurring'].includes(requestedTab) ? requestedTab : 'budgets'
  const [data, setData] = useState({ budgets: [], goals: [], recurring: [], accounts: [], categories: [] })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [modal, setModal] = useState(null)
  const [selected, setSelected] = useState(null)
  const [form, setForm] = useState({})

  const load = async () => {
    if (!currentSpace) return
    setLoading(true)
    try {
      const [budgets, goals, recurring, accounts, categories] = await Promise.all([
        api(`/spaces/${currentSpace.id}/budgets`), api(`/spaces/${currentSpace.id}/goals`),
        api(`/spaces/${currentSpace.id}/recurring`), api(`/spaces/${currentSpace.id}/accounts`),
        api(`/spaces/${currentSpace.id}/categories`),
      ])
      setData({ budgets, goals, recurring, accounts, categories })
    } catch (requestError) { setError(requestError.message) } finally { setLoading(false) }
  }
  useEffect(() => { load() }, [currentSpace?.id])

  const expenseCategories = useMemo(() => data.categories.filter((item) => item.type === 'EXPENSE'), [data.categories])
  const incomeCategories = useMemo(() => data.categories.filter((item) => item.type === 'INCOME'), [data.categories])
  const open = (name, item) => {
    setSelected(item || null)
    if (name === 'budget') setForm({ categoryId: item?.categoryId || expenseCategories[0]?.id || '', monthlyLimit: item?.monthlyLimit || '', monthStart: monthStart() })
    if (name === 'goal') setForm({ name: '', targetAmount: '', targetDate: '' })
    if (name === 'contribution') setForm({ accountId: data.accounts[0]?.id || '', amount: '' })
    if (name === 'recurring') setForm({ accountId: data.accounts[0]?.id || '', categoryId: expenseCategories[0]?.id || '', type: 'EXPENSE', amount: '', description: '', frequency: 'MONTHLY', nextRunDate: '' })
    setError('')
    setModal(name)
  }
  const update = (key) => (event) => setForm((value) => ({ ...value, [key]: event.target.value }))

  const submit = async (event) => {
    event.preventDefault()
    try {
      if (modal === 'budget') await api(`/spaces/${currentSpace.id}/budgets`, { method: 'PUT', body: { ...form, monthlyLimit: Number(form.monthlyLimit) } })
      if (modal === 'goal') await api(`/spaces/${currentSpace.id}/goals`, { method: 'POST', body: { ...form, targetAmount: Number(form.targetAmount) } })
      if (modal === 'contribution') await api(`/spaces/${currentSpace.id}/goals/${selected.id}/contributions`, { method: 'POST', body: { ...form, amount: Number(form.amount) } })
      if (modal === 'recurring') await api(`/spaces/${currentSpace.id}/recurring`, { method: 'POST', body: { ...form, amount: Number(form.amount) } })
      setModal(null)
      await load()
    } catch (requestError) { setError(requestError.message) }
  }

  const runRecurring = async () => {
    try {
      const result = await api(`/spaces/${currentSpace.id}/recurring/run`, { method: 'POST' })
      window.alert(`Создано операций: ${result.createdTransactions}`)
      load()
    } catch (requestError) { setError(requestError.message) }
  }

  return (
    <div className="page">
      <PageHeader eyebrow="Контроль будущего" title="Планирование"
        actions={<button className="primary-button" onClick={() => open(tab === 'budgets' ? 'budget' : tab === 'goals' ? 'goal' : 'recurring')}><Plus size={17} /> Добавить</button>} />
      <ErrorNotice message={error} />
      <Segmented value={tab} onChange={(nextTab) => setSearchParams({ tab: nextTab }, { replace: true })} options={[
        { value: 'budgets', label: 'Бюджеты' }, { value: 'goals', label: 'Цели' }, { value: 'recurring', label: 'Повторяющиеся платежи' },
      ]} />

      {loading ? <Loading /> : (
        <section className="planning-content">
          {tab === 'budgets' && (
            <div className="planning-grid">
              {data.budgets.map((budget) => (
                <article className={`plan-card ${budget.progress >= 100 ? 'over' : ''}`} key={budget.id}>
                  <header><span className="plan-icon" style={{ color: budget.color }}><Gauge /></span><button className="text-button" onClick={() => open('budget', budget)}>Изменить</button></header>
                  <h3>{budget.categoryName}</h3><p>{money(budget.spent, currentSpace.currency)} из {money(budget.monthlyLimit, currentSpace.currency)}</p>
                  <Progress value={budget.progress} color={budget.progress >= 100 ? '#b65353' : budget.color} />
                  <small>{budget.progress >= 100 ? `Превышение ${money(budget.spent - budget.monthlyLimit, currentSpace.currency)}` : `Осталось ${money(budget.monthlyLimit - budget.spent, currentSpace.currency)}`}</small>
                </article>
              ))}
              {!data.budgets.length && <Empty title="Бюджеты не настроены" text="Задайте лимиты для важных категорий." action={<button className="primary-button" onClick={() => open('budget')}>Создать бюджет</button>} />}
            </div>
          )}

          {tab === 'goals' && (
            <div className="goal-board">
              {data.goals.map((goal) => (
                <article className="goal-card" key={goal.id}>
                  <header><span className={`status-chip ${goal.status.toLowerCase()}`}>{goal.status === 'ACHIEVED' ? 'Достигнута' : 'В процессе'}</span><Target size={20} /></header>
                  <h3>{goal.name}</h3><strong>{money(goal.currentAmount, currentSpace.currency)} <small>/ {money(goal.targetAmount, currentSpace.currency)}</small></strong>
                  <Progress value={goal.progress} /><p>Целевая дата — {date(goal.targetDate, { year: 'numeric' })}</p>
                  {goal.status === 'ACTIVE' && <button className="secondary-button wide" onClick={() => open('contribution', goal)}><Coins size={17} /> Пополнить цель</button>}
                </article>
              ))}
              {!data.goals.length && <Empty title="Накопительных целей нет" text="Сформулируйте сумму и дату — Finwise покажет прогресс." />}
            </div>
          )}

          {tab === 'recurring' && (
            <div className="panel">
              <header className="panel-header"><div><span className="eyebrow">Доходы и расходы по расписанию</span><h2>Повторяющиеся операции</h2><p className="panel-description">Зарплата, аренда, подписки и другие платежи, которые Finwise учитывает в прогнозе и может провести в назначенную дату.</p></div><button className="secondary-button" onClick={runRecurring}><Repeat2 size={17} /> Провести по расписанию</button></header>
              <div className="recurring-list">
                {data.recurring.map((item) => (
                  <article key={item.id}><span className={`transaction-icon ${item.type === 'INCOME' ? 'income' : 'expense'}`}><CalendarClock size={18} /></span>
                    <div><strong>{item.description}</strong><small>{item.accountName} · {item.categoryName}</small></div>
                    <span>{item.frequency === 'MONTHLY' ? 'ежемесячно' : 'еженедельно'}</span>
                    <div><strong className={item.type === 'INCOME' ? 'positive' : ''}>{item.type === 'INCOME' ? '+' : '−'}{money(item.amount, currentSpace.currency)}</strong><small>следующее выполнение: {date(item.nextRunDate)}</small></div>
                  </article>
                ))}
                {!data.recurring.length && <Empty title="Повторяющихся операций пока нет" text="Добавьте зарплату, аренду или подписку и укажите дату следующего выполнения." />}
              </div>
            </div>
          )}
        </section>
      )}

      <Modal open={Boolean(modal)} onClose={() => setModal(null)} title={modal === 'budget' ? 'Лимит категории' : modal === 'goal' ? 'Новая цель' : modal === 'contribution' ? `Пополнение — ${selected?.name}` : 'Повторяющаяся операция'} eyebrow="Планирование">
        <form className="modal-body stack-form" onSubmit={submit}>
          <ErrorNotice message={error} />
          {modal === 'budget' && <><label><span>Категория</span><select value={form.categoryId || ''} onChange={update('categoryId')}>{expenseCategories.map((item) => <option value={item.id} key={item.id}>{item.name}</option>)}</select></label><label><span>Лимит на месяц</span><input type="number" min="1" step="0.01" value={form.monthlyLimit || ''} onChange={update('monthlyLimit')} required /></label></>}
          {modal === 'goal' && <><label><span>Название цели</span><input value={form.name || ''} onChange={update('name')} required placeholder="Финансовая подушка" /></label><div className="form-grid two"><label><span>Целевая сумма</span><input type="number" min="1" step="0.01" value={form.targetAmount || ''} onChange={update('targetAmount')} required /></label><label><span>Целевая дата</span><input type="date" value={form.targetDate || ''} onChange={update('targetDate')} required /></label></div></>}
          {modal === 'contribution' && <><label><span>Списать со счёта</span><select value={form.accountId || ''} onChange={update('accountId')}>{data.accounts.map((item) => <option value={item.id} key={item.id}>{item.name} · {money(item.balance, item.currency)}</option>)}</select></label><label><span>Сумма пополнения</span><input type="number" min="0.01" step="0.01" value={form.amount || ''} onChange={update('amount')} required /></label></>}
          {modal === 'recurring' && <><div className="form-grid two"><label><span>Тип</span><select value={form.type || 'EXPENSE'} onChange={(event) => { const type = event.target.value; setForm({ ...form, type, categoryId: (type === 'INCOME' ? incomeCategories : expenseCategories)[0]?.id || '' }) }}><option value="EXPENSE">Расход</option><option value="INCOME">Доход</option></select></label><label><span>Счёт</span><select value={form.accountId || ''} onChange={update('accountId')}>{data.accounts.map((item) => <option value={item.id} key={item.id}>{item.name}</option>)}</select></label></div><label><span>Категория</span><select value={form.categoryId || ''} onChange={update('categoryId')}>{(form.type === 'INCOME' ? incomeCategories : expenseCategories).map((item) => <option value={item.id} key={item.id}>{item.name}</option>)}</select></label><label><span>Описание</span><input value={form.description || ''} onChange={update('description')} required placeholder="Абонемент или зарплата" /></label><div className="form-grid two"><label><span>Сумма</span><input type="number" min="0.01" step="0.01" value={form.amount || ''} onChange={update('amount')} required /></label><label><span>Периодичность</span><select value={form.frequency || 'MONTHLY'} onChange={update('frequency')}><option value="MONTHLY">Ежемесячно</option><option value="WEEKLY">Еженедельно</option></select></label></div><label><span>Дата следующего выполнения</span><input type="date" value={form.nextRunDate || ''} onChange={update('nextRunDate')} required /></label></>}
          <footer className="modal-actions"><button type="button" className="secondary-button" onClick={() => setModal(null)}>Отмена</button><button className="primary-button"><CheckCircle2 size={17} /> Сохранить</button></footer>
        </form>
      </Modal>
    </div>
  )
}

