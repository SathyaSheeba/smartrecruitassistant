import { useEffect, useMemo, useState } from 'react'
import client from '../api/client'
import EChart from '../components/EChart.jsx'

export default function AnalyticsPage() {
  const [data, setData] = useState(null)
  const [error, setError] = useState('')

  useEffect(() => {
    client.get('/dashboard/analytics')
      .then((response) => setData(response.data))
      .catch((err) => setError(err.response?.data?.message || 'Unable to load analytics'))
  }, [])

  const sourceOption = useMemo(() => {
    if (!data) return {}
    const entries = Object.entries(data.sources || {})
    return {
      tooltip: { trigger: 'axis' },
      grid: { left: 36, right: 16, top: 24, bottom: 32 },
      xAxis: { type: 'category', data: entries.map(([source]) => source), axisTick: { show: false } },
      yAxis: { type: 'value', splitLine: { lineStyle: { color: '#eef2f8' } } },
      series: [{
        type: 'bar',
        data: entries.map(([, count]) => count),
        barWidth: 28,
        itemStyle: { color: '#2f6bff', borderRadius: [10, 10, 4, 4] }
      }]
    }
  }, [data])

  const outcomeOption = useMemo(() => {
    if (!data) return {}
    return {
      tooltip: { trigger: 'item' },
      series: [{
        type: 'pie',
        radius: ['48%', '72%'],
        label: { formatter: '{b}: {c}' },
        data: [
          { name: 'Selected', value: data.selected || 0, itemStyle: { color: '#16a34a' } },
          { name: 'Rejected', value: data.rejected || 0, itemStyle: { color: '#e11d48' } },
          { name: 'In process', value: Math.max((data.summary?.totalApplications || 0) - (data.selected || 0) - (data.rejected || 0), 0), itemStyle: { color: '#93c5fd' } }
        ]
      }]
    }
  }, [data])

  if (error) return <div className="card error">{error}</div>
  if (!data) return <div className="card skeleton-card tall" />

  return (
    <div className="stack">
      <section className="card rise">
        <h2>Recruitment analytics</h2>
        <div className="metrics">
          <div className="metric"><span>Candidates</span><strong>{data.summary.totalCandidates}</strong></div>
          <div className="metric"><span>Applications</span><strong>{data.summary.totalApplications}</strong></div>
          <div className="metric"><span>Selected</span><strong>{data.selected}</strong></div>
          <div className="metric"><span>Rejected</span><strong>{data.rejected}</strong></div>
        </div>
      </section>
      <section className="analytics-grid">
        <div className="card rise delay-1">
          <h3>Candidate sources</h3>
          {Object.keys(data.sources || {}).length === 0 ? <p className="muted">No source data yet.</p> : <EChart option={sourceOption} height={260} />}
        </div>
        <div className="card rise delay-2">
          <h3>Hiring outcomes</h3>
          <EChart option={outcomeOption} height={260} />
        </div>
      </section>
    </div>
  )
}
