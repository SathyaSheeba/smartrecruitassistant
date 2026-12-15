# SmartRecruitAssistant

Windows-only recruitment CRM and candidate matching platform built with React, Spring Boot, MySQL and a small pretrained ONNX model.

This project is meant to run on **Windows 10/11**. Use PowerShell or Command Prompt.

## Start here (Windows)

| What | Folder | Open this |
| --- | --- | --- |
| UI | `frontend\` | http://localhost:5173 or http://localhost:5174 |
| Backend API | `backend\` | http://localhost:8080 or http://localhost:8088 |
| Database | MySQL | `smart_recruit_assistant` on port 3306 |

One command from the project root in PowerShell:

```powershell
.\scripts\start-local.ps1
```

Or double-click:

```text
scripts\start-local.bat
```

The script starts the API and the UI, then prints the URLs. Open the **UI** URL in the browser. The backend is the API behind `/api`; it is not the recruiter website.

Manual Windows commands are in [How to run on Windows](#how-to-run-on-windows). The short map is in [START_HERE.md](START_HERE.md). After login, open **Architecture** in the left menu.

The application helps recruiters manage candidates and jobs, rank profiles with an explainable Java scoring algorithm plus a logistic regression model, rediscover previous applicants, run the hiring pipeline, schedule interviews and track follow-ups. The AI Assistant is a chat page for hiring questions. Initial Screen runs the JD and role typed interview, evaluates the answers, and updates the candidate record for recruiter review.

Architecture diagrams and the printable dossier live in [docs/architecture](docs/architecture/README.md). Open [docs/architecture/SmartRecruitAssistant-Architecture.pdf](docs/architecture/SmartRecruitAssistant-Architecture.pdf) for the HLD, LLD, workflows, Recruit CRM feature coverage and future AI plan.

## What runs on a Windows PC

| Service | Technology | Default port | Alternate local port |
| --- | --- | --- | --- |
| Frontend | React + Vite | 5173 | 5174 |
| Backend | Java 21 + Spring Boot 3.3 | 8080 | 8088 |
| Database | MySQL 8 | 3306 | 3306 |
| Matching model | ONNX Runtime inside Spring Boot | in-process | in-process |
| Local chat model | Ollama `llama3.2:1b` | 11434 | 11434 |

No separate Python service is required at runtime. The backend retrains the logistic regression model in Java whenever candidate, job, resume, application or interview data changes, exports a new ONNX file, and reloads it in ONNX Runtime. The AI Assistant uses RAG over live hiring documents. Local answers use Ollama when it is running. If `OPENAI_API_KEY` is set, the assistant can call OpenAI instead.

## Windows requirements

Install these on Windows before starting:

- Java 21 JDK
- Apache Maven
- Node.js 20+
- MySQL 8
- Optional: Ollama for Windows
- Optional: Docker Desktop for Windows

Make sure `java`, `mvn`, `npm`, and `mysql` work in PowerShell:

```powershell
java -version
mvn -v
node -v
npm -v
mysql --version
```

## Demo login

- Email: `alea@smartrecruit.local`
- Password: `Password123!`

Admin demo account:

- Email: `admin@smartrecruit.local`
- Password: `Password123!`

## How to run on Windows

The fastest path is `.\scripts\start-local.ps1`. Manual steps:

### 1. Create the database

Start the MySQL Windows service, then run:

```powershell
mysql -uroot -e "CREATE DATABASE IF NOT EXISTS smart_recruit_assistant; CREATE USER IF NOT EXISTS 'smartrecruit'@'localhost' IDENTIFIED BY 'smartrecruit'; GRANT ALL ON smart_recruit_assistant.* TO 'smartrecruit'@'localhost';"
```

If MySQL is not installed yet:

1. Install MySQL 8 for Windows from the official installer.
2. Add the MySQL `bin` folder to PATH.
3. Start the MySQL service from Services, or run:

```powershell
net start MySQL80
```

Use your real Windows MySQL service name if it is not `MySQL80`.

### 2. Start the backend

Open PowerShell:

```powershell
cd backend
mvn spring-boot:run
```

The API listens on http://localhost:8080  
Swagger UI: http://localhost:8080/swagger-ui.html

If port 8080 is already taken:

```powershell
mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8088"
```

### 3. Start the frontend

Open a second PowerShell window:

```powershell
cd frontend
npm install
npm run dev
```

Open http://localhost:5173

If the backend is on 8088, or port 5173 is taken:

```powershell
cd frontend
$env:API_PROXY="http://localhost:8088"
npm run dev -- --port 5174 --strictPort --host 127.0.0.1
```

Then open http://localhost:5174

The Vite dev server proxies `/api` to `API_PROXY`, or to `http://localhost:8080` when that variable is unset.

