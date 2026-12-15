import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import client from '../api/client'

export default function FollowUpsPage() {
  const [items, setItems] = useState([])
  const [candidates, setCandidates] = useState([])
  const [filter, setFilter] = useState('ALL')
  const [form, setForm] = useState({ candidateId: '', title: '', dueAt: '' })
  const [error, setError] = useState('')

  function load() {
    client.get('/follow-ups').then((response) => setItems(response.data)).catch((err) => setError(err.response?.data?.message || 'Unable to load follow-ups'))
    client.get('/candidates', { params: { size: 50 } }).then((response) => setCandidates(response.data.content))
  }

  useEffect(() => { load() }, [])

  const visible = useMemo(() => items.filter((item) => {
    if (filter === 'PENDING') return item.status === 'PENDING' && !item.overdue
    if (filter === 'OVERDUE') return item.overdue
    if (filter === 'COMPLETED') return item.status === 'COMPLETED'
    return true
  }), [items, filter])

  const counts = {
    pending: items.filter((item) => item.status === 'PENDING' && !item.overdue).length,
    overdue: items.filter((item) => item.overdue).length,
    completed: items.filter((item) => item.status === 'COMPLETED').length
  }

  async function create(event) {
    event.preventDefault()
    setError('')
    try {
      await client.post('/follow-ups', {
        candidateId: Number(form.candidateId),
        title: form.title,
        dueAt: new Date(form.dueAt).toISOString()
      })
      setForm({ candidateId: '', title: '', dueAt: '' })
      load()
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to save follow-up')
    }
  }

  async function complete(id) {
    await client.patch(`/follow-ups/${id}/complete`)
    load()
  }

  return (
    <div className="stack">
      <section className="metrics">
        <div className="metric"><span>Pending</span><strong>{counts.pending}</strong><small>On track</small></div>
        <div className="metric"><span>Overdue</span><strong>{counts.overdue}</strong><small>Needs HR action</small></div>
        <div className="metric"><span>Completed</span><strong>{counts.completed}</strong><small>Closed tasks</small></div>
        <div className="metric"><span>Total</span><strong>{items.length}</strong><small>All follow-ups</small></div>
      </section>

      <form className="card form follow-form rise" onSubmit={create}>
        <div className="page-head">
          <div>
            <span className="pill soft">Follow-ups</span>
            <h2>Create follow-up</h2>
            <p className="muted">Assign the next candidate touchpoint and keep the queue current.</p>
          </div>
        </div>
        <select value={form.candidateId} onChange={(e) => setForm({ ...form, candidateId: e.target.value })} required>
          <option value="">Select candidate</option>
          {candidates.map((item) => <option key={item.id} value={item.id}>{item.fullName}</option>)}
        </select>
        <input placeholder="Task" value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} required />
        <input type="datetime-local" value={form.dueAt} onChange={(e) => setForm({ ...form, dueAt: e.target.value })} required />
        {error && <div className="error">{error}</div>}
        <button className="primary" type="submit">Save follow-up</button>
      </form>

      <section className="card rise delay-1">
        <div className="page-head">
          <div>
            <h2>Follow-up queue</h2>
            <p className="muted">Filter the queue, open the candidate, or close a task.</p>
          </div>
          <div className="chip-row">
            {['ALL', 'PENDING', 'OVERDUE', 'COMPLETED'].map((item) => (
              <button key={item} className={filter === item ? 'chip active' : 'chip'} type="button" onClick={() => setFilter(item)}>{item}</button>
            ))}
          </div>
        </div>
        {visible.length === 0 && <p className="muted">No follow-ups in this view.</p>}
        <div className="follow-list">
          {visible.map((item) => (
            <article className={item.overdue ? 'follow-card overdue' : 'follow-card'} key={item.id}>
              <span className="avatar photo">{item.candidateName.slice(0, 1)}</span>
              <div className="candidate-copy">
                <strong>{item.title}</strong>
                <small><Link to={`/candidates/${item.candidateId}`}>{item.candidateName}</Link> · {item.assignedToName}</small>
                <small>{new Date(item.dueAt).toLocaleString()} · {item.notes || 'No notes'}</small>
              </div>
              <span className={item.overdue ? 'pill pink' : item.status === 'COMPLETED' ? 'pill green' : 'pill'}>
                {item.overdue ? 'OVERDUE' : item.status}
              </span>
              {item.status === 'PENDING' && <button className="secondary" onClick={() => complete(item.id)}>Complete</button>}
            </article>
          ))}
        </div>
      </section>
    </div>
  )
}
