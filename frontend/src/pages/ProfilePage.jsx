import { Camera, KeyRound, LogOut, Mail, Save, ShieldCheck, Trash2, UserRound } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { ErrorNotice, PageHeader } from '../components/UI'
import { useAuth } from '../context/AuthContext'
import { api } from '../lib/api'

const roleNames = {
  ROLE_ADMIN: 'Администратор системы',
  ROLE_OWNER: 'Владелец пространства',
  ROLE_MEMBER: 'Участник пространства',
}

const prepareAvatar = (file) => new Promise((resolve, reject) => {
  if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
    reject(new Error('Выберите изображение PNG, JPEG или WebP'))
    return
  }
  if (file.size > 4 * 1024 * 1024) {
    reject(new Error('Исходный файл должен быть меньше 4 МБ'))
    return
  }
  const reader = new FileReader()
  reader.onerror = () => reject(new Error('Не удалось прочитать изображение'))
  reader.onload = () => {
    const image = new Image()
    image.onerror = () => reject(new Error('Файл изображения повреждён'))
    image.onload = () => {
      const side = Math.min(image.width, image.height)
      const canvas = document.createElement('canvas')
      canvas.width = 512; canvas.height = 512
      const context = canvas.getContext('2d')
      context.fillStyle = '#ffffff'; context.fillRect(0, 0, 512, 512)
      context.drawImage(image, (image.width - side) / 2, (image.height - side) / 2, side, side, 0, 0, 512, 512)
      resolve(canvas.toDataURL('image/jpeg', 0.84))
    }
    image.src = reader.result
  }
  reader.readAsDataURL(file)
})

export function ProfilePage() {
  const { user, logout, updateUser } = useAuth()
  const navigate = useNavigate()
  const [displayName, setDisplayName] = useState(user?.displayName || '')
  const [passwords, setPasswords] = useState({ currentPassword: '', newPassword: '', confirmation: '' })
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')
  const [saving, setSaving] = useState(false)

  useEffect(() => setDisplayName(user?.displayName || ''), [user?.displayName])

  const showSuccess = (message) => {
    setSuccess(message)
    window.setTimeout(() => setSuccess(''), 3500)
  }

  const saveName = async (event) => {
    event.preventDefault(); setSaving(true); setError('')
    try {
      const updated = await api('/auth/profile', { method: 'PATCH', body: { displayName } })
      updateUser(updated); showSuccess('Имя обновлено')
    } catch (requestError) { setError(requestError.message) } finally { setSaving(false) }
  }

  const changePassword = async (event) => {
    event.preventDefault(); setError('')
    if (passwords.newPassword !== passwords.confirmation) {
      setError('Новые пароли не совпадают'); return
    }
    setSaving(true)
    try {
      const updated = await api('/auth/password', {
        method: 'PATCH',
        body: { currentPassword: passwords.currentPassword, newPassword: passwords.newPassword },
      })
      updateUser(updated); setPasswords({ currentPassword: '', newPassword: '', confirmation: '' })
      showSuccess('Пароль изменён')
    } catch (requestError) { setError(requestError.message) } finally { setSaving(false) }
  }

  const uploadAvatar = async (event) => {
    const [file] = event.target.files
    event.target.value = ''
    if (!file) return
    setSaving(true); setError('')
    try {
      const avatarData = await prepareAvatar(file)
      const updated = await api('/auth/avatar', { method: 'PUT', body: { avatarData } })
      updateUser(updated); showSuccess('Аватар обновлён')
    } catch (requestError) { setError(requestError.message) } finally { setSaving(false) }
  }

  const removeAvatar = async () => {
    setSaving(true); setError('')
    try {
      const updated = await api('/auth/avatar', { method: 'PUT', body: { avatarData: null } })
      updateUser(updated); showSuccess('Аватар удалён')
    } catch (requestError) { setError(requestError.message) } finally { setSaving(false) }
  }

  const signOut = () => { logout(); navigate('/login') }

  return <div className="page profile-page">
    <PageHeader eyebrow="Учётная запись" title="Профиль" />
    <ErrorNotice message={error}/>
    {success && <div className="notice notice-success">{success}</div>}

    <section className="profile-grid">
      <article className="panel profile-overview">
        <div className="profile-avatar-wrap">
          <span className="profile-avatar">{user?.avatarData
            ? <img src={user.avatarData} alt="Аватар пользователя" />
            : user?.displayName?.slice(0, 1)}</span>
          <label className="avatar-upload" title="Загрузить аватар"><Camera size={16}/><input type="file" accept="image/png,image/jpeg,image/webp" onChange={uploadAvatar} disabled={saving}/></label>
        </div>
        <div><h2>{user?.displayName}</h2><p>{user?.email}</p><small>{user?.roles?.map((role) => roleNames[role] || role).join(' · ')}</small></div>
        {user?.avatarData && <button className="text-button danger" type="button" onClick={removeAvatar}><Trash2 size={15}/> Удалить фото</button>}
      </article>

      <article className="panel profile-edit-card">
        <header className="panel-header"><div><span className="eyebrow">Личные данные</span><h2>Имя и аватар</h2></div><UserRound size={20}/></header>
        <form className="stack-form" onSubmit={saveName}>
          <label><span>Отображаемое имя</span><input value={displayName} onChange={(event) => setDisplayName(event.target.value)} minLength={2} maxLength={120} required /></label>
          <label><span>Email</span><div className="readonly-field"><Mail size={16}/>{user?.email}</div></label>
          <button className="primary-button" disabled={saving || displayName.trim() === user?.displayName}><Save size={16}/> Сохранить имя</button>
        </form>
      </article>

      <article className="panel profile-password-card">
        <header className="panel-header"><div><span className="eyebrow">Безопасность</span><h2>Изменить пароль</h2></div><KeyRound size={20}/></header>
        <form className="stack-form" onSubmit={changePassword}>
          <label><span>Текущий пароль</span><input type="password" value={passwords.currentPassword} onChange={(event) => setPasswords({ ...passwords, currentPassword: event.target.value })} required /></label>
          <label><span>Новый пароль</span><input type="password" value={passwords.newPassword} onChange={(event) => setPasswords({ ...passwords, newPassword: event.target.value })} minLength={8} required /></label>
          <label><span>Повторите новый пароль</span><input type="password" value={passwords.confirmation} onChange={(event) => setPasswords({ ...passwords, confirmation: event.target.value })} minLength={8} required /></label>
          <button className="primary-button" disabled={saving}><ShieldCheck size={16}/> Обновить пароль</button>
        </form>
        <button className="text-button profile-logout" type="button" onClick={signOut}><LogOut size={16}/> Выйти из профиля</button>
      </article>
    </section>
  </div>
}
