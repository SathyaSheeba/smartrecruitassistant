import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext.jsx'
import { useWorkspace } from '../context/WorkspaceContext.jsx'
import CandidateCreateModal from '../components/CandidateCreateModal.jsx'
import Icon from '../components/Icon.jsx'
import JobCreateModal from '../components/JobCreateModal.jsx'

const links = [
  ['/', 'Dashboard', 'dashboard'],
  ['/jobs', 'Jobs', 'jobs'],
  ['/candidates', 'Candidates', 'candidates'],
  ['/interviews', 'Interview', 'interview'],
  ['/pipeline', 'Pipeline', 'offers'],
  ['/email-assistant', 'Email Assistant', 'mail'],
  ['/initial-screen', 'Initial Screen', 'matching'],
  ['/analytics', 'Analytics', 'analytics'],
  ['/insights', 'AI Insights', 'insights'],
  ['/assistant', 'AI Assistant', 'spark'],
  ['/matching', 'Matching', 'matching'],
  ['/follow-ups', 'Follow-ups', 'follow'],
  ['/architecture', 'Architecture', 'architecture']
]

export default function AppLayout() {
  const { user } = useAuth()
  const { openJobModal, toast } = useWorkspace()
  const navigate = useNavigate()
  const location = useLocation()

  function search(event) {
    if (event.key === 'Enter' && event.target.value.trim()) {
      navigate(`/candidates?q=${encodeURIComponent(event.target.value.trim())}`)
    }
  }

  return (
    <div className="shell">
      <aside className="sidebar">
        <div className="brand">
          <span className="brand-mark"><Icon name="logo" size={22} /></span>
          SmartRecruitAssistant
        </div>
        <label className="search-wrap">
          <Icon name="search" size={16} />
          <input className="search" placeholder="Search here..." onKeyDown={search} />
        </label>
        <nav>
          {links.map(([to, label, icon]) => (
            <NavLink key={to} to={to} end={to === '/'} className={({ isActive }) => isActive ? 'nav-item active' : 'nav-item'}>
              <Icon name={icon} />
              {label}
            </NavLink>
          ))}
        </nav>
        <div className="sidebar-footer">
          <button className="nav-item ghost" onClick={() => navigate('/settings')}><Icon name="settings" /> Setting</button>
          <button className="nav-item ghost" onClick={() => navigate('/feedback')}><Icon name="feedback" /> Feedback</button>
        </div>
      </aside>
      <main className="content">
        <header className="topbar">
          <div>
            <h1>Welcome back, {user?.fullName?.split(' ')[0] || 'Recruiter'} <span>👋</span></h1>
            <p>Ask the assistant, create a job, or review the next candidate together.</p>
          </div>
          <div className="top-actions">
            <button className="icon-btn" onClick={() => navigate('/candidates')} aria-label="Search candidates"><Icon name="user" /></button>
            <button className="icon-btn" onClick={() => navigate('/follow-ups')} aria-label="Follow-up reminders"><Icon name="bell" /></button>
            <button className="secondary" onClick={() => navigate('/assistant')}><Icon name="spark" size={16} /> Ask assistant</button>
            <button className="primary" onClick={openJobModal}><Icon name="plus" size={16} /> Create new jobs</button>
          </div>
        </header>
        <div className="page-stage" key={location.pathname}>
          <Outlet />
        </div>
      </main>
      <JobCreateModal />
      <CandidateCreateModal />
      {toast && <div className="toast rise">{toast}</div>}
    </div>
  )
}
