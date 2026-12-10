import { ArrowDownLeft, ArrowRightLeft, ArrowUpRight, Plus } from 'lucide-react'
import { useEffect, useMemo, useState } from 'react'
import { api } from '../lib/api'
import { accountType, todayIso } from '../lib/format'
import { Modal } from './Modal'
import { ErrorNotice, Segmented } from './UI'

export function TransactionFormModal({ open, onClose, spaceId, accounts = [], categories = [], onSaved, initialType = 'EXPENSE' }) {
  const [type, setType] = useState(initialType)
  const [form, setForm] = useState({ accountId: '', toAccountId: '', categoryId: '', amount: '', description: '', occurredAt: todayIso() })
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const filteredCategories = useMemo(() => categories.filter((category) => category.type === type), [categories, type])

  useEffect(() => {
    if (open) {
      setType(initialType)
      setForm({ accountId: accounts[0]?.id || '', toAccountId: accounts[1]?.id || '', categoryId: '', amount: '', description: '', occurredAt: todayIso() })
      setError('')
    }
  }, [open, initialType, accounts])

  const update = (key) => (event) => setForm((current) => ({ ...current, [key]: event.target.value }))
  const submit = async (event) => {
    event.preventDefault()
    setLoading(true)
    setError('')
    try {
      const payload = type === 'TRANSFER'
        ? { fromAccountId: form.accountId, toAccountId: form.toAccountId, amount: Number(form.amount), description: form.description, occurredAt: new Date(form.occurredAt).toISOString() }
        : { accountId: form.accountId, categoryId: form.categoryId, type, amount: Number(form.amount), description: form.description, occurredAt: new Date(form.occurredAt).toISOString() }
      await api(`/spaces/${spaceId}/transactions${type === 'TRANSFER' ? '/transfer' : ''}`, { method: 'POST', body: payload })
      onSaved?.()
      onClose()
    } catch (requestError) {
      setError(requestError.message)
    } finally {
      setLoading(false)
    }
  }

  return (
    <Modal open={open} onClose={onClose} title="Новая операция" eyebrow="Денежный поток">
      <form className="modal-body stack-form" onSubmit={submit}>
        <Segmented value={type} onChange={setType} options={[
          { value: 'EXPENSE', label: 'Расход' }, { value: 'INCOME', label: 'Доход' }, { value: 'TRANSFER', label: 'Перевод' },
        ]} />
        <ErrorNotice message={error} />
        <div className="form-grid two">
          <label><span>{type === 'TRANSFER' ? 'Со счёта' : 'Счёт'}</span>
            <select value={form.accountId} onChange={update('accountId')} required>
              <option value="">Выберите счёт</option>
              {accounts.map((account) => <option value={account.id} key={account.id}>{account.name}</option>)}
            </select>
          </label>
          {type === 'TRANSFER' ? (
            <label><span>На счёт</span><select value={form.toAccountId} onChange={update('toAccountId')} required>
              <option value="">Выберите счёт</option>
              {accounts.filter((account) => account.id !== form.accountId).map((account) => <option value={account.id} key={account.id}>{account.name}</option>)}
            </select></label>
          ) : (
            <label><span>Категория</span><select value={form.categoryId} onChange={update('categoryId')} required>
              <option value="">Выберите категорию</option>
              {filteredCategories.map((category) => <option value={category.id} key={category.id}>{category.name}</option>)}
            </select></label>
          )}
        </div>
        <div className="form-grid two">
          <label><span>Сумма</span><input type="number" min="0.01" step="0.01" value={form.amount} onChange={update('amount')} required placeholder="0,00" /></label>
          <label><span>Дата и время</span><input type="datetime-local" value={form.occurredAt} onChange={update('occurredAt')} required /></label>
        </div>
        <label><span>Описание</span><input value={form.description} onChange={update('description')} required maxLength={240} placeholder="Например, еженедельная закупка" /></label>
        <footer className="modal-actions">
          <button type="button" className="secondary-button" onClick={onClose}>Отмена</button>
          <button className="primary-button" disabled={loading || accounts.length === 0}>
            {type === 'EXPENSE' ? <ArrowUpRight size={17} /> : type === 'INCOME' ? <ArrowDownLeft size={17} /> : <ArrowRightLeft size={17} />}
            {loading ? 'Сохраняем…' : 'Провести операцию'}
          </button>
        </footer>
      </form>
    </Modal>
  )
}

export function AccountFormModal({ open, onClose, spaceId, currency = 'BYN', onSaved }) {
  const [form, setForm] = useState({ name: '', type: 'BANK', currency, initialBalance: '0' })
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  useEffect(() => { if (open) setForm({ name: '', type: 'BANK', currency, initialBalance: '0' }) }, [open, currency])
  const update = (key) => (event) => setForm((current) => ({ ...current, [key]: event.target.value }))

  const submit = async (event) => {
    event.preventDefault()
    setLoading(true)
    setError('')
    try {
      await api(`/spaces/${spaceId}/accounts`, { method: 'POST', body: { ...form, initialBalance: Number(form.initialBalance) } })
      onSaved?.()
      onClose()
    } catch (requestError) { setError(requestError.message) } finally { setLoading(false) }
  }

  return (
    <Modal open={open} onClose={onClose} title="Добавить счёт" eyebrow="Источник средств">
      <form className="modal-body stack-form" onSubmit={submit}>
        <ErrorNotice message={error} />
        <label><span>Название</span><input value={form.name} onChange={update('name')} required placeholder="Основная карта" /></label>
        <div className="form-grid two">
          <label><span>Тип</span><select value={form.type} onChange={update('type')}>
            {Object.entries(accountType).map(([value, label]) => <option value={value} key={value}>{label}</option>)}
          </select></label>
          <label><span>Валюта</span><input value={form.currency} onChange={update('currency')} pattern="[A-Z]{3}" maxLength={3} required /></label>
        </div>
        <label><span>Текущий остаток</span><input type="number" min="0" step="0.01" value={form.initialBalance} onChange={update('initialBalance')} required /></label>
        <footer className="modal-actions"><button type="button" className="secondary-button" onClick={onClose}>Отмена</button>
          <button className="primary-button" disabled={loading}><Plus size={17} />{loading ? 'Добавляем…' : 'Добавить счёт'}</button></footer>
      </form>
    </Modal>
  )
}

