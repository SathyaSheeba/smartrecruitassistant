const diagrams = [
  ['Start here', '/architecture/00-start-e2e.png', 'End-to-end runtime: get the code, start MySQL, backend and UI, then open the UI URL.'],
  ['HLD', '/architecture/01-hld-e2e.png', 'End-to-end high-level design: recruiter, UI, API, matching, MySQL and the return path.'],
  ['LLD', '/architecture/02-lld-e2e.png', 'End-to-end low-level design: one request from the click to JWT, service, MySQL and JSON.'],
  ['UI architecture', '/architecture/03-ui-e2e.png', 'End-to-end React UI: login, every route, Axios proxy and screen redraw.'],
  ['Backend architecture', '/architecture/04-backend-e2e.png', 'End-to-end Spring Boot API: security, controllers, services, ONNX, MySQL and JSON.'],
  ['Hiring workflow', '/architecture/05-hiring-e2e.png', 'End-to-end recruiting loop: job, source, match, screen, interview, decision and retrain.']
]

export default function ArchitecturePage() {
  const uiUrl = window.location.origin
  const apiHint = uiUrl.includes(':5174') ? 'http://localhost:8088' : 'http://localhost:8080'

  return (
    <div className="architecture-page">
      <div className="page-head">
        <div>
          <h2>Architecture</h2>
          <p className="muted">Each diagram is a full end-to-end design image. This app is set up to run on Windows. Start the UI from frontend and the API from backend.</p>
        </div>
      </div>

      <div className="kpis architecture-kpis">
        <article className="card">
          <h3>UI</h3>
          <p className="muted">Folder: frontend</p>
          <p>Open {uiUrl}</p>
          <p className="muted">This is the recruiter website.</p>
        </article>
        <article className="card">
          <h3>Backend API</h3>
          <p className="muted">Folder: backend</p>
          <p>Open {`${apiHint}/api/v1`}</p>
          <p className="muted">This is the server. The UI calls it through /api.</p>
        </article>
        <article className="card">
          <h3>Start command</h3>
          <p className="muted">From the project root in PowerShell</p>
          <p><code>.\scripts\start-local.ps1</code></p>
          <p className="muted">Demo: alea@smartrecruit.local / Password123!</p>
        </article>
      </div>

      {diagrams.map(([title, src, caption]) => (
        <section className="card architecture-card" key={title}>
          <h3>{title}</h3>
          <p className="muted">{caption}</p>
          <a href={src} target="_blank" rel="noreferrer">
            <img src={src} alt={`${title} end-to-end design`} className="architecture-diagram" />
          </a>
        </section>
      ))}
    </div>
  )
}
