import { useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext.jsx'

export default function SettingsPage() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()

  return (
    <div className="card form">
      <h2>Settings</h2>
      <p className="muted">Signed in as {user?.fullName} · {user?.email}</p>
      <p>Demo account role: {user?.role}</p>
      <button className="primary" onClick={() => { logout(); navigate('/login') }}>Sign out</button>
    </div>
  )
}
