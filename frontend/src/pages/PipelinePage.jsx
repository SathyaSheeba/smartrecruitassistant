import { useEffect, useMemo, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import client from '../api/client'
import { useWorkspace } from '../context/WorkspaceContext.jsx'

const stages = [
  { id: 'APPLIED', label: 'Applied', tone: 'slate' },
  { id: 'SCREENING', label: 'Initial screen', tone: 'blue' },
  { id: 'SHORTLISTED', label: 'Shortlisted', tone: 'teal' },
  { id: 'INTERVIEW', label: 'Interview', tone: 'amber' },
  { id: 'SELECTED', label: 'Selected', tone: 'green' },
  { id: 'REJECTED', label: 'Rejected', tone: 'rose' },
  { id: 'WITHDRAWN', label: 'Withdrawn', tone: 'slate' }
]

function initials(name) {
  return (name || '?').split(' ').filter(Boolean).slice(0, 2).map((part) => part[0]).join('').toUpperCase()
}

function when(value) {
  return value ? new Date(value).toLocaleDateString() : 'Just now'
}

function sourceLabel(source) {
  return String(source || 'Recruiter').replaceAll('_', ' ').toLowerCase().replace(/^\w/, (letter) => letter.toUpperCase())
}

export default function PipelinePage() {
  const navigate = useNavigate()
  const { showToast } = useWorkspace()
  const [applications, setApplications] = useState([])
  const [jobs, setJobs] = useState([])
  const [outbox, setOutbox] = useState([])
  const [jobId, setJobId] = useState('')
  const [stageFilter, setStageFilter] = useState('ALL')
  const [query, setQuery] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  function load() {
    setLoading(true)
    Promise.all([
      client.get('/applications'),
      client.get('/jobs', { params: { size: 50 } }),
      client.get('/email-assistant/outbox')
    ]).then(([applicationResponse, jobResponse, emailResponse]) => {
      setApplications(applicationResponse.data)
      setJobs(jobResponse.data.content || [])
      setOutbox(emailResponse.data || [])
      setError('')
    }).catch((err) => setError(err.response?.data?.message || 'Unable to load the pipeline'))
      .finally(() => setLoading(false))
  }

  useEffect(() => { load() }, [])

  const sentByApplication = useMemo(() => {
    const map = new Map()
    outbox.filter((item) => item.status === 'SENT' && item.applicationId).forEach((item) => {
      if (!map.has(item.applicationId)) map.set(item.applicationId, item)
    })
    return map
  }, [outbox])

  const visible = useMemo(() => applications.filter((item) => {
    if (jobId && String(item.jobId) !== String(jobId)) return false
    if (stageFilter !== 'ALL' && item.status !== stageFilter) return false
    const haystack = `${item.candidateName} ${item.candidateEmail || ''} ${item.jobTitle}`.toLowerCase()
    return haystack.includes(query.trim().toLowerCase())
  }), [applications, jobId, query, stageFilter])

  const boardStages = useMemo(() => {
    if (stageFilter !== 'ALL') return stages.filter((stage) => stage.id === stageFilter)
    return stages.filter((stage) => stage.id !== 'WITHDRAWN' || applications.some((item) => item.status === 'WITHDRAWN'))
  }, [applications, stageFilter])

  const counts = {
    total: applications.filter((item) => !jobId || String(item.jobId) === String(jobId)).length,
    screening: applications.filter((item) => item.status === 'SCREENING' && (!jobId || String(item.jobId) === String(jobId))).length,
    pendingMail: applications.filter((item) => item.status === 'SCREENING' && !sentByApplication.has(item.id) && (!jobId || String(item.jobId) === String(jobId))).length,
    interview: applications.filter((item) => item.status === 'INTERVIEW' && (!jobId || String(item.jobId) === String(jobId))).length,
    emailed: applications.filter((item) => sentByApplication.has(item.id) && (!jobId || String(item.jobId) === String(jobId))).length
  }

  async function updateStatus(id, status) {
    try {
      await client.patch(`/applications/${id}/status`, { status, notes: `Moved to ${status}` })
      showToast(`Moved to ${stages.find((stage) => stage.id === status)?.label || status}`)
      load()
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to move this candidate')
    }
  }

  return (
    <div className="pipeline-page">
      <div className="pipeline-hero">
        <div>
          <span className="pill soft">Pipeline</span>
          <h2>Hiring board</h2>
          <p className="muted">Review every stage, open a candidate, and move people without leaving the board.</p>
        </div>
        <div className="pipeline-hero-actions">
          <button className="secondary" onClick={() => navigate('/email-assistant')}>Email assistant</button>
          <button className="primary" onClick={() => navigate('/matching')}>Review matches</button>
        </div>
      </div>

      <section className="pipeline-kpis">
        <button type="button" className={stageFilter === 'ALL' ? 'pipeline-kpi active' : 'pipeline-kpi'} onClick={() => setStageFilter('ALL')}>
          <span>In pipeline</span><strong>{counts.total}</strong><small>All visible roles</small>
        </button>
        <button type="button" className={stageFilter === 'SCREENING' ? 'pipeline-kpi active' : 'pipeline-kpi'} onClick={() => setStageFilter('SCREENING')}>
          <span>Initial screen</span><strong>{counts.screening}</strong><small>{counts.pendingMail} invites still pending</small>
        </button>
        <button type="button" className={stageFilter === 'INTERVIEW' ? 'pipeline-kpi active' : 'pipeline-kpi'} onClick={() => setStageFilter('INTERVIEW')}>
          <span>Interview</span><strong>{counts.interview}</strong><small>Active conversations</small>
        </button>
        <div className="pipeline-kpi">
          <span>Invites sent</span><strong>{counts.emailed}</strong><small>Screening emails delivered</small>
        </div>
      </section>

      <section className="pipeline-toolbar">
        <label className="search-wrap">
          <input className="search" placeholder="Search candidate, email or job" value={query} onChange={(e) => setQuery(e.target.value)} />
        </label>
        <select value={jobId} onChange={(e) => setJobId(e.target.value)}>
          <option value="">All jobs</option>
          {jobs.map((job) => <option key={job.id} value={job.id}>{job.title}</option>)}
        </select>
      </section>

      <div className="pipeline-stage-row">
        <button type="button" className={stageFilter === 'ALL' ? 'chip active' : 'chip'} onClick={() => setStageFilter('ALL')}>All stages</button>
        {stages.map((stage) => {
          const count = applications.filter((item) => item.status === stage.id && (!jobId || String(item.jobId) === String(jobId))).length
          if (stage.id === 'WITHDRAWN' && count === 0 && stageFilter !== 'WITHDRAWN') return null
          return (
            <button
              key={stage.id}
              type="button"
              className={stageFilter === stage.id ? 'chip active' : 'chip'}
              onClick={() => setStageFilter(stage.id)}
            >
              {stage.label} {count}
            </button>
          )
        })}
      </div>

      {error && <div className="error">{error}</div>}
      {loading && <div className="skeleton-card tall" />}

      {!loading && (
        <div className={stageFilter === 'ALL' ? 'pipeline-board' : 'pipeline-board focused'}>
          {boardStages.map((stage) => {
            const items = visible.filter((item) => item.status === stage.id)
            return (
              <section className={`pipeline-column tone-${stage.tone}${stage.id === 'INTERVIEW' ? ' content-width' : ''}`} key={stage.id}>
                <header>
                  <strong>{stage.label}</strong>
                  <span>{items.length}</span>
                </header>
                <div className="pipeline-column-body">
                  {items.length === 0 && <p className="pipeline-empty">No candidates in this stage</p>}
                  {items.map((item) => {
                    const mail = sentByApplication.get(item.id)
                    return (
                      <article className="pipeline-card" key={item.id}>
                        <div className="pipeline-card-top">
                          <span className="avatar photo">{initials(item.candidateName)}</span>
                          <div>
                            <Link to={`/candidates/${item.candidateId}`}>{item.candidateName}</Link>
                            <small>{item.jobTitle}</small>
                          </div>
                        </div>
                        <div className="pipeline-meta">
                          <span>{sourceLabel(item.source)}</span>
                          <span>{when(item.updatedAt)}</span>
                        </div>
                        <span className={mail ? 'pill green' : item.status === 'SCREENING' ? 'pill amber' : 'pill'}>
                          {mail ? 'Invite sent' : item.status === 'SCREENING' ? 'Invite pending' : 'No invite needed'}
                        </span>
                        <select
                          aria-label={`Move ${item.candidateName}`}
                          value={item.status}
                          onChange={(e) => updateStatus(item.id, e.target.value)}
                        >
                          {stages.map((option) => <option key={option.id} value={option.id}>{option.label}</option>)}
                        </select>
                      </article>
                    )
                  })}
                </div>
              </section>
            )
          })}
        </div>
      )}
    </div>
  )
}
