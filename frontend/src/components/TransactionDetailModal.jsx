import { ArrowDownLeft, ArrowRightLeft, ArrowUpRight, CalendarDays, CreditCard, Folder, UserRound } from 'lucide-react'
import { Modal } from './Modal'
import { money } from '../lib/format'

const typeLabels = {
  INCOME: 'Доход',
  EXPENSE: 'Расход',
  TRANSFER: 'Перевод',
}

const fullDateTime = (value) => new Intl.DateTimeFormat('ru-BY', {
  day: 'numeric', month: 'long', year: 'numeric', hour: '2-digit', minute: '2-digit',
}).format(new Date(value))

export function TransactionDetailModal({ transaction, currency = 'BYN', onClose }) {
  if (!transaction) return null

  const income = transaction.type === 'INCOME'
  const transfer = transaction.type === 'TRANSFER'
  const Icon = transfer ? ArrowRightLeft : income ? ArrowDownLeft : ArrowUpRight
  const sign = income ? '+' : transfer ? '' : '−'

  return (
    <Modal open onClose={onClose} title="Детали операции" eyebrow={typeLabels[transaction.type]}>
      <div className="modal-body transaction-detail">
        <div className={`transaction-detail-summary ${income ? 'income' : transfer ? 'transfer' : 'expense'}`}>
          <span><Icon size={23}/></span>
          <div><small>{typeLabels[transaction.type]}</small><strong>{sign}{money(transaction.amount, currency)}</strong></div>
        </div>

        <div className="transaction-detail-description">
          <span>Описание</span>
          <strong>{transaction.description}</strong>
        </div>

        <dl className="transaction-detail-grid">
          <div><dt><CalendarDays size={16}/> Дата и время</dt><dd>{fullDateTime(transaction.occurredAt)}</dd></div>
          <div><dt><CreditCard size={16}/> {transfer ? 'Со счёта' : 'Счёт'}</dt><dd>{transaction.accountName}</dd></div>
          {transfer && <div><dt><ArrowRightLeft size={16}/> На счёт</dt><dd>{transaction.transferAccountName}</dd></div>}
          {!transfer && <div><dt><Folder size={16}/> Категория</dt><dd>{transaction.categoryName || 'Без категории'}</dd></div>}
          <div><dt><UserRound size={16}/> Добавил</dt><dd>{transaction.createdByName || 'Пользователь'}</dd></div>
        </dl>
      </div>
    </Modal>
  )
}
