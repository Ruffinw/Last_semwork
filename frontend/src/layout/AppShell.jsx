import {
  BarChart3, Bell, ChevronDown, ChevronRight, CircleDollarSign, LayoutDashboard,
  Menu, ReceiptText, Settings, ShieldCheck, Target, X,
} from 'lucide-react'
import { useEffect, useMemo, useState } from 'react'
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import { api } from '../lib/api'

const regularNavigation = [
  { to: '/', label: 'Обзор', icon: LayoutDashboard, end: true },
  { to: '/transactions', label: 'Операции', icon: ReceiptText },
  { to: '/planning', label: 'Планирование', icon: Target },
  { to: '/analytics', label: 'Аналитика', icon: BarChart3 },
  { to: '/settings', label: 'Пространство', icon: Settings },
]

export function AppShell() {
  const { user, spaceId, setSpaceId, isAdmin } = useAuth()
  const [spaces, setSpaces] = useState([])
  const [notifications, setNotifications] = useState([])
  const [menuOpen, setMenuOpen] = useState(false)
  const navigate = useNavigate()
  const location = useLocation()

  const loadSpaces = async () => {
    const result = await api('/spaces').catch(() => [])
    setSpaces(result)
    if (!spaceId && result[0]) setSpaceId(result[0].id)
  }

  useEffect(() => {
    loadSpaces()
    api('/notifications').then(setNotifications).catch(() => {})
  }, [])

  useEffect(() => {
    if (isAdmin && location.pathname === '/' && spaces.length === 0) navigate('/admin', { replace: true })
  }, [isAdmin, spaces, location.pathname, navigate])

  const currentSpace = useMemo(() => spaces.find((space) => space.id === spaceId) || spaces[0], [spaces, spaceId])
  const unread = notifications.filter((notification) => !notification.read).length
  const adminNavigation = { to: '/admin', label: 'Администрирование', icon: ShieldCheck }
  const nav = isAdmin
    ? (spaces.length === 0 ? [regularNavigation.at(-1), adminNavigation] : [...regularNavigation, adminNavigation])
    : regularNavigation

  return (
    <div className="app-shell">
      <aside className={`sidebar ${menuOpen ? 'open' : ''}`}>
        <div className="brand">
          <span className="brand-mark"><CircleDollarSign size={23} /></span>
          <div><strong>Finwise</strong><small>финансовый контур</small></div>
          <button className="mobile-close" type="button" onClick={() => setMenuOpen(false)}><X /></button>
        </div>

        {spaces.length > 0 && (
          <label className="space-switcher">
            <span>{isAdmin ? 'Админ-доступ' : 'Пространство'}</span>
            <div>
              <select value={currentSpace?.id || ''} onChange={(event) => setSpaceId(event.target.value)}>
                {spaces.map((space) => <option value={space.id} key={space.id}>{space.name}{isAdmin ? ` · ${space.ownerName}` : ''}</option>)}
              </select>
              <ChevronDown size={15} />
            </div>
          </label>
        )}

        <nav className="main-nav">
          {nav.map(({ to, label, icon: Icon, end }) => (
            <NavLink key={to} to={to} end={end} onClick={() => setMenuOpen(false)}>
              <Icon size={18} /><span>{label}</span>
            </NavLink>
          ))}
        </nav>

        <button className="profile-card" type="button" onClick={() => { setMenuOpen(false); navigate('/profile') }}>
          <span className="avatar">{user?.avatarData ? <img src={user.avatarData} alt="" /> : user?.displayName?.slice(0, 1)}</span>
          <div><strong>{user?.displayName}</strong><small>{user?.email}</small></div>
          <ChevronRight size={17} />
        </button>
      </aside>

      <main className="main-area">
        <header className="mobile-bar">
          <button className="icon-button" type="button" aria-label="Открыть меню" onClick={() => setMenuOpen(true)}><Menu /></button>
          <strong>Finwise</strong>
          <button className="icon-button notification-button" type="button" aria-label="Открыть уведомления" onClick={() => navigate('/settings')}>
            <Bell size={20} />{unread > 0 && <span>{unread}</span>}
          </button>
        </header>
        <Outlet context={{ spaces, currentSpace, refreshSpaces: loadSpaces, notifications, setNotifications }} />
      </main>
    </div>
  )
}

