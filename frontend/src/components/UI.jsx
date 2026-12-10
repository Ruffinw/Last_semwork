import { AlertCircle, Inbox, LoaderCircle } from 'lucide-react'

export function PageHeader({ eyebrow, title, text, actions }) {
  return (
    <header className="page-header">
      <div>
        {eyebrow && <span className="eyebrow">{eyebrow}</span>}
        <h1>{title}</h1>
        {text && <p>{text}</p>}
      </div>
      {actions && <div className="page-actions">{actions}</div>}
    </header>
  )
}

export function Loading({ label = 'Собираем данные' }) {
  return <div className="state-block"><LoaderCircle className="spin" /><span>{label}</span></div>
}

export function Empty({ title = 'Пока пусто', text, action }) {
  return <div className="state-block empty-state"><Inbox /><strong>{title}</strong>{text && <span>{text}</span>}{action}</div>
}

export function ErrorNotice({ message }) {
  if (!message) return null
  return <div className="notice notice-error"><AlertCircle size={18} /><span>{message}</span></div>
}

export function Progress({ value, color = '#2f7d62', label }) {
  const safe = Math.max(0, Math.min(Number(value || 0), 100))
  return (
    <div className="progress-wrap">
      <div className="progress-meta"><span>{label}</span><strong>{Math.round(Number(value || 0))}%</strong></div>
      <div className="progress-track"><span style={{ width: `${safe}%`, background: color }} /></div>
    </div>
  )
}

export function Segmented({ value, onChange, options }) {
  return (
    <div className="segmented">
      {options.map((option) => (
        <button key={option.value} type="button" className={value === option.value ? 'active' : ''}
                aria-pressed={value === option.value}
                onClick={() => onChange(option.value)}>{option.label}</button>
      ))}
    </div>
  )
}