### 4. Optional local LLM on Windows

1. Install Ollama for Windows.
2. Open PowerShell:

```powershell
ollama pull llama3.2:1b
```

The backend talks to Ollama at `http://127.0.0.1:11434`.

Check assistant readiness in PowerShell:

```powershell
Invoke-RestMethod http://localhost:8080/api/v1/assistant/status
```

Use `8088` in that URL if the API was started on the alternate port.

Login check:

```powershell
Invoke-RestMethod `
  -Method Post `
  -Uri http://localhost:8080/api/v1/auth/login `
  -ContentType "application/json" `
  -Body '{"email":"alea@smartrecruit.local","password":"Password123!"}'
```

## How to run with Docker Desktop on Windows

```powershell
docker compose up --build
```

Then open http://localhost:5173

Docker starts MySQL, the API on 8080 and the UI on 5173. Local Ollama is still optional and is not started by Compose.

## First session

1. Sign in with the demo recruiter account.
2. Open Dashboard to review jobs, candidates, interviews and follow-ups.
3. Create a job from the header, or ask the AI Assistant to post one with a description.
4. Open Matching to review ranked candidates.
5. Use AI Assistant as a chat page for hiring questions and file uploads in the composer.
6. Open Email Assistant to check consent and send the initial screening invites. Starting the initial screen also runs this check and send.
7. Open Initial Screen, pick a screening candidate, type JD-based interview answers, and evaluate them. The agent updates the candidate summary, application notes and interview history. A recruiter still decides the next step.
8. Open Pipeline to move candidates by stage and see which screening emails were sent.
9. Open a candidate profile to review the initial-screen evaluation, skill levels, role match, rounds and interview history.
10. Use Follow-ups for pending and overdue recruiter tasks.

## Matching design

1. Java rule-based score
   - Skills 60%
   - Experience 25%
   - Location 15%
2. ONNX logistic regression predicts shortlist probability from:
   - skill overlap
   - required skill coverage
   - experience fit
   - location match
   - recency
   - previous rejections
   - interview history
   - previous selection
3. Final rank = 70% rule score + 30% model probability

The model never rejects or selects a candidate automatically. Recruiters make the hiring decision.

When a recruiter shortlists, interviews, selects or rejects a candidate, the backend stores the feature snapshot in `match_feedback`. After hiring data changes, Spring Boot retrains the logistic regression model in the same process and uses the updated coefficients for ranking. `GET /api/v1/ml/status` shows the last retrain time, row count and F1.

Optional offline ONNX refresh on Windows:

```powershell
cd ml
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
python retrain.py
```

## Project layout

```text
smartrecruitassistant\
  backend\              Spring Boot API
  frontend\             React Vite UI
  ml\                   training scripts and pretrained model
  docs\                 architecture notes
  docs\architecture\    HLD/LLD diagrams, PDF dossier and rebuild scripts
  design\               ER diagram and UX notes
  scripts\start-local.ps1
  scripts\start-local.bat
  docker-compose.yml
```

## Documentation

- [docs/architecture/README.md](docs/architecture/README.md)
- [docs/architecture/SmartRecruitAssistant-Architecture.pdf](docs/architecture/SmartRecruitAssistant-Architecture.pdf)
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)
- [docs/TECHNICAL_DESIGN.md](docs/TECHNICAL_DESIGN.md)
- [docs/DATABASE_DESIGN.md](docs/DATABASE_DESIGN.md)
- [docs/API_DOCUMENTATION.md](docs/API_DOCUMENTATION.md)
- [docs/TESTING.md](docs/TESTING.md)
- [docs/SCALABILITY.md](docs/SCALABILITY.md)
- [docs/AI_USAGE.md](docs/AI_USAGE.md)
- [docs/INTERVIEW_NOTES.md](docs/INTERVIEW_NOTES.md)
- [design/ER_DIAGRAM.md](design/ER_DIAGRAM.md)
- [design/UX_DESIGN.md](design/UX_DESIGN.md)

## Tests

```powershell
cd backend
mvn test
```

Integration tests use H2 in MySQL compatibility mode. Runtime uses MySQL.

## Troubleshooting on Windows

- If PowerShell blocks the start script, run: `Set-ExecutionPolicy -Scope Process Bypass`
- If the UI cannot reach the API, confirm the backend port and set `$env:API_PROXY` to that URL.
- If `mysql`, `mvn`, `java`, or `npm` is not found, add their Windows install folders to PATH and reopen PowerShell.
- If chat answers are unavailable, start Ollama for Windows and confirm `/api/v1/assistant/status` reports the model as ready. Ranking and hiring screens still work without the LLM.
- Flyway applies schema migrations on backend start. Keep `ddl-auto` as validate.
