import { useEffect, useMemo, useState } from 'react'
import client from '../api/client'
import EChart from '../components/EChart.jsx'

export default function InsightsPage() {
  const [insights, setInsights] = useState(null)
  const [model, setModel] = useState(null)
  const [error, setError] = useState('')

  useEffect(() => {
    Promise.all([
      client.get('/dashboard/insights'),
      client.get('/ml/status')
    ]).then(([insightsResponse, modelResponse]) => {
      setInsights(insightsResponse.data)
      setModel(modelResponse.data)
    }).catch((err) => setError(err.response?.data?.message || 'Unable to load insights'))
  }, [])

  const dropOption = useMemo(() => {
    if (!insights) return {}
    return {
      series: [{
        type: 'gauge',
        startAngle: 210,
        endAngle: -30,
        min: 0,
        max: 100,
        progress: { show: true, width: 14, itemStyle: { color: '#2f6bff' } },
        axisLine: { lineStyle: { width: 14, color: [[1, '#e8eefc']] } },
        pointer: { show: false },
        axisTick: { show: false },
        splitLine: { show: false },
        axisLabel: { show: false },
        detail: { formatter: '{value}%', fontSize: 22, offsetCenter: [0, '8%'] },
        data: [{ value: insights.dropOff.dropPercent || 0 }]
      }]
    }
  }, [insights])

  if (error) return <div className="card error">{error}</div>
  if (!insights || !model) return <div className="card skeleton-card tall" />

  return (
    <div className="stack">
      <div className="analytics-grid">
        <div className="card rise">
          <h2>Pipeline drop-off</h2>
          <p>{insights.dropOff.explanation}</p>
          <p>Drop from {insights.dropOff.from} to {insights.dropOff.to}: <strong>{insights.dropOff.dropPercent}%</strong></p>
          <EChart option={dropOption} height={220} />
        </div>
        <div className="card rise delay-1">
          <h2>Matching model status</h2>
          <p>Runtime: {model.usingUpdatedModel ? 'Retrained ONNX model loaded' : 'Seed ONNX model'}</p>
          <p>Model file: {model.model}</p>
          <p>{model.algorithm}</p>
          <p>Last retrain reason: <strong>{model.lastRetrainReason || 'startup'}</strong></p>
          {model.trainedAt && <p>Trained at {new Date(model.trainedAt).toLocaleString()} on {model.trainingRows} rows. F1 {model.f1}</p>}
          <p>Recruiter feedback rows: {model.feedbackRows}</p>
          {model.lastRetrainError && <p className="error">{model.lastRetrainError}</p>}
          <p className="note">{model.note}</p>
        </div>
      </div>
    </div>
  )
}
