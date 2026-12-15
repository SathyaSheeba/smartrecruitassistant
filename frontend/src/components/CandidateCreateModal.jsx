import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import client from '../api/client'
import { useWorkspace } from '../context/WorkspaceContext.jsx'

const emptyForm = {
  fullName: '',
  email: '',
  location: '',
  experienceYears: 2,
  skills: [],
  summary: '',
  consentToContact: true
}

export default function CandidateCreateModal() {
  const { candidateModalOpen, closeCandidateModal, showToast, bumpRefresh } = useWorkspace()
  const navigate = useNavigate()
  const [form, setForm] = useState(emptyForm)
  const [skills, setSkills] = useState([])
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (!candidateModalOpen) return
    client.get('/skills').then((response) => setSkills(response.data)).catch(() => setSkills([]))
  }, [candidateModalOpen])

  if (!candidateModalOpen) return null

  function update(key, value) {
    setForm((current) => ({ ...current, [key]: value }))
  }

  function toggleSkill(skill) {
    setForm((current) => ({
      ...current,
      skills: current.skills.includes(skill) ? current.skills.filter((item) => item !== skill) : [...current.skills, skill]
    }))
  }

  async function onSubmit(event) {
    event.preventDefault()
    setError('')
    setBusy(true)
    try {
      const { data } = await client.post('/candidates', {
        ...form,
        experienceYears: Number(form.experienceYears)
      })
      setForm(emptyForm)
      closeCandidateModal()
      bumpRefresh()
      showToast(`${data.fullName} was added. Matching data will retrain.`)
      navigate(`/candidates/${data.id}`)
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to save candidate')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="modal-backdrop" onClick={closeCandidateModal}>
      <form className="modal-card rise" onClick={(event) => event.stopPropagation()} onSubmit={onSubmit}>
        <div className="modal-head">
          <div>
            <span className="pill">Talent pool</span>
            <h2>Add candidate</h2>
            <p className="muted">Save the profile now and review the resume later.</p>
          </div>
          <button className="icon-btn" type="button" onClick={closeCandidateModal} aria-label="Close candidate popup">×</button>
        </div>
        {error && <div className="error">{error}</div>}
        <div className="modal-grid">
          <label>Full name<input value={form.fullName} onChange={(e) => update('fullName', e.target.value)} required /></label>
          <label>Email<input type="email" value={form.email} onChange={(e) => update('email', e.target.value)} required /></label>
          <label>Location<input value={form.location} onChange={(e) => update('location', e.target.value)} /></label>
          <label>Experience years<input type="number" min="0" step="0.5" value={form.experienceYears} onChange={(e) => update('experienceYears', e.target.value)} /></label>
        </div>
        <label>Summary<textarea value={form.summary} onChange={(e) => update('summary', e.target.value)} /></label>
        <div>
          <span className="field-label">Skills</span>
          <div className="chip-row">
            {skills.map((skill) => (
              <button type="button" key={skill} className={form.skills.includes(skill) ? 'chip active' : 'chip'} onClick={() => toggleSkill(skill)}>
                {skill}
              </button>
            ))}
          </div>
        </div>
        <label className="check"><input type="checkbox" checked={form.consentToContact} onChange={(e) => update('consentToContact', e.target.checked)} /> Candidate consented to contact</label>
        <div className="modal-actions">
          <button className="secondary" type="button" onClick={closeCandidateModal}>Cancel</button>
          <button className="primary" type="submit" disabled={busy || form.skills.length === 0}>{busy ? 'Saving...' : 'Save candidate'}</button>
        </div>
      </form>
    </div>
  )
}
