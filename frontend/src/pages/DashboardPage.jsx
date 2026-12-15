import { useEffect, useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import client from '../api/client'
import EChart from '../components/EChart.jsx'
import Icon from '../components/Icon.jsx'

const avatarTones = ['#f3c1b0', '#f0c36d', '#b9d7a8', '#c9c1f0']
const meetTones = ['#34c759', '#2f6bff', '#c084fc', '#fb923c']

export default function DashboardPage() {
  const [data, setData] = useState(null)
  const [error, setError] = useState('')
  const navigate = useNavigate()
  const [ask, setAsk] = useState('')

  useEffect(() => {
    client.get('/dashboard/insights')
      .then((response) => setData(response.data))
      .catch((err) => setError(err.response?.data?.message || 'Unable to load dashboard'))
  }, [])

  const week = useMemo(() => buildWeek(), [])

  const funnel = useMemo(() => {
    if (!data) return []
    return [
      ['Applications', data.funnel.applications || 0],
      ['Shortlisted', (data.funnel.shortlisted || 0) + (data.funnel.interview || 0) + (data.funnel.selected || 0)],
      ['Interviews', (data.funnel.interview || 0) + (data.funnel.selected || 0)],
      ['Offers', data.funnel.selected || 0],
      ['Hires', data.recruitmentStatus.selected || 0]
    ]
  }, [data])

  const progressOption = useMemo(() => ({
    grid: { left: 8, right: 8, top: 18, bottom: 8, containLabel: false },
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', data: funnel.map((item) => item[0]), axisLine: { show: false }, axisTick: { show: false }, axisLabel: { show: false } },
    yAxis: { type: 'value', splitLine: { lineStyle: { color: '#eef2f8' } }, axisLabel: { show: false } },
    series: [
      {
        type: 'bar',
        data: funnel.map((item) => item[1]),
        barWidth: 18,
        itemStyle: {
          borderRadius: [10, 10, 4, 4],
          color: {
            type: 'linear',
            x: 0, y: 0, x2: 0, y2: 1,
            colorStops: [
              { offset: 0, color: '#2f6bff' },
              { offset: 1, color: '#9bb8ff' }
            ]
          }
        }
      },
      {
        type: 'line',
        data: funnel.map((item) => item[1]),
        smooth: true,
        symbolSize: 8,
        lineStyle: { width: 3, color: '#7aa2ff' },
        areaStyle: {
          color: {
            type: 'linear',
            x: 0, y: 0, x2: 0, y2: 1,
            colorStops: [
              { offset: 0, color: 'rgba(122,162,255,0.45)' },
              { offset: 1, color: 'rgba(219,231,255,0.05)' }
            ]
          }
        }
      }
    ]
  }), [funnel])

  const statusOption = useMemo(() => {
    if (!data) return {}
    const parts = [
      ['Screened', data.recruitmentStatus.screened || 0, '#2f6bff'],
      ['Shortlisted', data.funnel.shortlisted || 0, '#86efac'],
      ['Interviewed', data.recruitmentStatus.interviewed || 0, '#f0abfc'],
      ['Selected', data.recruitmentStatus.selected || 0, '#fdba74'],
      ['Rejected', data.recruitmentStatus.rejected || 0, '#fda4af']
    ]
    return {
      tooltip: { trigger: 'item' },
      series: [{
        type: 'pie',
        radius: ['62%', '82%'],
        avoidLabelOverlap: true,
        label: { show: false },
        data: parts.map(([name, value, color]) => ({ name, value, itemStyle: { color } }))
      }]
    }
  }, [data])

  if (error) return <div className="card error">{error}</div>
  if (!data) {
    return (
      <div className="dash">
        <div className="card skeleton-card" />
        <div className="card skeleton-card tall" />
      </div>
    )
  }

  const summary = data.summary

  return (
    <div className="dash">
      <div className="dash-left">
        <section className="card insights-card rise">
          <span className="pill soft"><Icon name="spark" size={14} /> AI Insights</span>
          <h3>Top 3 candidates likely to convert this week</h3>
          {data.topCandidates.length === 0 && <p className="muted">No ranked candidates yet. Open a job and run matching.</p>}
          {data.topCandidates.map((candidate, index) => (
            <button className="candidate-row" key={candidate.candidateId} onClick={() => navigate(`/candidates/${candidate.candidateId}`)}>
              <span className="avatar photo" style={{ background: avatarTones[index % avatarTones.length] }}>
                {candidate.candidateName.slice(0, 1)}
              </span>
              <span className="candidate-copy">
                <strong>{candidate.candidateName}</strong>
                <small>{data.focusJobTitle || candidate.location || 'Open role'}</small>
              </span>
              <strong className="score">{Number(candidate.finalScore).toFixed(1)}%</strong>
              <span className="rank">{index + 1}</span>
            </button>
          ))}
        </section>

        <section className="card interviews-card rise delay-1">
          <div className="card-head">
            <h3><Icon name="video" size={16} /> Upcoming Interviews</h3>
            <button className="more" onClick={() => navigate('/interviews')} aria-label="Open interviews"><Icon name="more" /></button>
          </div>
          <div className="week-strip">
            {week.map((day) => (
              <div key={`${day.label}-${day.date}`} className={day.today ? 'day today' : 'day'}>
                <span>{day.label}</span>
                <strong>{day.date}</strong>
              </div>
            ))}
          </div>
          {data.upcomingInterviews.length === 0 && <p className="muted">No upcoming interviews.</p>}
          {data.upcomingInterviews.map((item, index) => (
            <div className="meet-row" key={item.id}>
              <span className="meet-dot" style={{ borderColor: meetTones[index % meetTones.length] }} />
              <div>
                <strong>Meet with {item.candidateName}</strong>
                <small>{formatRange(item.scheduledAt, item.durationMinutes)}</small>
              </div>
              <span className="meet-app">{item.mode === 'VIDEO' ? 'Video' : 'On-site'}</span>
            </div>
          ))}
        </section>
      </div>

      <div className="dash-right">
        <section className="kpis">
          <Kpi label="Active jobs" value={summary.activeJobs} trend="+3%" tone="up" />
          <Kpi label="Candidates in pipeline" value={summary.totalApplications} trend="-13.3%" tone="down" />
          <Kpi label="Interviewed this week" value={data.interviewedThisWeek ?? summary.scheduledInterviews} trend="+3%" tone="up" />
        </section>

        <section className="card progress-card rise delay-1">
          <div className="card-head">
            <h3><Icon name="analytics" size={16} /> Recruitment Progress</h3>
            <button className="more" onClick={() => navigate('/analytics')} aria-label="Open analytics"><Icon name="more" /></button>
          </div>
          <div className="funnel-labels">
            {funnel.map(([label, value]) => (
              <div key={label}><span>{label}</span><strong>{value}</strong></div>
            ))}
          </div>
          <div className="chart-wrap">
            <EChart option={progressOption} height={210} />
            <div className="chart-chip">{funnel[2]?.[1] || 0} Interviewed · Drop-off: -{data.dropOff.dropPercent}%</div>
          </div>
          <form className="ask-box" onSubmit={(event) => { event.preventDefault(); navigate(`/assistant?q=${encodeURIComponent(ask || 'Why is there a drop-off from shortlisted to interviews?')}`) }}>
            <div className="ask-input">
              <Icon name="spark" size={16} />
              <input value={ask} onChange={(e) => setAsk(e.target.value)} placeholder="Ask why shortlisted candidates drop before interviews" />
            </div>
            <button className="primary" type="submit"><Icon name="spark" size={14} /> Ask assistant</button>
          </form>
        </section>

        <section className="bottom-grid">
          <div className="card rise delay-2">
            <div className="card-head">
              <h3><Icon name="offers" size={16} /> Recruitment Status</h3>
              <button className="more" onClick={() => navigate('/pipeline')} aria-label="Open pipeline"><Icon name="more" /></button>
            </div>
            <div className="status-layout">
              <div className="status-metrics">
                <div>
                  <span>Screened</span>
                  <strong>{data.recruitmentStatus.screened}</strong>
                  <em className="up">+3% this month</em>
                </div>
                <div>
                  <span>Interviewed</span>
                  <strong>{data.recruitmentStatus.interviewed}</strong>
                </div>
              </div>
              <EChart option={statusOption} height={132} />
            </div>
            <p className="efficiency">Recruitment efficiency improved by <strong>+12%</strong> compared to last month.</p>
          </div>

          <div className="card rise delay-2">
            <div className="card-head">
              <h3><Icon name="follow" size={16} /> Recent activity</h3>
              <button className="more" onClick={() => navigate('/follow-ups')} aria-label="Open follow-ups"><Icon name="more" /></button>
            </div>
            {data.recentActivity.length === 0 && <p className="muted">No recent activity yet.</p>}
            {data.recentActivity.slice(0, 4).map((item) => (
              <div className="activity" key={item.id}>
                <div className="activity-top">
                  <span className={item.type?.includes('AI') || item.type?.includes('MATCH') ? 'pill green' : 'pill pink'}>
                    {item.type?.includes('AI') || item.type?.includes('MATCH') ? 'AI Action' : 'Recruiter Action'}
                  </span>
                  <small>{timeAgo(item.createdAt)}</small>
                </div>
                <strong>{item.message}</strong>
              </div>
            ))}
          </div>
        </section>
      </div>
    </div>
  )
}

function Kpi({ label, value, trend, tone }) {
  return (
    <div className="card kpi rise">
      <span>{label}</span>
      <div>
        <strong>{value}</strong>
        <em className={tone}>{trend} this month</em>
      </div>
    </div>
  )
}

function buildWeek() {
  const today = new Date()
  const mondayOffset = (today.getDay() + 6) % 7
  const monday = new Date(today)
  monday.setDate(today.getDate() - mondayOffset)
  return ['M', 'T', 'W', 'T', 'F', 'S'].map((label, index) => {
    const date = new Date(monday)
    date.setDate(monday.getDate() + index)
    return {
      label,
      date: date.getDate(),
      today: date.toDateString() === today.toDateString()
    }
  })
}

function formatRange(value, minutes = 60) {
  const start = new Date(value)
  const end = new Date(start.getTime() + minutes * 60000)
  const opts = { hour: 'numeric', minute: '2-digit' }
  return `${start.toLocaleTimeString([], opts)} to ${end.toLocaleTimeString([], opts)}`
}

function timeAgo(value) {
  const minutes = Math.max(1, Math.round((Date.now() - new Date(value).getTime()) / 60000))
  if (minutes < 60) return `${minutes}m ago`
  const hours = Math.round(minutes / 60)
  if (hours < 24) return `${hours}h ago`
  return `${Math.round(hours / 24)}d ago`
}
