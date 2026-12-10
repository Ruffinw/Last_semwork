import { ArrowDownLeft, ArrowRightLeft, ArrowUpRight } from 'lucide-react'
import { date, money } from '../lib/format'

export function TransactionList({ items = [], currency = 'BYN', compact = false, onDelete, onSelect }) {
  return (
    <div className={`transaction-list ${compact ? 'compact' : ''}`}>
      {items.map((item) => {
        const income = item.type === 'INCOME'
        const transfer = item.type === 'TRANSFER'
        const Icon = transfer ? ArrowRightLeft : income ? ArrowDownLeft : ArrowUpRight
        return (
          <article className={`transaction-row ${onSelect ? 'selectable' : ''}`} key={item.id}
            onClick={() => onSelect?.(item)}
            onKeyDown={(event) => {
              if (!onSelect || !['Enter', ' '].includes(event.key)) return
              event.preventDefault()
              onSelect(item)
            }}
            role={onSelect ? 'button' : undefined} tabIndex={onSelect ? 0 : undefined}>
            <div className={`transaction-icon ${income ? 'income' : transfer ? 'transfer' : 'expense'}`}>
              <Icon size={18} />
            </div>
            <div className="transaction-main">
              <strong>{item.description}</strong>
              <span>{transfer ? `${item.accountName} → ${item.transferAccountName}` : item.categoryName || item.accountName}</span>
            </div>
            <time>{date(item.occurredAt)}</time>
            <div className={`transaction-amount ${income ? 'positive' : transfer ? '' : 'negative'}`}>
              {income ? '+' : transfer ? '' : '−'}{money(item.amount, currency)}
            </div>
            {(onSelect || onDelete) && <div className="transaction-actions">
              {onSelect && <button type="button" className="text-button" onClick={(event) => { event.stopPropagation(); onSelect(item) }}>Подробнее</button>}
              {onDelete && <button type="button" className="text-button danger" onClick={(event) => { event.stopPropagation(); onDelete(item) }}>Удалить</button>}
            </div>}
          </article>
        )
      })}
    </div>
  )
}

