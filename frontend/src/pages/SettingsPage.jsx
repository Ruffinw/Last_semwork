import { Bell, Check, LockKeyhole, Plus, ShieldCheck, Tag, Trash2, UserPlus, WalletCards } from 'lucide-react'
import { useEffect, useState } from 'react'
import { AccountFormModal } from '../components/FinanceForms'
import { Modal } from '../components/Modal'
import { Empty, ErrorNotice, Loading, PageHeader, Segmented } from '../components/UI'
import { useWorkspace } from '../hooks/useWorkspace'
import { api } from '../lib/api'
import { accountType, dateTime, money, permissionName } from '../lib/format'

export function SettingsPage() {
  const { currentSpace, refreshSpaces, notifications, setNotifications } = useWorkspace()
  const [tab, setTab] = useState('accounts')
  const [accounts, setAccounts] = useState([])
  const [categories, setCategories] = useState([])
  const [members, setMembers] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [modal, setModal] = useState(null)
  const [form, setForm] = useState({})

  const load = async () => {
    if (!currentSpace) {
      setAccounts([]); setMembers([]); setError(''); setLoading(false)
      return
    }
    setLoading(true)
    try {
      const [accountData, categoryData, memberData, notificationData] = await Promise.all([
        api(`/spaces/${currentSpace.id}/accounts`), api(`/spaces/${currentSpace.id}/categories`),
        api(`/spaces/${currentSpace.id}/members`), api('/notifications'),
      ])
      setAccounts(accountData); setCategories(categoryData); setMembers(memberData); setNotifications(notificationData)
    } catch (requestError) { setError(requestError.message) } finally { setLoading(false) }
  }
  useEffect(() => { load() }, [currentSpace?.id])

  const open = (name) => {
    setError('')
    setForm(name === 'invite' ? { email: '', permission: 'EDITOR' }
      : name === 'category' ? { name: '', type: 'EXPENSE', color: '#2F7D62' }
        : { name: '', currency: 'BYN' })
    setModal(name)
  }
  const update = (key) => (event) => setForm((value) => ({ ...value, [key]: event.target.value }))
  const submit = async (event) => {
    event.preventDefault()
    try {
      if (modal === 'invite') await api(`/spaces/${currentSpace.id}/members`, { method: 'POST', body: form })
      else if (modal === 'category') await api(`/spaces/${currentSpace.id}/categories`, { method: 'POST', body: form })
      else await api('/spaces', { method: 'POST', body: form })
      setModal(null)
      if (modal !== 'category') await refreshSpaces()
      await load()
    } catch (requestError) { setError(requestError.message) }
  }
  const archive = async (id) => {
    if (!window.confirm('Переместить счёт в архив? Новые операции по нему будут запрещены.')) return
    try { await api(`/spaces/${currentSpace.id}/accounts/${id}/archive`, { method: 'PATCH' }); load() }
    catch (requestError) { setError(requestError.message) }
  }
  const markRead = async (id) => {
    const result = await api(`/notifications/${id}/read`, { method: 'PATCH' })
    setNotifications((items) => items.map((item) => item.id === id ? result : item))
  }
  const changePermission = async (userId, permission) => {
    try {
      await api(`/spaces/${currentSpace.id}/members/${userId}`, { method: 'PATCH', body: { permission } })
      await load()
    } catch (requestError) { setError(requestError.message) }
  }
  const removeMember = async (member) => {
    if (!window.confirm(`Удалить ${member.displayName} из пространства?`)) return
    try {
      await api(`/spaces/${currentSpace.id}/members/${member.userId}`, { method: 'DELETE' })
      await refreshSpaces(); await load()
    } catch (requestError) { setError(requestError.message) }
  }

  return (
    <div className="page">
      <PageHeader eyebrow="Управление контуром" title="Пространство"
        actions={<button className="secondary-button" onClick={() => open('space')}><Plus size={17}/> Новое пространство</button>} />
      <ErrorNotice message={error} />
      {currentSpace && <Segmented value={tab} onChange={setTab} options={[{ value: 'accounts', label: 'Счета' }, { value: 'categories', label: 'Категории' }, { value: 'members', label: 'Участники' }, { value: 'notifications', label: 'Уведомления' }]} />}
      {loading ? <Loading /> : !currentSpace ? (
        <section className="panel no-space-state">
          <span className="empty-icon"><WalletCards size={24}/></span>
          <h2>Финансового пространства пока нет</h2>
          <p>Создайте личный или совместный контур — после этого появятся счета, операции, планы и аналитика.</p>
          <button className="primary-button" type="button" onClick={() => open('space')}><Plus size={17}/> Создать пространство</button>
        </section>
      ) : (
        <section className="settings-content">
          {tab === 'accounts' && <div className="panel"><header className="panel-header"><div><span className="eyebrow">Источники средств</span><h2>Счета пространства</h2></div><button className="primary-button" onClick={() => setModal('account')}><Plus size={17}/> Добавить счёт</button></header>
            <div className="settings-list">{accounts.map((account) => <article key={account.id}><span className={`account-symbol ${account.type.toLowerCase()}`}><WalletCards size={18}/></span><div><strong>{account.name}</strong><small>{accountType[account.type]} · {account.currency}</small></div><b>{money(account.balance, account.currency)}</b><button className="text-button danger" onClick={() => archive(account.id)}>В архив</button></article>)}</div>
          </div>}

          {tab === 'categories' && <div className="panel"><header className="panel-header"><div><span className="eyebrow">Своя классификация</span><h2>Категории операций</h2><p className="panel-description">Добавляйте собственные категории доходов и расходов — они появятся в операциях, бюджетах и аналитике.</p></div>{currentSpace?.permission !== 'VIEWER' && <button className="primary-button" onClick={() => open('category')}><Plus size={17}/> Новая категория</button>}</header>
            <div className="settings-list category-settings-list">{categories.map((category) => <article key={category.id}><span className="category-symbol" style={{ color: category.color, background: `${category.color}18` }}><Tag size={18}/></span><div><strong>{category.name}</strong><small>{category.type === 'INCOME' ? 'Доход' : 'Расход'}</small></div><span className={`status-chip ${category.system ? '' : 'active'}`}>{category.system ? 'Системная' : 'Своя'}</span></article>)}</div>
          </div>}

          {tab === 'members' && <div className="panel"><header className="panel-header"><div><span className="eyebrow">Ролевой доступ</span><h2>Участники</h2></div>{currentSpace?.permission === 'OWNER' && <button className="primary-button" onClick={() => open('invite')}><UserPlus size={17}/> Пригласить</button>}</header>
            <div className="member-list">{members.map((member) => <article key={member.userId}><span className="avatar">{member.displayName.slice(0, 1)}</span><div><strong>{member.displayName}</strong><small>{member.email}</small></div>{currentSpace?.permission === 'OWNER' && member.permission !== 'OWNER' ? <><select className="permission-select" aria-label={`Доступ для ${member.displayName}`} value={member.permission} onChange={(event) => changePermission(member.userId, event.target.value)}><option value="EDITOR">Редактор</option><option value="VIEWER">Наблюдатель</option></select><button className="icon-button member-remove" type="button" title="Удалить участника" onClick={() => removeMember(member)}><Trash2 size={16}/></button></> : <span className={`permission-chip ${member.permission.toLowerCase()}`}><ShieldCheck size={15}/>{permissionName[member.permission]}</span>}</article>)}</div>
            <p className={`panel-footnote ${currentSpace.administrativeAccess ? 'admin-access-note' : ''}`}>{currentSpace.administrativeAccess ? <ShieldCheck size={16}/> : <LockKeyhole size={16}/>} {currentSpace.administrativeAccess ? 'Административный доступ: можно управлять содержимым и участниками; каждое изменение записывается в аудит.' : 'Владелец управляет участниками, редакторы изменяют данные, наблюдатели работают только в режиме просмотра.'}</p>
          </div>}

          {tab === 'notifications' && <div className="panel"><header className="panel-header"><div><span className="eyebrow">События и контроль</span><h2>Уведомления</h2></div><Bell size={20}/></header>
            <div className="notification-list">{notifications.length ? notifications.map((item) => <article className={item.read ? 'read' : ''} key={item.id}><span className="notification-symbol"><Bell size={17}/></span><div><strong>{item.title}</strong><p>{item.body}</p><small>{dateTime(item.createdAt)}</small></div>{!item.read && <button className="text-button" onClick={() => markRead(item.id)}><Check size={16}/> Прочитано</button>}</article>) : <Empty title="Новых уведомлений нет" />}</div>
          </div>}

        </section>
      )}

      <Modal open={modal === 'invite' || modal === 'space' || modal === 'category'} onClose={() => setModal(null)} title={modal === 'invite' ? 'Пригласить участника' : modal === 'category' ? 'Новая категория' : 'Новое пространство'} eyebrow={modal === 'category' ? 'Классификация операций' : 'Совместная работа'}>
        <form className="modal-body stack-form" onSubmit={submit}><ErrorNotice message={error}/>
          {modal === 'invite' ? <><label><span>Email зарегистрированного пользователя</span><input type="email" value={form.email || ''} onChange={update('email')} required placeholder="member@example.com" /></label><label><span>Уровень доступа</span><select value={form.permission || 'EDITOR'} onChange={update('permission')}><option value="EDITOR">Редактор — операции и планы</option><option value="VIEWER">Наблюдатель — только просмотр</option></select></label></>
            : modal === 'category' ? <><label><span>Название категории</span><input value={form.name || ''} onChange={update('name')} required maxLength={80} placeholder="Например, Питомцы" /></label><div className="form-grid two"><label><span>Тип операций</span><select value={form.type || 'EXPENSE'} onChange={update('type')}><option value="EXPENSE">Расходы</option><option value="INCOME">Доходы</option></select></label><label><span>Цвет в аналитике</span><span className="color-input"><input type="color" value={form.color || '#2F7D62'} onChange={update('color')} /><b>{form.color}</b></span></label></div></>
              : <><label><span>Название</span><input value={form.name || ''} onChange={update('name')} required placeholder="Семейный бюджет" /></label><label><span>Основная валюта</span><input value={form.currency || ''} onChange={update('currency')} pattern="[A-Z]{3}" maxLength={3} required /></label></>}
          <footer className="modal-actions"><button type="button" className="secondary-button" onClick={() => setModal(null)}>Отмена</button><button className="primary-button">Сохранить</button></footer>
        </form>
      </Modal>
      <AccountFormModal open={modal === 'account'} onClose={() => setModal(null)} spaceId={currentSpace?.id} currency={currentSpace?.currency} onSaved={load} />
    </div>
  )
}

