import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import client from '../api/client'
import { useWorkspace } from '../context/WorkspaceContext.jsx'

export default function EmailAssistantPage() {
  const { showToast } = useWorkspace()
  const [jobs, setJobs] = useState([])
  const [jobId, setJobId] = useState('')
  const [status, setStatus] = useState(null)
  const [queue, setQueue] = useState(null)
  const [outbox, setOutbox] = useState([])
  const [selected, setSelected] = useState(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  function loadJobs() {
    Promise.all([
      client.get('/jobs', { params: { size: 50, status: 'OPEN' } }),
      client.get('/applications')
    ]).then(([jobResponse, applicationResponse]) => {
      const content = jobResponse.data.content || []
      const screeningJob = (applicationResponse.data || []).find((item) => item.status === 'SCREENING')
      setJobs(content)
      if (!jobId) {
        const preferred = content.find((job) => job.id === screeningJob?.jobId) || content[0]
        if (preferred) setJobId(String(preferred.id))
      }
    })
    client.get('/email-assistant/status').then((response) => setStatus(response.data)).catch(() => setStatus(null))
  }

  function loadMail() {
    client.get('/email-assistant/outbox')
      .then((response) => setOutbox(response.data || []))
      .catch((err) => setError(err.response?.data?.message || 'Unable to load the outbox'))
  }

  useEffect(() => { loadJobs(); loadMail() }, [])
  useEffect(() => { if (jobId) check(jobId) }, [jobId])

  async function check(nextJobId = jobId) {
    if (!nextJobId) return
    setError('')
    try {
      const { data } = await client.get(`/email-assistant/jobs/${nextJobId}/check`)
      setQueue(data)
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to check screening emails')
    }
  }

  async function send() {
    if (!jobId) return
    setBusy(true)
    setError('')
    try {
      const { data } = await client.post(`/email-assistant/jobs/${jobId}/send-screening`)
      setQueue(data)
      loadMail()
      loadJobs()
      showToast(data.sentCount ? `Sent ${data.sentCount} screening invites` : 'No new screening emails to send')
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to send screening emails')
    } finally {
      setBusy(false)
    }
  }

  const counts = useMemo(() => ({
    ready: queue?.readyCount || 0,
    sent: queue?.alreadySentCount || 0,
    skipped: queue?.skippedCount || 0
  }), [queue])

  return (
    <div className="stack">
      <div className="page-head pipeline-head">
        <div>
          <span className="pill soft">Email assistant</span>
          <h2>Initial screening mail</h2>
          <p className="muted">After a job is validated, the assistant checks consent, email and screening status, then sends the initial screening invite.</p>
        </div>
        <span className={status?.smtpReady ? 'pill green' : 'pill amber'}>
          {status?.smtpReady ? 'SMTP delivery' : 'Local outbox delivery'}
        </span>
      </div>

      <section className="metrics">
        <div className="metric"><span>Ready to send</span><strong>{counts.ready}</strong><small>Passed the email check</small></div>
        <div className="metric"><span>Already sent</span><strong>{counts.sent}</strong><small>Screening invites</small></div>
        <div className="metric"><span>Skipped</span><strong>{counts.skipped}</strong><small>Consent, email or stage</small></div>
        <div className="metric"><span>Outbox</span><strong>{outbox.length}</strong><small>{status?.note || 'Delivery status'}</small></div>
      </section>

      <section className="card pipeline-toolbar rise">
        <select value={jobId} onChange={(e) => setJobId(e.target.value)}>
          <option value="">Select an open job</option>
          {jobs.map((job) => <option key={job.id} value={job.id}>{job.title}</option>)}
        </select>
        <button className="secondary" type="button" onClick={() => check()} disabled={!jobId}>Check queue</button>
        <button className="primary" type="button" onClick={send} disabled={!jobId || busy}>{busy ? 'Sending...' : 'Send screening emails'}</button>
      </section>

      {error && <div className="error">{error}</div>}

      <div className="email-layout">
        <section className="card rise">
          <h3>Email check</h3>
          <p className="muted">{queue?.note || 'Choose a job to review who can receive the initial screening invite.'}</p>
          {['ready', 'alreadySent', 'skipped'].map((group) => (
            <div className="email-group" key={group}>
              <strong>{group === 'ready' ? 'Ready' : group === 'alreadySent' ? 'Already sent' : 'Skipped'}</strong>
              {(queue?.[group] || []).length === 0 && <p className="muted">None</p>}
              {(queue?.[group] || []).map((item) => (
                <button className="email-row" type="button" key={`${group}-${item.applicationId}`} onClick={() => setSelected(item)}>
                  <span>
                    <strong>{item.candidateName}</strong>
                    <small>{item.email || item.recipient}</small>
                  </span>
                  <small>{item.reason}</small>
                </button>
              ))}
            </div>
          ))}
        </section>

        <section className="card rise delay-1">
          <h3>Message preview</h3>
          {selected ? (
            <div className="email-preview">
              <p><strong>To:</strong> {selected.email || selected.recipient}</p>
              <p><strong>Subject:</strong> {selected.subject || `Initial screening invitation: ${selected.jobTitle}`}</p>
              <pre>{selected.body || selected.reason}</pre>
              {selected.candidateId && <Link className="secondary" to={`/candidates/${selected.candidateId}`}>Open candidate</Link>}
            </div>
          ) : (
            <p className="muted">Select a candidate from the check list to review the screening email.</p>
          )}
        </section>
      </div>

      <section className="card rise delay-2">
        <h3>Sent and skipped mail</h3>
        {outbox.length === 0 && <p className="muted">No screening emails yet. Validate a job, start the initial screen, or send from this page.</p>}
        <div className="email-outbox">
          {outbox.map((item) => (
            <button className="email-row" type="button" key={item.id} onClick={() => setSelected(item)}>
              <span>
                <strong>{item.candidateName}</strong>
                <small>{item.recipient} · {item.jobTitle}</small>
              </span>
              <span className={item.status === 'SENT' ? 'pill green' : item.status === 'FAILED' ? 'pill' : 'pill amber'}>
                {item.status} · {item.deliveryChannel}
              </span>
            </button>
          ))}
        </div>
      </section>
    </div>
  )
}
