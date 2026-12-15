import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import client from '../api/client'
import { useWorkspace } from '../context/WorkspaceContext.jsx'

export default function InitialScreenPage() {
  const { showToast } = useWorkspace()
  const [jobs, setJobs] = useState([])
  const [jobId, setJobId] = useState('')
  const [candidates, setCandidates] = useState([])
  const [session, setSession] = useState(null)
  const [answers, setAnswers] = useState({})
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    client.get('/jobs', { params: { size: 50, status: 'OPEN' } }).then(async (response) => {
      const content = response.data.content || []
      setJobs(content)
      for (const job of content) {
        try {
          const queue = await client.get(`/initial-screen/jobs/${job.id}/candidates`)
          if ((queue.data || []).length > 0) {
            setJobId(String(job.id))
            return
          }
        } catch {
          // Keep looking for a job that already has screening candidates.
        }
      }
      if (content[0]) setJobId(String(content[0].id))
    })
  }, [])

  useEffect(() => {
    if (!jobId) return
    client.get(`/initial-screen/jobs/${jobId}/candidates`)
      .then((response) => setCandidates(response.data || []))
      .catch((err) => setError(err.response?.data?.message || 'Unable to load screening candidates'))
  }, [jobId])

  const answered = useMemo(() => (session?.questions || []).filter((item) => (answers[item.index] || item.answer || '').trim().length >= 8).length, [session, answers])

  async function start(candidate) {
    setBusy(true)
    setError('')
    try {
      const { data } = await client.post('/initial-screen/sessions', { jobId: Number(jobId), candidateId: candidate.candidateId })
      setSession(data)
      const next = {}
      data.questions.forEach((item) => { next[item.index] = item.answer || '' })
      setAnswers(next)
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to start the initial screen interview')
    } finally {
      setBusy(false)
    }
  }

  async function saveAnswer(index) {
    if (!session) return
    setBusy(true)
    setError('')
    try {
      const { data } = await client.post(`/initial-screen/sessions/${session.id}/answers`, {
        questionIndex: index,
        answer: answers[index]
      })
      setSession(data)
      showToast('Answer saved')
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to save that answer')
    } finally {
      setBusy(false)
    }
  }

  async function evaluate() {
    if (!session) return
    setBusy(true)
    setError('')
    try {
      for (const question of session.questions) {
        if ((answers[question.index] || '').trim() !== (question.answer || '')) {
          await client.post(`/initial-screen/sessions/${session.id}/answers`, {
            questionIndex: question.index,
            answer: answers[question.index]
          })
        }
      }
      const { data } = await client.post(`/initial-screen/sessions/${session.id}/evaluate`)
      setSession(data)
      const refreshed = await client.get(`/initial-screen/jobs/${jobId}/candidates`)
      setCandidates(refreshed.data || [])
      showToast(`Evaluated ${data.candidateName}: ${data.overallScore}/100`)
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to evaluate this interview')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="stack">
      <div className="pipeline-hero">
        <div>
          <span className="pill soft">Initial screen agent</span>
          <h2>JD and role interview</h2>
          <p className="muted">The agent builds questions from the job description, scores typed answers, and updates the candidate record. A recruiter still decides the next step.</p>
        </div>
      </div>

      <section className="pipeline-toolbar">
        <select value={jobId} onChange={(e) => { setJobId(e.target.value); setSession(null) }}>
          <option value="">Select an open job</option>
          {jobs.map((job) => <option key={job.id} value={job.id}>{job.title}</option>)}
        </select>
        <span className="muted">{candidates.length} candidates in initial screen</span>
      </section>

      {error && <div className="error">{error}</div>}

      <div className="screen-layout">
        <section className="card rise">
          <h3>Screening queue</h3>
          {candidates.length === 0 && <p className="muted">No candidates are in the initial screen for this job. Start screening from Matching or the assistant first.</p>}
          <div className="screen-list">
            {candidates.map((candidate) => (
              <button
                key={candidate.applicationId}
                className={session?.candidateId === candidate.candidateId ? 'candidate-row selected' : 'candidate-row'}
                onClick={() => start(candidate)}
                disabled={busy}
              >
                <span className="avatar photo">{candidate.candidateName.slice(0, 1)}</span>
                <span className="candidate-copy">
                  <strong>{candidate.candidateName}</strong>
                  <small>{candidate.email}</small>
                  <small>{candidate.recommendation ? `${candidate.recommendation} · ${candidate.overallScore}/100` : 'Ready for typed interview'}</small>
                </span>
              </button>
            ))}
          </div>
        </section>

        <section className="card rise delay-1">
          {!session && <p className="muted">Select a screening candidate to start the JD-based interview.</p>}
          {session && (
            <>
              <div className="page-head">
                <div>
                  <h3>{session.candidateName}</h3>
                  <p className="muted">{session.jobTitle} · {answered}/{session.questionCount} answers ready</p>
                </div>
                {session.recommendation && <span className={session.recommendation === 'STRONG' ? 'pill green' : 'pill amber'}>{session.recommendation} · {session.overallScore}/100</span>}
              </div>
              {(session.questions || []).map((question) => (
                <div className="screen-question" key={question.index}>
                  <strong>Q{question.index + 1}. {question.prompt}</strong>
                  <small className="muted">Skill focus: {question.skill}</small>
                  <textarea
                    value={answers[question.index] || ''}
                    onChange={(e) => setAnswers({ ...answers, [question.index]: e.target.value })}
                    placeholder="Type the candidate answer"
                    disabled={session.status === 'EVALUATED'}
                  />
                  {session.status !== 'EVALUATED' && (
                    <button className="secondary" type="button" disabled={busy} onClick={() => saveAnswer(question.index)}>Save answer</button>
                  )}
                  {question.evaluation && <p>{question.score}/100 · {question.evaluation}</p>}
                </div>
              ))}
              {session.status !== 'EVALUATED' && (
                <button className="primary" type="button" disabled={busy} onClick={evaluate}>Evaluate answers and update candidate</button>
              )}
              {session.summary && <p>{session.summary}</p>}
              {session.candidateSummary && <p className="muted">Candidate record: {session.candidateSummary}</p>}
              <Link className="secondary" to={`/candidates/${session.candidateId}`}>Open updated candidate profile</Link>
            </>
          )}
        </section>
      </div>
    </div>
  )
}
