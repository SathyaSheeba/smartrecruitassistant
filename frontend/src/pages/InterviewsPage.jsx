import { useEffect, useState } from 'react'
import client from '../api/client'

export default function InterviewsPage() {
  const [interviews, setInterviews] = useState([])
  const [applications, setApplications] = useState([])
  const [form, setForm] = useState({ applicationId: '', interviewerName: '', scheduledAt: '' })

  function load() {
    client.get('/interviews').then((response) => setInterviews(response.data))
    client.get('/applications').then((response) => setApplications(response.data))
  }

  useEffect(() => { load() }, [])

  async function schedule(event) {
    event.preventDefault()
    await client.post(`/applications/${form.applicationId}/interviews`, {
      interviewerName: form.interviewerName,
      scheduledAt: new Date(form.scheduledAt).toISOString(),
      durationMinutes: 60,
      mode: 'VIDEO'
    })
    load()
  }

  async function cancel(id) {
    await client.post(`/interviews/${id}/cancel`)
    load()
  }

  return (
    <div className="stack">
      <form className="card form" onSubmit={schedule}>
        <h2>Schedule interview</h2>
        <select value={form.applicationId} onChange={(e) => setForm({ ...form, applicationId: e.target.value })} required>
          <option value="">Select application</option>
          {applications.map((item) => <option key={item.id} value={item.id}>{item.candidateName} · {item.jobTitle}</option>)}
        </select>
        <input placeholder="Interviewer" value={form.interviewerName} onChange={(e) => setForm({ ...form, interviewerName: e.target.value })} required />
        <input type="datetime-local" value={form.scheduledAt} onChange={(e) => setForm({ ...form, scheduledAt: e.target.value })} required />
        <button className="primary" type="submit">Schedule</button>
      </form>
      <div className="card">
        <h2>Interviews</h2>
        {interviews.map((item) => (
          <div className="list-row" key={item.id}>
            <div>
              <strong>{item.candidateName}</strong>
              <div className="muted">{item.jobTitle} · {new Date(item.scheduledAt).toLocaleString()} · {item.status}</div>
            </div>
            {item.status === 'SCHEDULED' && <button className="secondary" onClick={() => cancel(item.id)}>Cancel</button>}
          </div>
        ))}
      </div>
    </div>
  )
}
