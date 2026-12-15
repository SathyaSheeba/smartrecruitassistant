import { useEffect, useMemo, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import client from '../api/client'
import EChart from '../components/EChart.jsx'

export default function CandidateProfilePage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const [insight, setInsight] = useState(null)
  const [preview, setPreview] = useState(null)
  const [screens, setScreens] = useState([])
  const [error, setError] = useState('')

  useEffect(() => {
    client.get(`/candidates/${id}/insight`)
      .then((response) => setInsight(response.data))
      .catch((err) => setError(err.response?.data?.message || 'Unable to load profile'))
    client.get(`/initial-screen/candidates/${id}`)
      .then((response) => setScreens(response.data || []))
      .catch(() => setScreens([]))
  }, [id])

  async function upload(event) {
    const file = event.target.files[0]
    if (!file) return
    const body = new FormData()
    body.append('file', file)
    try {
      const { data } = await client.post(`/candidates/${id}/resume`, body)
      setPreview(data)
    } catch (err) {
      setError(err.response?.data?.message || 'Resume upload failed')
    }
  }

  const skillOption = useMemo(() => {
    const levels = insight?.skillLevels || []
    return {
      tooltip: {},
      radar: {
        indicator: levels.map((item) => ({ name: item.skill, max: 5 })),
        splitArea: { areaStyle: { color: ['#f7f9ff', '#eef3ff'] } }
      },
      series: [{
        type: 'radar',
        data: [{ value: levels.map((item) => item.level), name: 'Skill level', areaStyle: { color: 'rgba(47,107,255,0.18)' }, lineStyle: { color: '#2f6bff' } }]
      }]
    }
  }, [insight])

  const matchOption = useMemo(() => {
    const matches = insight?.roleMatches || []
    return {
      tooltip: { trigger: 'axis' },
      grid: { left: 40, right: 12, top: 24, bottom: 56 },
      xAxis: { type: 'category', data: matches.map((item) => item.jobTitle), axisLabel: { rotate: 20, fontSize: 11 } },
      yAxis: { type: 'value', max: 100 },
      series: [{ type: 'bar', data: matches.map((item) => item.score), itemStyle: { color: '#ff9900', borderRadius: [8, 8, 0, 0] } }]
    }
  }, [insight])

  const roundOption = useMemo(() => {
    const rounds = insight?.roundCounts || []
    return {
      tooltip: { trigger: 'item' },
      series: [{
        type: 'pie',
        radius: ['48%', '72%'],
        data: rounds.map((item) => ({ name: item.round, value: item.count })),
        label: { formatter: '{b}' }
      }]
    }
  }, [insight])

  if (error) return <div className="error">{error}</div>
  if (!insight) return <div className="card skeleton-card tall" />

  const journey = insight.journey
  const candidate = journey.candidate
  const selectedRounds = journey.rounds.filter((round) => round.toStatus === 'SELECTED').length

  return (
    <div className="stack">
      <section className="card rise profile-hero">
        <div className="profile-hero-main">
          <span className="avatar photo profile-avatar">{candidate.fullName.slice(0, 1)}</span>
          <div>
            <span className="pill soft">{journey.currentRound}</span>
            <h2>{candidate.fullName}</h2>
            <p className="muted">{candidate.email} · {candidate.location} · {candidate.experienceYears} years</p>
            <p>{candidate.summary}</p>
          </div>
        </div>
        <div className="profile-actions">
          <button className="secondary" type="button" onClick={() => navigate(`/assistant?q=${encodeURIComponent(`Show history for ${candidate.fullName}`)}`)}>Ask assistant</button>
          <Link className="primary profile-link" to="/candidates">Back to candidates</Link>
        </div>
      </section>

      <section className="metrics">
        <div className="metric"><span>Best role match</span><strong>{insight.bestJobScore == null ? '—' : `${Number(insight.bestJobScore).toFixed(0)}%`}</strong><small>{insight.bestJobTitle || 'No open role'}</small></div>
        <div className="metric"><span>Skills mapped</span><strong>{insight.skillLevels.length}</strong><small>Level 1 to 5</small></div>
        <div className="metric"><span>Interview rounds</span><strong>{journey.interviews.length}</strong><small>{selectedRounds} selected</small></div>
        <div className="metric"><span>Consent</span><strong>{candidate.consentToContact ? 'Yes' : 'No'}</strong><small>{candidate.contactPreference}</small></div>
      </section>

      <section className="profile-grid">
        <div className="card rise">
          <h3>Skill level map</h3>
          {insight.skillLevels.length === 0 ? <p className="muted">No skills recorded yet.</p> : <EChart option={skillOption} height={280} />}
          <div className="skill-map">
            {insight.skillLevels.map((item) => (
              <div className="skill-level" key={item.skill}>
                <div>
                  <strong>{item.skill}</strong>
                  <small>{item.label}{item.requiredByBestJob ? ' · needed by best role' : ''}</small>
                </div>
                <div className="skill-bars">
                  {[1, 2, 3, 4, 5].map((level) => <span key={level} className={level <= item.level ? 'on' : ''} />)}
                </div>
              </div>
            ))}
          </div>
        </div>
        <div className="card rise delay-1">
          <h3>Role match</h3>
          {insight.roleMatches.length === 0 ? <p className="muted">No open jobs to compare.</p> : <EChart option={matchOption} height={280} />}
          <div className="chip-row">
            {(insight.roleMatches[0]?.matchedSkills || []).map((skill) => <span className="chip active" key={skill}>{skill}</span>)}
          </div>
        </div>
      </section>

      <section className="profile-grid">
        <div className="card rise">
          <h3>Interview round mix</h3>
          {insight.roundCounts.length === 0 ? <p className="muted">No hiring rounds recorded yet.</p> : <EChart option={roundOption} height={260} />}
        </div>
        <div className="card rise delay-1">
          <h3>Rounds selected</h3>
          {journey.rounds.length === 0 && <p className="muted">No hiring rounds recorded yet.</p>}
          {journey.rounds.map((round, index) => (
            <div className="round-row" key={`${round.applicationId}-${index}`}>
              <span className={round.toStatus === 'SELECTED' ? 'pill green' : 'pill'}>{round.roundLabel}</span>
              <div>
                <strong>{round.jobTitle}</strong>
                <div className="muted">{round.fromStatus || 'New'} → {round.toStatus} · {round.notes || 'Status updated'}</div>
              </div>
            </div>
          ))}
        </div>
      </section>

      {screens.length > 0 && (
        <section className="card rise">
          <h3>Initial screen evaluation</h3>
          {screens.map((screen) => (
            <div className="round-row" key={screen.id}>
              <span className={screen.recommendation === 'STRONG' ? 'pill green' : 'pill amber'}>{screen.recommendation || screen.status}</span>
              <div>
                <strong>{screen.jobTitle} · {screen.overallScore == null ? 'Not scored yet' : `${screen.overallScore}/100`}</strong>
                <div className="muted">{screen.summary || 'Typed interview is still in progress.'}</div>
              </div>
            </div>
          ))}
        </section>
      )}

      <section className="card rise delay-2">
        <h3>Interview history</h3>
        {journey.interviews.length === 0 && <p className="muted">No interviews recorded for this candidate.</p>}
        {journey.interviews.map((item) => (
          <div className="round-row" key={item.id}>
            <span className="pill soft">{item.roundName}</span>
            <div>
              <strong>{item.jobTitle} · {item.interviewerName}</strong>
              <div className="muted">{new Date(item.scheduledAt).toLocaleString()} · {item.status}{item.rating ? ` · rating ${item.rating}` : ''}</div>
              {item.feedback && <p>{item.feedback}</p>}
            </div>
          </div>
        ))}
        <label className="upload">Upload resume<input type="file" accept=".pdf,.docx,.txt" onChange={upload} /></label>
        {preview && (
          <div className="preview">
            <h3>Extracted resume preview</h3>
            <p>{preview.note}</p>
            <p>Name: {preview.extractedName}</p>
            <p>Email: {preview.extractedEmail || 'Not found'}</p>
            <p>Experience: {preview.extractedExperience || 'Not found'}</p>
            <p>Skills: {preview.extractedSkills.join(', ') || 'None detected'}</p>
            <pre>{preview.extractedTextPreview}</pre>
          </div>
        )}
      </section>
    </div>
  )
}
