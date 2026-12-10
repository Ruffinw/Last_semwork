import { createContext, useContext, useEffect, useMemo, useState } from 'react'
import { api } from '../lib/api'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => {
    try { return JSON.parse(sessionStorage.getItem('finwise_session'))?.user || null } catch { return null }
  })
  const [spaceId, setSpaceIdState] = useState(() => sessionStorage.getItem('finwise_space'))

  useEffect(() => {
    const unauthorized = () => setUser(null)
    window.addEventListener('finwise:unauthorized', unauthorized)
    return () => window.removeEventListener('finwise:unauthorized', unauthorized)
  }, [])

  const authenticate = async (mode, form) => {
    const response = await api(`/auth/${mode}`, { method: 'POST', body: form })
    sessionStorage.setItem('finwise_token', response.accessToken)
    sessionStorage.setItem('finwise_session', JSON.stringify({ user: response.user }))
    if (response.defaultSpaceId) {
      sessionStorage.setItem('finwise_space', response.defaultSpaceId)
      setSpaceIdState(response.defaultSpaceId)
    }
    setUser(response.user)
    return response
  }

  const logout = () => {
    sessionStorage.clear()
    setUser(null)
    setSpaceIdState(null)
  }

  const setSpaceId = (id) => {
    sessionStorage.setItem('finwise_space', id)
    setSpaceIdState(id)
  }

  const updateUser = (nextUser) => {
    sessionStorage.setItem('finwise_session', JSON.stringify({ user: nextUser }))
    setUser(nextUser)
  }

  const value = useMemo(() => ({
    user,
    spaceId,
    login: (form) => authenticate('login', form),
    register: (form) => authenticate('register', form),
    logout,
    setSpaceId,
    updateUser,
    isAdmin: user?.roles?.includes('ROLE_ADMIN'),
  }), [user, spaceId])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export const useAuth = () => useContext(AuthContext)

