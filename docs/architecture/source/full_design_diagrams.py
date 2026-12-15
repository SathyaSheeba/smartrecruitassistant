#!/usr/bin/env python3
"""Build end-to-end full-design architecture images."""

from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "source" / "full-design"
IMAGES = ROOT / "images"

CSS = """
* { box-sizing: border-box; }
html, body { margin: 0; padding: 0; background: #eef2f8; }
.board {
  width: 1920px;
  min-height: 1280px;
  padding: 36px 40px 32px;
  background:
    radial-gradient(circle at 88% 8%, rgba(255,153,0,0.16), transparent 28%),
    linear-gradient(180deg, #f7f9fc 0%, #eef2f8 100%);
  color: #1f2a44;
  font-family: "Avenir Next", "Segoe UI", Arial, sans-serif;
}
.kicker { letter-spacing: 0.16em; text-transform: uppercase; font-size: 13px; color: #2f6bff; font-weight: 700; }
h1 { margin: 6px 0 8px; font-size: 36px; letter-spacing: -0.03em; }
.lead { margin: 0 0 22px; color: #4b5568; font-size: 16px; max-width: 1400px; }
.row { display: grid; gap: 14px; }
.lanes { grid-template-columns: repeat(4, 1fr); margin-bottom: 16px; }
.lane { background: #fff; border: 1px solid #dbe3f0; border-radius: 18px; padding: 14px 16px; min-height: 86px; }
.lane strong { display: block; font-size: 15px; margin-bottom: 4px; }
.lane span { color: #5b6478; font-size: 13px; line-height: 1.4; }
.flow { grid-template-columns: repeat(5, 1fr); margin-bottom: 16px; }
.step {
  background: #fff;
  border: 1.5px solid #2f6bff;
  border-radius: 18px;
  padding: 14px 14px 12px;
  min-height: 132px;
  position: relative;
}
.step .n {
  display: inline-flex; width: 26px; height: 26px; border-radius: 50%;
  background: #2f6bff; color: #fff; align-items: center; justify-content: center;
  font-size: 13px; font-weight: 700; margin-bottom: 8px;
}
.step.hot { border-color: #ff9900; background: #fff8ee; }
.step.hot .n { background: #ff9900; }
.step h3 { margin: 0 0 6px; font-size: 16px; }
.step p { margin: 0; color: #5b6478; font-size: 13px; line-height: 1.4; }
.arrow-row { display: grid; grid-template-columns: repeat(5, 1fr); gap: 14px; margin: -6px 0 16px; }
.arrow-row span { text-align: center; color: #1f2a44; font-size: 20px; font-weight: 700; }
.panel { background: #fff; border: 1px solid #dbe3f0; border-radius: 20px; padding: 16px 18px; }
.panel h2 { margin: 0 0 12px; font-size: 18px; }
.grid2 { display: grid; grid-template-columns: 1.2fr 0.8fr; gap: 14px; }
.grid3 { display: grid; grid-template-columns: repeat(3, 1fr); gap: 12px; }
.chip {
  background: #f4f7fd; border: 1px solid #dbe3f0; border-radius: 14px; padding: 12px 12px 10px;
}
.chip strong { display: block; margin-bottom: 4px; }
.chip span { color: #5b6478; font-size: 13px; line-height: 1.4; }
.return {
  margin-top: 14px; background: #1f2a44; color: #fff; border-radius: 18px; padding: 14px 18px;
  display: grid; grid-template-columns: 180px 1fr; gap: 12px; align-items: center;
}
.return b { color: #ffb84d; }
.footer { margin-top: 14px; color: #6b7280; font-size: 12px; }
"""


def page(title, kicker, lead, body):
    return f"""<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8"/>
  <title>{title}</title>
  <style>{CSS}</style>
</head>
<body>
  <div class="board">
    <div class="kicker">{kicker}</div>
    <h1>{title}</h1>
    <p class="lead">{lead}</p>
    {body}
    <div class="footer">SmartRecruitAssistant · end-to-end architecture design · 14 December 2026</div>
  </div>
</body>
</html>
"""


