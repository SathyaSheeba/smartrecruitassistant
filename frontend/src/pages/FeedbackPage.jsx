import { useState } from 'react'

export default function FeedbackPage() {
  const [note, setNote] = useState('')
  const [sent, setSent] = useState(false)

  return (
    <form className="card form" onSubmit={(event) => { event.preventDefault(); setSent(true) }}>
      <h2>Feedback</h2>
      <p className="muted">Share what would make recruiter review faster.</p>
      <textarea value={note} onChange={(event) => setNote(event.target.value)} placeholder="Write your feedback" />
      <button className="primary" type="submit">Send feedback</button>
      {sent && <p className="note">Thanks. Your note is saved on this screen for the demo.</p>}
    </form>
  )
}
