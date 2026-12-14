import { ArrowRight, CircleDollarSign, Eye, EyeOff, Sparkles } from 'lucide-react'
import { useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { ErrorNotice, Segmented } from '../components/UI'
import { useAuth } from '../context/AuthContext'

export function LoginPage() {
  const [mode, setMode] = useState('login')
  const [showPassword, setShowPassword] = useState(false)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [form, setForm] = useState({ displayName: '', email: '', password: '' })
  const { login, register } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()

  const update = (key) => (event) => setForm((current) => ({ ...current, [key]: event.target.value }))

  const submit = async (event) => {
    event.preventDefault()
    setLoading(true)
    setError('')
    try {
      const response = mode === 'login' ? await login(form) : await register(form)
      navigate(response.user.roles.includes('ROLE_ADMIN') ? '/admin' : '/')
    } catch (requestError) {
      setError(requestError.message)
    } finally {
      setLoading(false)
    }
  }

  return (
    <main className="auth-page">
      <section className="auth-story">
        <div className="auth-brand"><CircleDollarSign size={24} /><strong>Finwise</strong></div>
        <div className="auth-copy">
          <span className="eyebrow light"><Sparkles size={14} /> Финансы без шума</span>
          <h1>Понимайте деньги.<br />Планируйте спокойнее.</h1>
        </div>
      </section>

      <section className="auth-form-side">
        <div className="auth-form-wrap">
          <Segmented value={mode} onChange={setMode} options={[
            { value: 'login', label: 'Войти' }, { value: 'register', label: 'Создать аккаунт' },
          ]} />
          <header>
            <span className="eyebrow">Личный кабинет</span>
            <h2>{mode === 'login' ? 'Рады видеть снова' : 'Создайте финансовый контур'}</h2>
            <p>{mode === 'login' ? 'Введите данные учётной записи.' : 'Сразу после регистрации будут созданы категории и личное пространство.'}</p>
          </header>

          {location.state?.message && <div className="notice notice-success">{location.state.message}</div>}
          <ErrorNotice message={error} />
          <form onSubmit={submit} className="stack-form">
            {mode === 'register' && (
              <label><span>Ваше имя</span><input value={form.displayName} onChange={update('displayName')} required minLength={2} placeholder="Владислав" /></label>
            )}
            <label><span>Email</span><input type="email" value={form.email} onChange={update('email')} required placeholder="name@example.com" /></label>
            <label>
              <span>Пароль</span>
              <div className="password-field">
                <input type={showPassword ? 'text' : 'password'} value={form.password} onChange={update('password')} required minLength={8} placeholder="Не менее 8 символов" />
                <button type="button" onClick={() => setShowPassword((value) => !value)} aria-label="Показать пароль">
                  {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
                </button>
              </div>
            </label>
            <button className="primary-button wide" disabled={loading}>
              {loading ? 'Проверяем…' : mode === 'login' ? 'Войти в Finwise' : 'Создать пространство'} <ArrowRight size={18} />
            </button>
          </form>

        </div>
      </section>
    </main>
  )
}

