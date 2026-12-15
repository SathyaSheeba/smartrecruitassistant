import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import client from '../api/client'

export default function MatchingPage() {
  const [params] = useSearchParams()
  const [jobs, setJobs] = useState([])
  const [jobId, setJobId] = useState(params.get('jobId') || '')
  const [matches, setMatches] = useState([])
  const [rediscovery, setRediscovery] = useState(false)
  const [message, setMessage] = useState('')

  useEffect(() => {
    client.get('/jobs', { params: { size: 50 } }).then((response) => {
      setJobs(response.data.content)
      if (!jobId && response.data.content[0]) setJobId(String(response.data.content[0].id))
    })
  }, [])

  useEffect(() => {
    if (!jobId) return
    const path = rediscovery ? `/jobs/${jobId}/rediscovery` : `/jobs/${jobId}/matches`
    client.get(path).then((response) => setMatches(response.data))
  }, [jobId, rediscovery])

  async function createApplication(candidateId) {
    try {
      await client.post('/applications', { candidateId: Number(candidateId), jobId: Number(jobId), source: 'MATCHING' })
      setMessage('Application created and moved to screening.')
    } catch (err) {
      setMessage(err.response?.data?.message || 'Unable to create application')
    }
  }

  return (
    <div className="card">
      <div className="page-head">
        <h2>Candidate matching</h2>
        <label className="check"><input type="checkbox" checked={rediscovery} onChange={(e) => setRediscovery(e.target.checked)} /> Talent rediscovery only</label>
      </div>
      <select value={jobId} onChange={(e) => setJobId(e.target.value)}>
        {jobs.map((job) => <option key={job.id} value={job.id}>{job.title}</option>)}
      </select>
      {message && <p className="note">{message}</p>}
      {matches.length === 0 && <p className="muted">No matches for this job yet. Candidates need consent and an active profile.</p>}
      {matches.map((match) => (
        <div className="match-card" key={match.candidateId}>
          <div>
            <strong>{match.candidateName}</strong>
            <div className="muted">{match.location} · {match.experienceYears} years</div>
            <p>{match.explanation}</p>
            <p>Matched: {match.matchedSkills.join(', ') || 'none'} · Missing: {match.missingSkills.join(', ') || 'none'}</p>
            {match.previousApplications.length > 0 && <p className="muted">Previous applications: {match.previousApplications.map((item) => `${item.jobTitle} (${item.status})`).join(', ')}</p>}
          </div>
          <div className="match-score">
            <strong>{match.finalScore}%</strong>
            <span>Rule {match.ruleScore}% · ML {Math.round(match.mlProbability * 100)}%</span>
            <button className="secondary" disabled={match.alreadyApplied} onClick={() => createApplication(match.candidateId)}>
              {match.alreadyApplied ? 'Already applied' : 'Create application'}
            </button>
          </div>
        </div>
      ))}
    </div>
  )
}
