import {
  ArrowRight, Ban, Database, Pencil, RefreshCw, ShieldCheck, UnlockKeyhole, Users, WalletCards,
} from 'lucide-react'
import { useEffect, useState } from 'react'
import { Navigate, useNavigate } from 'react-router-dom'
import { Modal } from '../components/Modal'
import { Empty, ErrorNotice, Loading, PageHeader } from '../components/UI'
import { useAuth } from '../context/AuthContext'
import { api } from '../lib/api'
import { dateTime, money } from '../lib/format'

const roleName = (roles) => roles.includes('ROLE_ADMIN')
  ? 'Администратор'
  : roles.includes('ROLE_OWNER') ? 'Владелец' : 'Участник'

export function AdminPage() {
  const { isAdmin, user, setSpaceId } = useAuth()
  const navigate = useNavigate()
  const [stats, setStats] = useState(null)
  const [users, setUsers] = useState([])
  const [spaces, setSpaces] = useState([])
  const [editing, setEditing] = useState(null)
  const [form, setForm] = useState({})
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')

  const load = async () => {
    setError('')
    try {
      const [summary, userList, spaceList] = await Promise.all([
        api('/admin/stats'), api('/admin/users'), api('/admin/spaces'),
      ])
      setStats(summary); setUsers(userList); setSpaces(spaceList)
    } catch (requestError) { setError(requestError.message) }
  }

  useEffect(() => { if (isAdmin) load() }, [isAdmin])
  if (!isAdmin) return <Navigate to="/" replace />

  const toggleLock = async (target) => {
    setError('')
    try {
      await api(`/admin/users/${target.id}/lock`, {
        method: 'PATCH', body: { locked: target.status !== 'LOCKED' },
      })
      await load()
    } catch (requestError) { setError(requestError.message) }
  }

  const editUser = (target) => {
    setError('')
    setEditing(target)
    setForm({
      displayName: target.displayName,
      email: target.email,
      administrator: target.roles.includes('ROLE_ADMIN') ? 'true' : 'false',
      newPassword: '',
    })
  }

  const update = (key) => (event) => setForm((current) => ({ ...current, [key]: event.target.value }))

  const saveUser = async (event) => {
    event.preventDefault()
    setSaving(true); setError('')
    try {
      await api(`/admin/users/${editing.id}`, {
        method: 'PATCH',
        body: {
          displayName: form.displayName,
          email: form.email,
          administrator: form.administrator === 'true',
          newPassword: form.newPassword || null,
        },
      })
      setEditing(null)
      await load()
    } catch (requestError) { setError(requestError.message) } finally { setSaving(false) }
  }

  const openSpace = (spaceId) => {
    setSpaceId(spaceId)
    navigate('/')
  }

  return <div className="page admin-page">
    <PageHeader eyebrow="Системное управление" title="Администрирование"
      text="Полный контроль учётных записей и доступ ко всем финансовым пространствам. Административные действия фиксируются в журнале аудита."
      actions={<button className="secondary-button" onClick={load}><RefreshCw size={17}/> Обновить</button>} />
    <ErrorNotice message={error}/>
    {!stats ? <Loading/> : <>
      <section className="metric-grid admin-metrics">
        <article className="metric-card"><div className="metric-heading"><span>Пользователи</span><Users/></div><strong>{stats.users}</strong><small>{stats.lockedUsers} заблокировано</small></article>
        <article className="metric-card"><div className="metric-heading"><span>Пространства</span><ShieldCheck/></div><strong>{stats.spaces}</strong><small>доступны администратору</small></article>
        <article className="metric-card"><div className="metric-heading"><span>Операции</span><Database/></div><strong>{stats.transactions}</strong><small>во всех пространствах</small></article>
      </section>

      <section className="panel admin-space-panel">
        <header className="panel-header"><div><span className="eyebrow">Финансовые пространства</span><h2>Контуры пользователей</h2><p className="panel-description">Откройте пространство, чтобы просматривать и изменять счета, операции, планы, аналитику и состав участников.</p></div></header>
        <div className="admin-space-list">{spaces.length ? spaces.map((space) => <article key={space.id}>
          <span className="admin-space-icon"><WalletCards size={19}/></span>
          <div className="admin-space-main"><strong>{space.name}</strong><small>{space.ownerName} · {space.ownerEmail}</small></div>
          <div className="admin-space-facts"><span>{space.memberCount} участников</span><span>{space.accountCount} счетов</span><span>{space.transactionCount} операций</span></div>
          <b>{money(space.totalBalance, space.currency)}</b>
          <button className="secondary-button" onClick={() => openSpace(space.id)}>Открыть <ArrowRight size={16}/></button>
        </article>) : <Empty title="Пространств пока нет" />}</div>
      </section>

      <section className="admin-grid">
        <article className="panel"><header className="panel-header"><div><span className="eyebrow">Учётные записи</span><h2>Пользователи и права</h2><p className="panel-description">Можно изменить имя, email, административную роль, пароль и состояние учётной записи.</p></div></header>
          <div className="admin-user-list">{users.map((item) => <article key={item.id}>
            <span className="avatar">{item.displayName.slice(0, 1)}</span>
            <div><strong>{item.displayName}</strong><small>{item.email}</small></div>
            <span className="role-label">{roleName(item.roles)}</span>
            <span className={`status-chip ${item.status.toLowerCase()}`}>{item.status === 'ACTIVE' ? 'Активен' : 'Заблокирован'}</span>
            <div className="admin-user-actions">{item.id !== user.id && <>
              <button className="icon-button" onClick={() => editUser(item)} title="Изменить пользователя"><Pencil size={16}/></button>
              <button className="icon-button" onClick={() => toggleLock(item)} title={item.status === 'LOCKED' ? 'Разблокировать' : 'Заблокировать'}>{item.status === 'LOCKED' ? <UnlockKeyhole size={17}/> : <Ban size={17}/>}</button>
            </>}</div>
          </article>)}</div>
        </article>
        <article className="panel"><header className="panel-header"><div><span className="eyebrow">Аудит</span><h2>Последние действия</h2></div></header>
          <div className="audit-list">{stats.recentEvents.map((event) => <article key={event.id}><i/><div><strong>{event.action}</strong><p>{event.details}</p><small>{event.actor} · {dateTime(event.createdAt)}</small></div></article>)}</div>
        </article>
      </section>
    </>}

    <Modal open={Boolean(editing)} onClose={() => setEditing(null)} title="Изменить пользователя" eyebrow="Системная учётная запись">
      <form className="modal-body stack-form" onSubmit={saveUser}><ErrorNotice message={error}/>
        <label><span>Отображаемое имя</span><input value={form.displayName || ''} onChange={update('displayName')} minLength={2} maxLength={120} required /></label>
        <label><span>Email</span><input type="email" value={form.email || ''} onChange={update('email')} required /></label>
        <label><span>Системная роль</span><select value={form.administrator || 'false'} onChange={update('administrator')}><option value="false">Обычный пользователь</option><option value="true">Администратор системы</option></select></label>
        <label><span>Новый пароль</span><input type="password" value={form.newPassword || ''} onChange={update('newPassword')} minLength={8} maxLength={72} placeholder="Оставьте пустым, чтобы не менять" /></label>
        <p className="form-hint">Права владельца, редактора и наблюдателя задаются отдельно внутри каждого финансового пространства.</p>
        <footer className="modal-actions"><button type="button" className="secondary-button" onClick={() => setEditing(null)}>Отмена</button><button className="primary-button" disabled={saving}>{saving ? 'Сохраняем…' : 'Сохранить изменения'}</button></footer>
      </form>
    </Modal>
  </div>
}
