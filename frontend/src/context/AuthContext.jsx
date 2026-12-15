import { createContext, useContext, useMemo, useState } from 'react'
import client from '../api/client'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => {
    const raw = localStorage.getItem('sra_user')
    return raw ? JSON.parse(raw) : null
  })

  const value = useMemo(() => ({
    user,
    async login(email, password) {
      const { data } = await client.post('/auth/login', { email, password })
      localStorage.setItem('sra_token', data.token)
      localStorage.setItem('sra_user', JSON.stringify(data))
      setUser(data)
      return data
    },
    logout() {
      localStorage.removeItem('sra_token')
      localStorage.removeItem('sra_user')
      setUser(null)
    }
  }), [user])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  return useContext(AuthContext)
}
