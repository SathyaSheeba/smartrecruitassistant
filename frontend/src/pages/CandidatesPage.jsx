import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import client from '../api/client'
import { useWorkspace } from '../context/WorkspaceContext.jsx'

export default function CandidatesPage() {
  const [params] = useSearchParams()
  const { openCandidateModal, refreshKey } = useWorkspace()
  const [q, setQ] = useState(params.get('q') || '')
  const [skill, setSkill] = useState('')
  const [location, setLocation] = useState('')
  const [page, setPage] = useState(null)
  const [error, setError] = useState('')

  function load(nextPage = 0) {
    client.get('/candidates', { params: { q, skill, location, page: nextPage, size: 8, sort: 'fullName' } })
      .then((response) => setPage(response.data))
      .catch((err) => setError(err.response?.data?.message || 'Unable to load candidates'))
  }

  useEffect(() => { load(0) }, [refreshKey])

  return (
    <div className="card">
      <div className="page-head">
        <h2>Candidates</h2>
        <button className="primary" onClick={openCandidateModal}>Add candidate</button>
      </div>
      <div className="filters">
        <label className="search-wrap">
          <input className="search" placeholder="Name, email or skill" value={q} onChange={(e) => setQ(e.target.value)} />
        </label>
        <input placeholder="Skill" value={skill} onChange={(e) => setSkill(e.target.value)} />
        <input placeholder="Location" value={location} onChange={(e) => setLocation(e.target.value)} />
        <button className="secondary" onClick={() => load(0)}>Search</button>
      </div>
      {error && <div className="error">{error}</div>}
      {!page && <div className="skeleton-card" />}
      {page && page.content.length === 0 && <p className="muted">No candidates match these filters.</p>}
      <table>
        <thead><tr><th>Name</th><th>Location</th><th>Experience</th><th>Skills</th><th></th></tr></thead>
        <tbody>
          {page?.content?.map((candidate) => (
            <tr key={candidate.id}>
              <td>{candidate.fullName}<div className="muted">{candidate.email}</div></td>
              <td>{candidate.location}</td>
              <td>{candidate.experienceYears} yrs</td>
              <td>{candidate.skills.join(', ')}</td>
              <td><Link to={`/candidates/${candidate.id}`}>Open</Link></td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
