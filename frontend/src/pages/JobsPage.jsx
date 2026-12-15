import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import client from '../api/client'
import { useWorkspace } from '../context/WorkspaceContext.jsx'

export default function JobsPage() {
  const { openJobModal, refreshKey } = useWorkspace()
  const navigate = useNavigate()
  const [jobs, setJobs] = useState(null)

  useEffect(() => {
    client.get('/jobs', { params: { size: 20 } }).then((response) => setJobs(response.data.content))
  }, [refreshKey])

  return (
    <div className="stack">
      <div className="page-head">
        <div>
          <h2>Open roles</h2>
          <p className="muted">Create a job in a popup, then ask the assistant who to review first.</p>
        </div>
        <button className="primary" onClick={openJobModal}>Create job</button>
      </div>
      {!jobs && <div className="skeleton-card" />}
      {jobs && jobs.length === 0 && <p className="muted">No jobs yet. Create the first opening.</p>}
      <div className="job-grid">
        {(jobs || []).map((job) => (
          <article className="card job-card rise" key={job.id}>
            <div className="card-head">
              <span className="pill">{job.status}</span>
              <span className="muted">{job.location}</span>
            </div>
            <h3>{job.title}</h3>
            <p className="muted">{job.employmentType?.replace('_', ' ')} · {job.minExperience}+ years</p>
            <p className="muted">Posted {job.createdAt ? new Date(job.createdAt).toLocaleString() : 'just now'}</p>
            <div className="chip-row">
              {job.requiredSkills.map((skill) => <span className="chip active" key={skill}>{skill}</span>)}
            </div>
            <div className="job-actions">
              <Link className="secondary" to={`/matching?jobId=${job.id}`}>Match</Link>
              <button className="primary" onClick={() => navigate(`/assistant?q=${encodeURIComponent(`Suggest candidates for ${job.title}`)}`)}>Ask assistant</button>
            </div>
          </article>
        ))}
      </div>
    </div>
  )
}
