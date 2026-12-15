import { useEffect, useRef, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import client from '../api/client'
import EChart from '../components/EChart.jsx'
import Icon from '../components/Icon.jsx'
import { useAuth } from '../context/AuthContext.jsx'

const starter = {
  role: 'assistant',
  text: 'Hi. I can run the HR desk: jobs, candidates, screening, interviews, follow-ups and pipeline moves. I ask before I change a record.'
}

function chatKey(user) {
  return `sra_assistant_chat_${user?.email || 'guest'}`
}

function loadChat(user) {
  try {
    const raw = localStorage.getItem(chatKey(user))
    const parsed = raw ? JSON.parse(raw) : null
    if (Array.isArray(parsed) && parsed.length) return parsed
  } catch {
    return [starter]
  }
  return [starter]
}

function chartOption(chart) {
  return {
    tooltip: { trigger: 'axis' },
    grid: { left: 36, right: 12, top: 28, bottom: 48 },
    xAxis: { type: 'category', data: chart.labels || [], axisLabel: { rotate: 25, fontSize: 11 } },
    yAxis: { type: 'value', max: 100 },
    series: [{ type: 'bar', data: chart.values || [], itemStyle: { color: '#2f6bff', borderRadius: [8, 8, 0, 0] } }]
  }
}

export default function AssistantPage() {
  const { user } = useAuth()
  const [searchParams, setSearchParams] = useSearchParams()
  const navigate = useNavigate()
  const [question, setQuestion] = useState('')
  const [messages, setMessages] = useState(() => loadChat(user))
  const [asking, setAsking] = useState(false)
  const [llmStatus, setLlmStatus] = useState(null)
  const askedFromQuery = useRef(false)
  const endRef = useRef(null)
  const fileRef = useRef(null)

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [messages, asking])

  useEffect(() => {
    localStorage.setItem(chatKey(user), JSON.stringify(messages.slice(-40)))
  }, [messages, user])

  useEffect(() => {
    client.get('/assistant/status').then((response) => setLlmStatus(response.data)).catch(() => setLlmStatus(null))
  }, [])

  useEffect(() => {
    const prompt = searchParams.get('q')
    if (!prompt || askedFromQuery.current) return
    askedFromQuery.current = true
    ask(prompt)
    setSearchParams({}, { replace: true })
  }, [searchParams])

  function pushAssistant(data) {
    setMessages((current) => [...current, {
      role: 'assistant',
      text: data.answer,
      items: data.items || [],
      options: data.options || [],
      charts: data.charts || []
    }])
  }

  async function ask(text, action) {
    const prompt = (text || question).trim()
    if ((!prompt && !action) || asking) return
    const last = messages[messages.length - 1]
    if (!action && last?.options?.length && /^(yes|yep|do it|post it|go ahead|ok|okay|confirm|schedule it|please schedule|can you schedule\??|reschedule it|please reschedule|cancel it|close it|create it)$/i.test(prompt)) {
      return ask(last.options[0].label, { type: last.options[0].type, payload: last.options[0].payload || {} })
    }
    if (action?.type === 'PROMPT_UPLOAD') {
      fileRef.current?.click()
      setQuestion('')
      return
    }
    setQuestion('')
    setMessages((current) => [...current, { role: 'user', text: prompt || action?.type }])
    setAsking(true)
    try {
      const history = messages
        .filter((message, index) => index > 0 && (message.role === 'user' || message.role === 'assistant'))
        .slice(-6)
        .map((message) => ({ role: message.role, content: message.text }))
      const { data } = await client.post('/assistant/ask', {
        question: prompt || action?.type || 'continue',
        history,
        action: action || null
      })
      pushAssistant(data)
    } catch (err) {
      setMessages((current) => [...current, { role: 'assistant', text: err.response?.data?.message || 'I could not answer that just now. Please try the question again.' }])
    } finally {
      setAsking(false)
    }
  }

  async function uploadChatFile(file) {
    if (!file || asking) return
    setMessages((current) => [...current, { role: 'user', text: `Uploaded ${file.name}` }])
    setAsking(true)
    try {
      const body = new FormData()
      body.append('file', file)
      const { data } = await client.post('/assistant/upload', body)
      pushAssistant(data)
    } catch (err) {
      setMessages((current) => [...current, { role: 'assistant', text: err.response?.data?.message || 'I could not read that file.' }])
    } finally {
      setAsking(false)
      if (fileRef.current) fileRef.current.value = ''
    }
  }

  function clearChat() {
    setMessages([starter])
    localStorage.removeItem(chatKey(user))
  }

  return (
    <div className="stack">
      <section className="card rise assistant-chat">
        <div className="page-head">
          <div>
            <span className="pill soft">AI Assistant</span>
            <h2>Chat</h2>
            <p className="muted">Ask for jobs, candidates, screening, interviews, follow-ups or pipeline moves. I confirm before changing a record.</p>
          </div>
          <div className="chat-head-actions">
            <span className={llmStatus?.ready || llmStatus?.llmReady ? 'pill green' : 'pill'}>
              {llmStatus?.chatModel || 'llama3.2:1b'}
            </span>
            <button className="secondary" type="button" onClick={() => navigate('/initial-screen')}>Initial screen</button>
            <button className="secondary" type="button" onClick={clearChat}>Clear chat</button>
          </div>
        </div>
        <div className="chat-thread">
          {messages.map((message, index) => (
            <div key={`${message.role}-${index}`} className={message.role === 'user' ? 'bubble user' : 'bubble'}>
              <p>{message.text}</p>
              {message.charts?.map((chart) => (
                <div className="chat-chart" key={chart.title}>
                  <strong>{chart.title}</strong>
                  <EChart option={chartOption(chart)} height={220} />
                </div>
              ))}
              {message.items?.length > 0 && (
                <div className="chat-list">
                  {message.items.map((item) => (
                    <button key={`${item.kind}-${item.id}`} className="chat-item" onClick={() => navigate(item.href)}>
                      <span className="avatar photo">{(item.title || '?').slice(0, 1)}</span>
                      <span className="candidate-copy">
                        <strong>{item.title}</strong>
                        <small>{item.subtitle}</small>
                        <small>{item.detail}</small>
                      </span>
                    </button>
                  ))}
                </div>
              )}
              {message.options?.length > 0 && (
                <div className="chip-row">
                  {message.options.map((option) => (
                    <button
                      key={`${option.type}-${option.label}`}
                      className="chip active"
                      type="button"
                      onClick={() => ask(option.label, { type: option.type, payload: option.payload || {} })}
                    >
                      {option.label}
                    </button>
                  ))}
                </div>
              )}
            </div>
          ))}
          {asking && <div className="bubble">...</div>}
          <div ref={endRef} />
        </div>
        <form className="chat-composer" onSubmit={(event) => { event.preventDefault(); ask() }}>
          <button className="icon-btn" type="button" aria-label="Upload a file" onClick={() => fileRef.current?.click()}>
            <Icon name="plus" size={16} />
          </button>
          <input ref={fileRef} className="hidden-file" type="file" accept=".pdf,.docx,.txt" onChange={(event) => uploadChatFile(event.target.files[0])} />
          <input value={question} onChange={(e) => setQuestion(e.target.value)} placeholder="Message the assistant" />
          <button className="primary" type="submit" disabled={asking}><Icon name="spark" size={14} /> {asking ? 'Answering...' : 'Send'}</button>
        </form>
      </section>
    </div>
  )
}
