import { ArrowDownUp, CalendarRange, Plus, Search } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { TransactionFormModal } from '../components/FinanceForms'
import { TransactionDetailModal } from '../components/TransactionDetailModal'
import { TransactionList } from '../components/TransactionList'
import { Empty, ErrorNotice, Loading, PageHeader } from '../components/UI'
import { useWorkspace } from '../hooks/useWorkspace'
import { api, queryString } from '../lib/api'

const isoDate = (value) => {
  const date = new Date(value)
  date.setMinutes(date.getMinutes() - date.getTimezoneOffset())
  return date.toISOString().slice(0, 10)
}

const periodRange = (period) => {
  const today = new Date()
  const to = isoDate(today)
  const from = new Date(today)
  if (period === 'month') from.setMonth(from.getMonth() - 1)
  if (period === 'three-months') from.setMonth(from.getMonth() - 3)
  if (period === 'six-months') from.setMonth(from.getMonth() - 6)
  if (period === 'current-month') from.setDate(1)
  if (period === 'all') return { from: '', to: '' }
  return { from: isoDate(from), to }
}

export function TransactionsPage() {
  const { currentSpace } = useWorkspace()
  const [searchParams] = useSearchParams()
  const initialSearch = searchParams.get('search') || ''
  const defaultRange = periodRange('month')
  const [transactions, setTransactions] = useState([])
  const [accounts, setAccounts] = useState([])
  const [categories, setCategories] = useState([])
  const [filters, setFilters] = useState({ search: initialSearch, type: '', categoryId: '', period: 'month', ...defaultRange })
  const [applied, setApplied] = useState(filters)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [modalOpen, setModalOpen] = useState(false)
  const [initialType, setInitialType] = useState('EXPENSE')
  const [selectedTransaction, setSelectedTransaction] = useState(null)

  const load = async () => {
    if (!currentSpace) return
    setLoading(true)
    setError('')
    try {
      const [items, accountData, categoryData] = await Promise.all([
        api(`/spaces/${currentSpace.id}/transactions${queryString({ search: applied.search, type: applied.type, categoryId: applied.categoryId, from: applied.from, to: applied.to, direction: 'desc' })}`),
        api(`/spaces/${currentSpace.id}/accounts`),
        api(`/spaces/${currentSpace.id}/categories`),
      ])
      setTransactions(items)
      setAccounts(accountData)
      setCategories(categoryData)
    } catch (requestError) { setError(requestError.message) } finally { setLoading(false) }
  }

  useEffect(() => { load() }, [currentSpace?.id, applied])

  const openAdd = (type = 'EXPENSE') => { setInitialType(type); setModalOpen(true) }
  const changePeriod = (period) => {
    const range = period === 'custom' ? { from: filters.from, to: filters.to } : periodRange(period)
    const next = { ...filters, period, ...range }
    setFilters(next)
    if (period !== 'custom') setApplied(next)
  }
  const remove = async (item) => {
    if (!window.confirm(`Удалить операцию «${item.description}» и пересчитать баланс?`)) return
    try {
      await api(`/spaces/${currentSpace.id}/transactions/${item.id}`, { method: 'DELETE' })
      if (selectedTransaction?.id === item.id) setSelectedTransaction(null)
      load()
    }
    catch (requestError) { setError(requestError.message) }
  }

  return (
    <div className="page">
      <PageHeader eyebrow="Журнал движения" title="Операции"
        actions={<><button className="secondary-button" onClick={() => openAdd('TRANSFER')}><ArrowDownUp size={17} /> Перевод</button>
          <button className="primary-button" onClick={() => openAdd('EXPENSE')}><Plus size={17} /> Добавить</button></>} />
      <ErrorNotice message={error} />

      <section className="filter-bar">
        <form className="search-field" onSubmit={(event) => { event.preventDefault(); setApplied(filters) }}>
          <Search size={17} /><input value={filters.search} onChange={(event) => setFilters({ ...filters, search: event.target.value })} placeholder="Описание, счёт или категория" />
          <button type="submit">Найти</button>
        </form>
        <select value={filters.type} onChange={(event) => { const next = { ...filters, type: event.target.value }; setFilters(next); setApplied(next) }}>
          <option value="">Все типы</option><option value="EXPENSE">Расходы</option><option value="INCOME">Доходы</option><option value="TRANSFER">Переводы</option>
        </select>
        <select value={filters.categoryId} onChange={(event) => { const next = { ...filters, categoryId: event.target.value }; setFilters(next); setApplied(next) }}>
          <option value="">Все категории</option>{categories.map((category) => <option value={category.id} key={category.id}>{category.name}</option>)}
        </select>
        <label className="period-select"><CalendarRange size={16}/><select aria-label="Период" value={filters.period} onChange={(event) => changePeriod(event.target.value)}><option value="month">Последний месяц</option><option value="current-month">Текущий месяц</option><option value="three-months">Последние 3 месяца</option><option value="six-months">Последние 6 месяцев</option><option value="all">За всё время</option><option value="custom">Свой период</option></select></label>
        {filters.period === 'custom' && <div className="custom-period"><label><span>С</span><input aria-label="Дата начала" type="date" value={filters.from} max={filters.to || undefined} onChange={(event) => setFilters({ ...filters, from: event.target.value })}/></label><label><span>По</span><input aria-label="Дата окончания" type="date" value={filters.to} min={filters.from || undefined} onChange={(event) => setFilters({ ...filters, to: event.target.value })}/></label><button type="button" className="secondary-button" onClick={() => setApplied(filters)} disabled={!filters.from || !filters.to}>Показать</button></div>}
      </section>

      <section className="panel transaction-panel">
        <header className="panel-header">
          <div><span className="eyebrow">Найдено {transactions.length}</span><h2>История операций</h2></div>
          <div className="legend"><span><i className="dot income" /> доход</span><span><i className="dot expense" /> расход</span><span><i className="dot transfer" /> перевод</span></div>
        </header>
        {loading ? <Loading /> : transactions.length
          ? <TransactionList items={transactions} currency={currentSpace?.currency} onDelete={remove} onSelect={setSelectedTransaction} />
          : <Empty title="По фильтру ничего не найдено" text="Измените условия или добавьте новую операцию." />}
      </section>

      <TransactionFormModal open={modalOpen} onClose={() => setModalOpen(false)} spaceId={currentSpace?.id}
        accounts={accounts} categories={categories} initialType={initialType} onSaved={load} />
      <TransactionDetailModal transaction={selectedTransaction} currency={currentSpace?.currency}
        onClose={() => setSelectedTransaction(null)} />
    </div>
  )
}

