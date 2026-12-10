import { AlertTriangle, ArrowUpRight, BrainCircuit, Download, RefreshCw, Sparkles, TrendingDown, TrendingUp } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import {
  Area, Bar, BarChart, CartesianGrid, Cell, ComposedChart, Legend, Line, Pie, PieChart,
  ResponsiveContainer, Tooltip, XAxis, YAxis,
} from 'recharts'
import { Empty, ErrorNotice, Loading, PageHeader, Segmented } from '../components/UI'
import { useWorkspace } from '../hooks/useWorkspace'
import { api } from '../lib/api'
import { axisMoney, date, money } from '../lib/format'

function ForecastTooltip({ active, payload, currency }) {
  const point = payload?.[0]?.payload
  if (!active || !point) return null
  return <div className="forecast-tooltip">
    <strong>{date(point.date, { year: 'numeric' })}</strong>
    <div><i className="optimistic"/><span>Оптимистичная оценка</span><b>{money(point.upperBound, currency)}</b></div>
    <div><i className="expected"/><span>Ожидаемый баланс</span><b>{money(point.balance, currency)}</b></div>
    <div><i className="cautious"/><span>Осторожная оценка</span><b>{money(point.lowerBound, currency)}</b></div>
  </div>
}

export function AnalyticsPage() {
  const { currentSpace } = useWorkspace()
  const navigate = useNavigate()
  const [analytics, setAnalytics] = useState(null)
  const [forecast, setForecast] = useState(null)
  const [report, setReport] = useState(null)
  const [horizon, setHorizon] = useState('60')
  const [loading, setLoading] = useState(true)
  const [forecasting, setForecasting] = useState(false)
  const [error, setError] = useState('')

  const load = async () => {
    if (!currentSpace) return
    setLoading(true)
    try {
      const [overview, monthly] = await Promise.all([
        api(`/spaces/${currentSpace.id}/analytics?months=6`),
        api(`/spaces/${currentSpace.id}/reports/monthly`),
      ])
      setAnalytics(overview)
      setReport(monthly)
    } catch (requestError) { setError(requestError.message) } finally { setLoading(false) }
  }

  const runForecast = async () => {
    setForecasting(true)
    setError('')
    try { setForecast(await api(`/spaces/${currentSpace.id}/forecast?horizonDays=${horizon}`, { method: 'POST' })) }
    catch (requestError) { setError(requestError.message) } finally { setForecasting(false) }
  }

  useEffect(() => { setAnalytics(null); setForecast(null); load() }, [currentSpace?.id])

  const downloadReport = () => {
    if (!report) return
    const rows = [
      `FINWISE — ОТЧЁТ ЗА ${report.period.toUpperCase()}`,
      '', `Доходы: ${money(report.income, currentSpace.currency)}`, `Расходы: ${money(report.expense, currentSpace.currency)}`,
      `Чистый поток: ${money(report.net, currentSpace.currency)}`, `Коэффициент сбережений: ${Math.round(report.savingsRate)}%`,
      '', 'Крупнейшие категории:', ...report.topCategories.map((item) => `- ${item.name}: ${money(item.amount, currentSpace.currency)} (${Math.round(item.share)}%)`),
      '', 'Выводы:', ...report.conclusions.map((item) => `- ${item}`),
    ]
    const url = URL.createObjectURL(new Blob([rows.join('\n')], { type: 'text/plain;charset=utf-8' }))
    const anchor = document.createElement('a'); anchor.href = url; anchor.download = `finwise-${new Date().toISOString().slice(0, 7)}.txt`; anchor.click(); URL.revokeObjectURL(url)
  }

  const forecastChartData = forecast?.points.map((point) => ({
    ...point, timestamp: new Date(`${point.date}T00:00:00`).getTime(),
  })) || []
  const forecastTicks = forecastChartData.length ? Array.from({ length: 7 }, (_, index) => {
    const first = forecastChartData[0].timestamp
    const last = forecastChartData.at(-1).timestamp
    return first + ((last - first) * index) / 6
  }) : []

  const runInsightAction = (action) => {
    if (action === 'Открыть цели') return navigate('/planning?tab=goals')
    if (action === 'Изменить лимит') return navigate('/planning?tab=budgets')
    if (action === 'Посмотреть операции') {
      const category = analytics?.categories?.[0]?.name || ''
      return navigate(`/transactions${category ? `?search=${encodeURIComponent(category)}` : ''}`)
    }
    if (action === 'Проверить расходы') return navigate('/transactions')
    if (action === 'Оценить резерв') {
      document.getElementById('forecast')?.scrollIntoView({ behavior: 'smooth', block: 'center' })
      return
    }
    if (action === 'Сравнить категории') {
      document.getElementById('category-structure')?.scrollIntoView({ behavior: 'smooth', block: 'center' })
    }
  }

  return (
    <div className="page analytics-page">
      <PageHeader eyebrow="Финансовые закономерности" title="Аналитика и прогноз"
        actions={<button className="secondary-button" onClick={downloadReport}><Download size={17} /> Отчёт за месяц</button>} />
      <ErrorNotice message={error} />
      {loading || !analytics ? <Loading label="Анализируем денежные потоки" /> : (
        <>
          <section className="analytics-grid">
            <article className="panel chart-panel span-two">
              <header className="panel-header"><div><span className="eyebrow">Последние 6 месяцев</span><h2>Доходы и расходы</h2></div></header>
              <div className="chart-box">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={analytics.monthlyFlow} barGap={8} margin={{ top: 8, right: 10, left: 12, bottom: 0 }}>
                    <CartesianGrid stroke="#e5e8e1" vertical={false} />
                    <XAxis dataKey="month" axisLine={false} tickLine={false} /><YAxis width={68} axisLine={false} tickLine={false} allowDecimals={false} tickFormatter={axisMoney} />
                    <Tooltip formatter={(value) => money(value, currentSpace.currency)} cursor={{ fill: '#f0f2ed' }} />
                    <Legend iconType="circle" /><Bar name="Доходы" dataKey="income" fill="#2f7d62" radius={[5, 5, 0, 0]} isAnimationActive={false} /><Bar name="Расходы" dataKey="expense" fill="#d28a62" radius={[5, 5, 0, 0]} isAnimationActive={false} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </article>

            <article className="panel chart-panel" id="category-structure">
              <header className="panel-header"><div><span className="eyebrow">Структура</span><h2>Расходы по категориям</h2></div></header>
              {analytics.categories.length ? <>
                <div className="pie-box"><ResponsiveContainer width="100%" height="100%"><PieChart><Pie data={analytics.categories} dataKey="amount" nameKey="name" innerRadius={58} outerRadius={85} paddingAngle={2} isAnimationActive={false}>{analytics.categories.map((item) => <Cell key={item.name} fill={item.color} />)}</Pie><Tooltip formatter={(value) => money(value, currentSpace.currency)} /></PieChart></ResponsiveContainer></div>
                <div className="category-legend">{analytics.categories.slice(0, 5).map((item) => <div key={item.name}><i style={{ background: item.color }} /><span>{item.name}</span><strong>{Math.round(item.share)}%</strong></div>)}</div>
              </> : <Empty title="Недостаточно расходов" />}
            </article>
          </section>

          <section className="forecast-panel" id="forecast">
            <div className="forecast-intro">
              <span className="forecast-icon"><BrainCircuit /></span>
              <h2>Как изменится доступный остаток</h2><p>Выберите период — Finwise покажет ожидаемый баланс, возможный диапазон и наиболее важные моменты.</p>
              <Segmented value={horizon} onChange={setHorizon} options={[{ value: '30', label: '30 дней' }, { value: '60', label: '60 дней' }, { value: '90', label: '90 дней' }]} />
              <button className="light-button" onClick={runForecast} disabled={forecasting}><RefreshCw className={forecasting ? 'spin' : ''} size={17} /> {forecasting ? 'Рассчитываем…' : forecast ? 'Пересчитать' : 'Построить прогноз'}</button>
            </div>
            <div className="forecast-result">
              {!forecast ? <div className="forecast-placeholder"><Sparkles /><strong>Прогноз ещё не построен</strong><span>Выберите горизонт и запустите расчёт.</span></div> : <>
                <div className="forecast-metrics"><div><span>Ожидаемый остаток</span><strong>{money(forecast.projectedBalance, currentSpace.currency)}</strong></div><div><span>Изменение</span><strong className={forecast.projectedChange >= 0 ? 'positive' : 'negative'}>{forecast.projectedChange >= 0 ? '+' : ''}{money(forecast.projectedChange, currentSpace.currency)}</strong></div><span className={`risk-badge ${forecast.riskLevel.toLowerCase()}`}>риск: {forecast.riskLevel === 'LOW' ? 'низкий' : forecast.riskLevel === 'MEDIUM' ? 'средний' : 'высокий'}</span></div>
                <div className="forecast-chart"><ResponsiveContainer width="100%" height="100%"><ComposedChart data={forecastChartData} margin={{ top: 8, right: 14, left: 14, bottom: 0 }}><defs><linearGradient id="forecastFill" x1="0" y1="0" x2="0" y2="1"><stop offset="5%" stopColor="#77b09b" stopOpacity={0.38}/><stop offset="95%" stopColor="#77b09b" stopOpacity={0.04}/></linearGradient></defs><CartesianGrid stroke="#315f54" strokeOpacity={0.32} vertical={false}/><XAxis type="number" scale="time" dataKey="timestamp" domain={['dataMin', 'dataMax']} ticks={forecastTicks} interval={0} tickFormatter={(value) => date(value)} axisLine={false} tickLine={false} stroke="#bad0c8"/><YAxis width={68} domain={['auto', 'auto']} tickFormatter={axisMoney} axisLine={false} tickLine={false} stroke="#bad0c8"/><Tooltip content={<ForecastTooltip currency={currentSpace.currency}/>} cursor={{ stroke: '#9cc4b5', strokeWidth: 1 }}/><Area type="monotone" dataKey="balance" stroke="#9ed8c1" strokeWidth={3} fill="url(#forecastFill)" isAnimationActive={false} activeDot={{ r: 4, fill: '#9ed8c1', stroke: '#fff' }}/><Line type="monotone" dataKey="upperBound" stroke="#6e9d8c" strokeDasharray="5 5" strokeWidth={1.3} dot={false} isAnimationActive={false} activeDot={{ r: 4, fill: '#6e9d8c', stroke: '#fff' }}/><Line type="monotone" dataKey="lowerBound" stroke="#6e9d8c" strokeDasharray="5 5" strokeWidth={1.3} dot={false} isAnimationActive={false} activeDot={{ r: 4, fill: '#6e9d8c', stroke: '#fff' }}/></ComposedChart></ResponsiveContainer></div>
                <div className="forecast-practical"><strong>Что означает этот прогноз</strong><div>{forecast.explanations.map((item) => <article key={item.title}><span>{item.level === 'warning' ? <AlertTriangle size={17}/> : <TrendingUp size={17}/>}</span><p><b>{item.title}</b>{item.text}</p></article>)}</div></div>
              </>}
            </div>
          </section>

          <section className="analytics-grid bottom-analytics">
            <article className="panel"><header className="panel-header"><div><span className="eyebrow">Проверка расходов</span><h2>Операции, которые стоит проверить</h2><p className="panel-description">Здесь показаны расходы, которые заметно выше ваших обычных покупок в той же категории. Проверьте сумму, категорию и описание.</p></div><AlertTriangle size={20}/></header>
              <div className="anomaly-list">{analytics.anomalies.length ? analytics.anomalies.map((item) => <article key={item.transactionId}><span><AlertTriangle size={16}/></span><div><strong>{item.description}</strong><small>{item.category} · {date(item.occurredAt)} · обычно около {money(item.typicalAmount, currentSpace.currency)}, эта покупка в {item.timesHigher.toFixed(1)} раза выше</small></div><b>{money(item.amount, currentSpace.currency)}</b></article>) : <Empty title="Необычных расходов нет" text="Все операции укладываются в привычный диапазон своих категорий." />}</div>
            </article>
            <article className="panel analysis-conclusions"><header className="panel-header"><div><span className="eyebrow">Причины и действия</span><h2>Что происходит и что делать</h2></div><Sparkles size={20}/></header>
              <div className="insight-list">{analytics.insights.map((item, index) => <article className={`insight-item ${item.level}`} key={`${item.title}-${index}`}><span>{item.level === 'warning' ? <TrendingDown size={18}/> : <TrendingUp size={18}/>}</span><div><strong>{item.title}</strong><p>{item.text}</p>{item.action && <button type="button" className="insight-action" onClick={() => runInsightAction(item.action)}>{item.action}<ArrowUpRight size={12}/></button>}</div></article>)}</div>
            </article>
          </section>
        </>
      )}
    </div>
  )
}

