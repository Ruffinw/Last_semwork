import { ArrowRight, ArrowUpRight, CircleAlert, Landmark, Plus, Sparkles, Target, TrendingDown, TrendingUp, WalletCards } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { AccountFormModal, TransactionFormModal } from '../components/FinanceForms'
import { TransactionDetailModal } from '../components/TransactionDetailModal'
import { TransactionList } from '../components/TransactionList'
import { Empty, ErrorNotice, Loading, PageHeader, Progress } from '../components/UI'
import { useWorkspace } from '../hooks/useWorkspace'
import { api } from '../lib/api'
import { accountType, money } from '../lib/format'

export function DashboardPage() {
  const { currentSpace } = useWorkspace()
  const [data, setData] = useState(null)
  const [categories, setCategories] = useState([])
  const [error, setError] = useState('')
  const [transactionOpen, setTransactionOpen] = useState(false)
  const [accountOpen, setAccountOpen] = useState(false)
  const [selectedTransaction, setSelectedTransaction] = useState(null)

  const load = async () => {
    if (!currentSpace) return
    setError('')
    try {
      const [dashboard, categoryData] = await Promise.all([
        api(`/spaces/${currentSpace.id}/dashboard`),
        api(`/spaces/${currentSpace.id}/categories`),
      ])
      setData(dashboard)
      setCategories(categoryData)
    } catch (requestError) { setError(requestError.message) }
  }

  useEffect(() => { setData(null); load() }, [currentSpace?.id])

  if (!currentSpace) return <div className="page"><Empty title="Нет финансового пространства" text="Создайте пространство в разделе настроек." /></div>

  return (
    <div className="page dashboard-page">
      <PageHeader eyebrow="Финансовый обзор" title={`Добрый вечер — всё по плану`}
        actions={<><button className="secondary-button" onClick={() => setAccountOpen(true)}><WalletCards size={17} /> Счёт</button>
          <button className="primary-button" onClick={() => setTransactionOpen(true)}><Plus size={17} /> Операция</button></>} />
      <ErrorNotice message={error} />
      {!data ? <Loading /> : (
        <>
          <section className="metric-grid">
            <article className="metric-card feature-metric">
              <div className="metric-heading"><span>Общий баланс</span><Landmark size={19} /></div>
              <strong>{money(data.totalBalance, currentSpace.currency)}</strong>
              <small>на {data.accounts.length} {data.accounts.length === 1 ? 'счёте' : 'счетах'}</small>
              <div className="metric-rule"><span style={{ width: '68%' }} /></div>
            </article>
            <article className="metric-card">
              <div className="metric-heading"><span>Доходы месяца</span><TrendingUp size={19} /></div>
              <strong className="positive">+{money(data.monthIncome, currentSpace.currency)}</strong>
              <small>учтённые поступления</small>
            </article>
            <article className="metric-card">
              <div className="metric-heading"><span>Расходы месяца</span><TrendingDown size={19} /></div>
              <strong>{money(data.monthExpense, currentSpace.currency)}</strong>
              <small>чистый поток {money(data.monthNet, currentSpace.currency)}</small>
            </article>
            <article className="metric-card">
              <div className="metric-heading"><span>Коэффициент сбережений</span><Target size={19} /></div>
              <strong>{Math.round(data.savingsRate)}%</strong>
              <small>{data.savingsRate >= 20 ? 'здоровый темп накоплений' : 'есть пространство для роста'}</small>
            </article>
          </section>

          <section className="dashboard-grid">
            <article className="panel panel-large">
              <header className="panel-header"><div><span className="eyebrow">Последние изменения</span><h2>Операции</h2></div><Link to="/transactions" className="text-link">Все операции <ArrowRight size={16} /></Link></header>
              {data.recentTransactions.length ? <TransactionList items={data.recentTransactions} currency={currentSpace.currency} compact onSelect={setSelectedTransaction} />
                : <Empty title="Операций ещё нет" text="Добавьте доход или расход — аналитика появится автоматически." />}
            </article>

            <aside className="panel insight-panel">
              <header className="panel-header"><div><span className="eyebrow">Умный разбор</span><h2>Что важно сейчас</h2></div><Sparkles size={20} /></header>
              <div className="insight-list">
                {data.insights.map((insight, index) => (
                  <article className={`insight-item ${insight.level}`} key={`${insight.title}-${index}`}>
                    <span>{insight.level === 'warning' ? <CircleAlert size={18} /> : <Sparkles size={18} />}</span>
                    <div><strong>{insight.title}</strong><p>{insight.text}</p></div>
                  </article>
                ))}
              </div>
              <Link to="/analytics" className="secondary-button wide">Открыть аналитику <ArrowUpRight size={16} /></Link>
            </aside>
          </section>

          <section className="dashboard-grid lower-grid">
            <article className="panel">
              <header className="panel-header"><div><span className="eyebrow">Распределение</span><h2>Счета</h2></div><button className="icon-button" onClick={() => setAccountOpen(true)}><Plus size={18} /></button></header>
              <div className="account-stack">
                {data.accounts.map((account) => (
                  <div className="account-line" key={account.id}>
                    <span className={`account-symbol ${account.type.toLowerCase()}`}><WalletCards size={17} /></span>
                    <div><strong>{account.name}</strong><small>{accountType[account.type]}</small></div>
                    <b>{money(account.balance, account.currency)}</b>
                  </div>
                ))}
              </div>
            </article>

            <article className="panel">
              <header className="panel-header"><div><span className="eyebrow">Лимиты месяца</span><h2>Бюджеты</h2></div><Link to="/planning" className="text-link">Настроить</Link></header>
              <div className="budget-stack">
                {data.budgets.length ? data.budgets.slice(0, 4).map((budget) => (
                  <Progress key={budget.id} value={budget.progress} color={budget.color}
                    label={`${budget.categoryName} · ${money(budget.spent, currentSpace.currency)} из ${money(budget.monthlyLimit, currentSpace.currency)}`} />
                )) : <Empty title="Лимиты не заданы" text="Задайте бюджет для категорий расходов." />}
              </div>
            </article>

            <article className="panel">
              <header className="panel-header"><div><span className="eyebrow">Долгосрочно</span><h2>Цели</h2></div><Link to="/planning" className="text-link">Открыть</Link></header>
              <div className="goal-stack">
                {data.goals.length ? data.goals.slice(0, 3).map((goal) => (
                  <div className="goal-line" key={goal.id}><div><strong>{goal.name}</strong><small>{money(goal.currentAmount, currentSpace.currency)} из {money(goal.targetAmount, currentSpace.currency)}</small></div><Progress value={goal.progress} /></div>
                )) : <Empty title="Целей пока нет" text="Создайте понятную накопительную цель." />}
              </div>
            </article>
          </section>
        </>
      )}

      <TransactionFormModal open={transactionOpen} onClose={() => setTransactionOpen(false)} spaceId={currentSpace.id}
        accounts={data?.accounts || []} categories={categories} onSaved={load} />
      <AccountFormModal open={accountOpen} onClose={() => setAccountOpen(false)} spaceId={currentSpace.id}
        currency={currentSpace.currency} onSaved={load} />
      <TransactionDetailModal transaction={selectedTransaction} currency={currentSpace.currency}
        onClose={() => setSelectedTransaction(null)} />
    </div>
  )
}