DIAGRAMS = {
    "00-start-e2e.html": page(
        "Start here — end-to-end runtime design",
        "Start map",
        "This project is Windows-only. A Windows PC run starts in the project folder, starts MySQL, the backend API and the UI, then the recruiter opens the UI URL. The UI is the website. The backend is the server behind /api.",
        """
        <div class="row lanes">
          <div class="lane"><strong>Project folder</strong><span>smartrecruitassistant\\ holds frontend, backend, MySQL scripts and docs.</span></div>
          <div class="lane"><strong>UI folder</strong><span>frontend\\ is the React website the recruiter opens in the browser.</span></div>
          <div class="lane"><strong>Backend folder</strong><span>backend\\ is Spring Boot. It owns hiring rules and MySQL writes.</span></div>
          <div class="lane"><strong>Open this</strong><span>UI http://localhost:5174 or :5173. API is 8088 or 8080.</span></div>
        </div>
        <div class="row flow">
          <div class="step hot"><div class="n">1</div><h3>Get the code</h3><p>git clone or git pull on Windows, then open the project root in PowerShell.</p></div>
          <div class="step"><div class="n">2</div><h3>Start MySQL</h3><p>Create database smart_recruit_assistant on port 3306.</p></div>
          <div class="step"><div class="n">3</div><h3>Start backend</h3><p>cd backend; mvn spring-boot:run. API on 8080 or 8088.</p></div>
          <div class="step"><div class="n">4</div><h3>Start UI</h3><p>cd frontend; npm run dev. UI on 5173 or 5174.</p></div>
          <div class="step hot"><div class="n">5</div><h3>Open the UI</h3><p>Sign in as alea@smartrecruit.local. Architecture is in the menu.</p></div>
        </div>
        <div class="grid2">
          <div class="panel">
            <h2>End-to-end after login</h2>
            <div class="grid3">
              <div class="chip"><strong>6. Recruiter action</strong><span>Create a job, search a candidate, ask the assistant, or move a pipeline card.</span></div>
              <div class="chip"><strong>7. UI calls /api</strong><span>Axios sends JSON and the JWT token to the backend.</span></div>
              <div class="chip"><strong>8. API reads MySQL</strong><span>Spring Boot validates the token, runs hiring rules, and returns JSON.</span></div>
              <div class="chip"><strong>9. UI redraws</strong><span>Dashboard, jobs, pipeline and assistant show the live records.</span></div>
              <div class="chip"><strong>10. Human decision</strong><span>The recruiter shortlists, interviews, selects or rejects. Models only rank.</span></div>
              <div class="chip"><strong>One command</strong><span>.\\scripts\\start-local.ps1 starts API and UI on Windows and prints the URLs.</span></div>
            </div>
          </div>
          <div class="panel">
            <h2>What each port is</h2>
            <div class="chip"><strong>5173 / 5174</strong><span>React UI. This is the page to open.</span></div>
            <div class="chip" style="margin-top:10px"><strong>8080 / 8088</strong><span>Spring Boot API and Swagger. This is not the recruiter website.</span></div>
            <div class="chip" style="margin-top:10px"><strong>3306</strong><span>MySQL. Hiring records, interviews, follow-ups.</span></div>
            <div class="chip" style="margin-top:10px"><strong>11434</strong><span>Optional Ollama chat model for the assistant.</span></div>
          </div>
        </div>
        <div class="return"><b>Return path</b><span>Browser → UI → /api → Spring Boot → MySQL → JSON → UI screen. The recruiter never opens the database or the API port to do hiring work.</span></div>
        """
    ),
    "01-hld-e2e.html": page(
        "HLD — end-to-end system design",
        "High-level design",
        "HLD shows who uses the product, which programs run, and where data lives. The recruiter stays in the browser. Spring Boot owns the hiring workflow. Ranking models suggest. People decide.",
        """
        <div class="row lanes">
          <div class="lane"><strong>People</strong><span>Recruiter and admin sign in, review matches, and make the hiring decision.</span></div>
          <div class="lane"><strong>UI runtime</strong><span>React + Vite on 5173/5174. Pages, chat, charts, JWT session.</span></div>
          <div class="lane"><strong>API runtime</strong><span>Java 21 Spring Boot on 8080/8088. Controllers, services, ONNX, RAG.</span></div>
          <div class="lane"><strong>Stores</strong><span>MySQL, resume files, optional Ollama or OpenAI.</span></div>
        </div>
        <div class="row flow">
          <div class="step hot"><div class="n">1</div><h3>Recruiter</h3><p>Opens the UI and signs in with the demo recruiter account.</p></div>
          <div class="step"><div class="n">2</div><h3>React UI</h3><p>Shows jobs, candidates, pipeline, interviews, assistant and architecture.</p></div>
          <div class="step"><div class="n">3</div><h3>JWT API</h3><p>/api/v1 checks the token, then runs hiring services.</p></div>
          <div class="step"><div class="n">4</div><h3>Match + AI</h3><p>Rules 60/25/15, ONNX rank, RAG, HR desk, initial screen.</p></div>
          <div class="step hot"><div class="n">5</div><h3>MySQL + files</h3><p>Saves jobs, people, stages, interviews, emails and resumes.</p></div>
        </div>
        <div class="grid2">
          <div class="panel">
            <h2>End-to-end hiring path</h2>
            <div class="grid3">
              <div class="chip"><strong>Post a job</strong><span>UI or assistant saves an OPEN job with the server date.</span></div>
              <div class="chip"><strong>Add candidates</strong><span>Resume upload or form. Consent is stored with the profile.</span></div>
              <div class="chip"><strong>Rank fit</strong><span>MatchingService scores every active candidate for the role.</span></div>
              <div class="chip"><strong>Screen</strong><span>Email assistant and Initial Screen run the JD interview.</span></div>
              <div class="chip"><strong>Interview</strong><span>Schedule, notes and feedback stay on the application.</span></div>
              <div class="chip"><strong>Decide</strong><span>Select or reject. Follow-ups and insights keep the queue moving.</span></div>
            </div>
          </div>
          <div class="panel">
            <h2>HLD boundaries</h2>
            <div class="chip"><strong>UI never writes MySQL</strong><span>Every change goes through the API.</span></div>
            <div class="chip" style="margin-top:10px"><strong>Java owns rules</strong><span>Python is optional and offline. ONNX runs inside Spring Boot.</span></div>
            <div class="chip" style="margin-top:10px"><strong>Assistant is an HR desk</strong><span>It lists, schedules and screens after confirmation. It does not hire.</span></div>
            <div class="chip" style="margin-top:10px"><strong>Clock is the server</strong><span>Dates, posted jobs and “today” answers use the API clock.</span></div>
          </div>
        </div>
        <div class="return"><b>Return path</b><span>MySQL and model results go back through Spring Boot as JSON. The UI redraws the same hiring record the recruiter is looking at.</span></div>
        """
    ),
    "02-lld-e2e.html": page(
        "LLD — end-to-end request design",
        "Low-level design",
        "LLD follows one request from the click or chat message to the database and back. Controllers stay thin. Services own rules. Repositories talk to MySQL through JPA.",
        """
        <div class="row flow">
          <div class="step hot"><div class="n">1</div><h3>UI event</h3><p>Click, form, file upload, or assistant question.</p></div>
          <div class="step"><div class="n">2</div><h3>Axios + JWT</h3><p>Bearer token is attached. 401/403 clears the session.</p></div>
          <div class="step"><div class="n">3</div><h3>JwtAuthFilter</h3><p>Spring Security accepts the token or login request.</p></div>
          <div class="step"><div class="n">4</div><h3>Controller</h3><p>/api/v1 maps the route and validates the DTO.</p></div>
          <div class="step hot"><div class="n">5</div><h3>Service</h3><p>Hiring rules, matching, assistant, screen or email.</p></div>
        </div>
        <div class="row flow">
          <div class="step"><div class="n">6</div><h3>Branch</h3><p>Read list, write record, rank, RAG, or ask for confirmation.</p></div>
          <div class="step"><div class="n">7</div><h3>Repository</h3><p>JPA loads or saves the entity. Flyway owns schema.</p></div>
          <div class="step"><div class="n">8</div><h3>MySQL</h3><p>users, jobs, candidates, applications, interviews, follow-ups.</p></div>
          <div class="step"><div class="n">9</div><h3>Side effects</h3><p>RAG rebuild, ONNX retrain, email outbox, activity log.</p></div>
          <div class="step hot"><div class="n">10</div><h3>JSON reply</h3><p>DTO, match level, options or chat cards return to the UI.</p></div>
        </div>
        <div class="grid3">
          <div class="panel">
            <h2>Assistant LLD</h2>
            <div class="chip"><strong>HR desk first</strong><span>Match levels, schedule, when, follow-ups, stage moves and help are deterministic.</span></div>
            <div class="chip" style="margin-top:10px"><strong>Confirm writes</strong><span>Yes or can you schedule runs the pending interview, stage or email action.</span></div>
            <div class="chip" style="margin-top:10px"><strong>RAG + LLM last</strong><span>Open questions retrieve hiring chunks, then Ollama or OpenAI answers.</span></div>
          </div>
          <div class="panel">
            <h2>Matching LLD</h2>
            <div class="chip"><strong>Rule score</strong><span>Skills 60, experience 25, location 15.</span></div>
            <div class="chip" style="margin-top:10px"><strong>ONNX probability</strong><span>Eight features feed the logistic shortlist model.</span></div>
            <div class="chip" style="margin-top:10px"><strong>Final rank</strong><span>70% rule score + 30% model probability. STRONG ≥ 75, REVIEW ≥ 55.</span></div>
          </div>
          <div class="panel">
            <h2>Write LLD</h2>
            <div class="chip"><strong>InterviewService</strong><span>Schedule moves the application to INTERVIEW after confirm.</span></div>
            <div class="chip" style="margin-top:10px"><strong>ApplicationService</strong><span>Shortlist, select, reject and stage history.</span></div>
            <div class="chip" style="margin-top:10px"><strong>Email / screen</strong><span>Consent check, local outbox or SMTP, typed JD evaluation.</span></div>
          </div>
        </div>
        <div class="return"><b>Return path</b><span>The same hiring services used by the screens also serve the assistant. The UI shows the new record, match level or confirmation chips.</span></div>
        """
    ),
    "03-ui-e2e.html": page(
        "UI architecture — end-to-end design",
        "React UI",
        "The UI is the recruiter website in frontend/. It keeps the JWT session, draws every hiring screen, and calls the backend through /api/v1. It never writes MySQL directly.",
        """
        <div class="row lanes">
          <div class="lane"><strong>Entry</strong><span>LoginPage stores token and user. PrivateRoute blocks the workspace until login.</span></div>
          <div class="lane"><strong>Shell</strong><span>AppLayout: menu, search, create job, ask assistant, toast.</span></div>
          <div class="lane"><strong>State</strong><span>AuthContext and WorkspaceContext. Chat history stays in localStorage.</span></div>
          <div class="lane"><strong>Transport</strong><span>Axios client, /api proxy, Bearer interceptor.</span></div>
        </div>
        <div class="row flow">
          <div class="step hot"><div class="n">1</div><h3>Login</h3><p>alea@smartrecruit.local signs in and receives a JWT.</p></div>
          <div class="step"><div class="n">2</div><h3>Dashboard</h3><p>KPIs, top candidates, interviews, progress and activity.</p></div>
          <div class="step"><div class="n">3</div><h3>Jobs / people</h3><p>Create jobs, search candidates, open the 360 profile.</p></div>
          <div class="step"><div class="n">4</div><h3>Match / pipeline</h3><p>Ranked fit and stage columns, including Interview width.</p></div>
          <div class="step hot"><div class="n">5</div><h3>HR desks</h3><p>Assistant, email assistant, initial screen, follow-ups.</p></div>
        </div>
        <div class="grid2">
          <div class="panel">
            <h2>Every UI route, end to end</h2>
            <div class="grid3">
              <div class="chip"><strong>/login</strong><span>JWT session start.</span></div>
              <div class="chip"><strong>/</strong><span>Dashboard.</span></div>
              <div class="chip"><strong>/jobs</strong><span>Open roles and create popup.</span></div>
              <div class="chip"><strong>/candidates</strong><span>Search, create, profile.</span></div>
              <div class="chip"><strong>/matching</strong><span>Explainable rank.</span></div>
              <div class="chip"><strong>/pipeline</strong><span>Stage board.</span></div>
              <div class="chip"><strong>/interviews</strong><span>Schedule and feedback.</span></div>
              <div class="chip"><strong>/follow-ups</strong><span>Pending and overdue.</span></div>
              <div class="chip"><strong>/assistant</strong><span>HR desk chat.</span></div>
              <div class="chip"><strong>/email-assistant</strong><span>Screening invites.</span></div>
              <div class="chip"><strong>/initial-screen</strong><span>Typed JD interview.</span></div>
              <div class="chip"><strong>/architecture</strong><span>These design images.</span></div>
              <div class="chip"><strong>/analytics</strong><span>Funnel and charts.</span></div>
              <div class="chip"><strong>/insights</strong><span>Drop-off and model status.</span></div>
              <div class="chip"><strong>/settings</strong><span>Session and sign out.</span></div>
            </div>
          </div>
          <div class="panel">
            <h2>UI request loop</h2>
            <div class="chip"><strong>1. Recruiter acts</strong><span>Button, form, upload or chat.</span></div>
            <div class="chip" style="margin-top:10px"><strong>2. Page calls client.js</strong><span>GET/POST /api/v1 with the token.</span></div>
            <div class="chip" style="margin-top:10px"><strong>3. Vite proxies</strong><span>API_PROXY or http://localhost:8080.</span></div>
            <div class="chip" style="margin-top:10px"><strong>4. JSON returns</strong><span>Cards, charts, match levels, option chips.</span></div>
            <div class="chip" style="margin-top:10px"><strong>5. Refresh stays local</strong><span>Assistant chat key is sra_assistant_chat_email.</span></div>
          </div>
        </div>
        <div class="return"><b>Return path</b><span>The page that started the action redraws from the API reply. Other pages read the same records the next time they load.</span></div>
        """
    ),
    "04-backend-e2e.html": page(
        "Backend architecture — end-to-end design",
        "Spring Boot API",
        "The backend is the Java server in backend/. It authenticates the recruiter, runs hiring services, ranks candidates, talks to MySQL, and returns JSON to the UI.",
        """
        <div class="row lanes">
          <div class="lane"><strong>Edge</strong><span>CORS, JWT filter, 5 MB upload limit, OpenAPI / Swagger.</span></div>
          <div class="lane"><strong>Controllers</strong><span>Auth, jobs, candidates, pipeline, interviews, email, screen, assistant.</span></div>
          <div class="lane"><strong>Services</strong><span>Hiring rules, matching, resume extract, RAG, LLM, retrain.</span></div>
          <div class="lane"><strong>Persistence</strong><span>JPA repositories, Flyway V1–V4, MySQL, resume folder.</span></div>
        </div>
        <div class="row flow">
          <div class="step hot"><div class="n">1</div><h3>HTTP in</h3><p>UI or Swagger hits /api/v1 on 8080 or 8088.</p></div>
          <div class="step"><div class="n">2</div><h3>Security</h3><p>BCrypt login issues JWT. Later calls need the bearer token.</p></div>
          <div class="step"><div class="n">3</div><h3>Controller</h3><p>Validates input and chooses the service.</p></div>
          <div class="step"><div class="n">4</div><h3>Domain service</h3><p>Job, candidate, match, interview, follow-up, assistant.</p></div>
          <div class="step hot"><div class="n">5</div><h3>Store + model</h3><p>MySQL, files, ONNX Runtime, RAG index, optional LLM.</p></div>
        </div>
        <div class="grid2">
          <div class="panel">
            <h2>Service map</h2>
            <div class="grid3">
              <div class="chip"><strong>AuthService</strong><span>Login and JWT.</span></div>
              <div class="chip"><strong>JobService</strong><span>Post, close, hold, reopen.</span></div>
              <div class="chip"><strong>CandidateService</strong><span>Profiles, search, consent.</span></div>
              <div class="chip"><strong>ResumeService</strong><span>PDF, DOCX, TXT extract.</span></div>
              <div class="chip"><strong>MatchingService</strong><span>preview and ranked fit.</span></div>
              <div class="chip"><strong>ApplicationService</strong><span>Pipeline stages.</span></div>
              <div class="chip"><strong>InterviewService</strong><span>Schedule and feedback.</span></div>
              <div class="chip"><strong>FollowUpService</strong><span>Create, overdue, complete.</span></div>
              <div class="chip"><strong>AssistantService</strong><span>HR desk, RAG, confirm.</span></div>
              <div class="chip"><strong>EmailAssistant</strong><span>Invite after validation.</span></div>
              <div class="chip"><strong>InitialScreenAgent</strong><span>Typed JD evaluation.</span></div>
              <div class="chip"><strong>ModelTraining</strong><span>Retrain ONNX on change.</span></div>
            </div>
          </div>
          <div class="panel">
            <h2>Backend return and guards</h2>
            <div class="chip"><strong>JSON contract</strong><span>DTOs for lists, match levels, assistant answer, items and options.</span></div>
            <div class="chip" style="margin-top:10px"><strong>Schedulers</strong><span>Overdue follow-ups become visible without a manual refresh job.</span></div>
            <div class="chip" style="margin-top:10px"><strong>Mail</strong><span>SMTP if MAIL_HOST is set, otherwise LOCAL_OUTBOX.</span></div>
            <div class="chip" style="margin-top:10px"><strong>Human gate</strong><span>The API can rank and draft. It does not select or reject on its own.</span></div>
            <div class="chip" style="margin-top:10px"><strong>Start</strong><span>mvn spring-boot:run from backend/. Swagger is /swagger-ui.html.</span></div>
          </div>
        </div>
        <div class="return"><b>Return path</b><span>Controller serializes the service result. The UI receives JSON and paints the hiring screen. Errors stay as HTTP status plus a message.</span></div>
        """
    ),
    "05-hiring-e2e.html": page(
        "Hiring workflow — end-to-end design",
        "Recruiting loop",
        "This is the full recruiter day: post a role, source people, rank fit, screen, interview, then make the human decision. Follow-ups and insights keep the same records moving.",
        """
        <div class="row flow">
          <div class="step hot"><div class="n">1</div><h3>Job</h3><p>Create or ask the assistant to post the role and JD.</p></div>
          <div class="step"><div class="n">2</div><h3>Source</h3><p>Add a candidate or upload a resume. Consent is stored.</p></div>
          <div class="step"><div class="n">3</div><h3>Match</h3><p>Every active candidate gets STRONG, REVIEW or WEAK.</p></div>
          <div class="step"><div class="n">4</div><h3>Screen</h3><p>Email invite, then Initial Screen typed JD answers.</p></div>
          <div class="step hot"><div class="n">5</div><h3>Interview</h3><p>Schedule after confirm. Pipeline moves to Interview.</p></div>
        </div>
        <div class="row flow">
          <div class="step"><div class="n">6</div><h3>Feedback</h3><p>Round notes and rating stay on the interview.</p></div>
          <div class="step"><div class="n">7</div><h3>Decision</h3><p>Recruiter selects or rejects. The model does not.</p></div>
          <div class="step"><div class="n">8</div><h3>Follow-up</h3><p>Create, list overdue, complete from UI or assistant.</p></div>
          <div class="step"><div class="n">9</div><h3>Insights</h3><p>Drop-off, analytics and model status.</p></div>
          <div class="step hot"><div class="n">10</div><h3>Learn</h3><p>Hiring outcomes retrain ONNX in Java and reload it.</p></div>
        </div>
        <div class="grid3">
          <div class="panel">
            <h2>UI surfaces</h2>
            <div class="chip"><strong>Jobs, candidates, matching, pipeline</strong><span>The recruiter can do every step without the assistant.</span></div>
            <div class="chip" style="margin-top:10px"><strong>Assistant</strong><span>Same steps from chat, with confirmation before a write.</span></div>
          </div>
          <div class="panel">
            <h2>API surfaces</h2>
            <div class="chip"><strong>Domain services</strong><span>Job, candidate, matching, application, interview, follow-up, email, screen.</span></div>
            <div class="chip" style="margin-top:10px"><strong>One record set</strong><span>UI and assistant write the same MySQL tables.</span></div>
          </div>
          <div class="panel">
            <h2>Decision rule</h2>
            <div class="chip"><strong>Models rank</strong><span>Explainable skills, experience, location and ONNX probability.</span></div>
            <div class="chip" style="margin-top:10px"><strong>People decide</strong><span>Select, reject, send and hire stay with the recruiter.</span></div>
          </div>
        </div>
        <div class="return"><b>Return path</b><span>Each step writes the application or interview, then the dashboard, pipeline and assistant read that same live state.</span></div>
        """
    ),
}


def main():
    SOURCE.mkdir(parents=True, exist_ok=True)
    IMAGES.mkdir(parents=True, exist_ok=True)
    for name, html in DIAGRAMS.items():
        (SOURCE / name).write_text(html, encoding="utf-8")
    print(f"Wrote {len(DIAGRAMS)} design pages")


if __name__ == "__main__":
    main()
