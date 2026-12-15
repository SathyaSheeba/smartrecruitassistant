import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import client from '../api/client'
import { useWorkspace } from '../context/WorkspaceContext.jsx'

const emptyForm = {
  title: '',
  description: '',
  location: 'Bengaluru',
  employmentType: 'FULL_TIME',
  minExperience: 3,
  maxExperience: 6,
  requiredSkills: [],
  preferredSkills: []
}

export default function JobCreateModal() {
  const { jobModalOpen, closeJobModal, showToast, bumpRefresh } = useWorkspace()
  const navigate = useNavigate()
  const [form, setForm] = useState(emptyForm)
  const [skills, setSkills] = useState([])
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (!jobModalOpen) return
    client.get('/skills').then((response) => setSkills(response.data)).catch(() => setSkills([]))
  }, [jobModalOpen])

  if (!jobModalOpen) return null

  function update(key, value) {
    setForm((current) => ({ ...current, [key]: value }))
  }

  function toggleSkill(listKey, skill) {
    setForm((current) => {
      const selected = current[listKey]
      return {
        ...current,
        [listKey]: selected.includes(skill) ? selected.filter((item) => item !== skill) : [...selected, skill]
      }
    })
  }

  async function onSubmit(event) {
    event.preventDefault()
    setError('')
    setBusy(true)
    try {
      const { data } = await client.post('/jobs', {
        ...form,
        minExperience: Number(form.minExperience),
        maxExperience: Number(form.maxExperience),
        requiredSkills: form.requiredSkills,
        preferredSkills: form.preferredSkills
      })
      setForm(emptyForm)
      closeJobModal()
      bumpRefresh()
      showToast(`${data.title} is open. The matching model is retraining.`)
      navigate(`/assistant?q=${encodeURIComponent(`Suggest candidates for ${data.title}`)}`)
    } catch (err) {
      setError(err.response?.data?.details?.join(', ') || err.response?.data?.message || 'Unable to create job')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="modal-backdrop" onClick={closeJobModal}>
      <form className="modal-card rise" onClick={(event) => event.stopPropagation()} onSubmit={onSubmit}>
        <div className="modal-head">
          <div>
            <span className="pill soft">New opening</span>
            <h2>Create job</h2>
            <p className="muted">Publish the role, then let the assistant rank matching candidates.</p>
          </div>
          <button className="icon-btn" type="button" onClick={closeJobModal} aria-label="Close job popup">×</button>
        </div>
        {error && <div className="error">{error}</div>}
        <div className="modal-grid">
          <label>Title<input value={form.title} onChange={(e) => update('title', e.target.value)} required placeholder="Frontend Developer" /></label>
          <label>Location<input value={form.location} onChange={(e) => update('location', e.target.value)} /></label>
          <label>Employment type
            <select value={form.employmentType} onChange={(e) => update('employmentType', e.target.value)}>
              <option>FULL_TIME</option>
              <option>CONTRACT</option>
              <option>REMOTE</option>
            </select>
          </label>
          <label>Minimum experience<input type="number" min="0" step="0.5" value={form.minExperience} onChange={(e) => update('minExperience', e.target.value)} /></label>
        </div>
        <label>Description<textarea value={form.description} onChange={(e) => update('description', e.target.value)} required placeholder="What this role needs from a recruiter review." /></label>
        <div>
          <span className="field-label">Required skills</span>
          <div className="chip-row">
            {skills.map((skill) => (
              <button type="button" key={skill} className={form.requiredSkills.includes(skill) ? 'chip active' : 'chip'} onClick={() => toggleSkill('requiredSkills', skill)}>
                {skill}
              </button>
            ))}
          </div>
        </div>
        <div>
          <span className="field-label">Preferred skills</span>
          <div className="chip-row">
            {skills.map((skill) => (
              <button type="button" key={`pref-${skill}`} className={form.preferredSkills.includes(skill) ? 'chip active' : 'chip'} onClick={() => toggleSkill('preferredSkills', skill)}>
                {skill}
              </button>
            ))}
          </div>
        </div>
        <div className="modal-actions">
          <button className="secondary" type="button" onClick={closeJobModal}>Cancel</button>
          <button className="primary" type="submit" disabled={busy || form.requiredSkills.length === 0}>{busy ? 'Saving...' : 'Save job'}</button>
        </div>
      </form>
    </div>
  )
}
