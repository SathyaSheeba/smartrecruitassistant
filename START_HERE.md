# Start here (Windows)

This project runs on **Windows only**. It has two servers. Start both, then open the UI in the browser.

| What | Folder | What it is |
| --- | --- | --- |
| UI | `frontend\` | React screens the recruiter uses |
| Backend API | `backend\` | Spring Boot server that stores hiring data |
| Database | MySQL | `smart_recruit_assistant` |

## Fastest start

From the project root in PowerShell:

```powershell
.\scripts\start-local.ps1
```

Or double-click `scripts\start-local.bat`.

The script prints the exact URLs. Typical local URLs are:

| If these ports are free | If they are already taken |
| --- | --- |
| UI: http://localhost:5173 | UI: http://localhost:5174 |
| API: http://localhost:8080 | API: http://localhost:8088 |

Demo login: `alea@smartrecruit.local` / `Password123!`

## Manual start on Windows

PowerShell window 1, backend:

```powershell
cd backend
mvn spring-boot:run
```

If port 8080 is taken:

```powershell
mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8088"
```

PowerShell window 2, UI:

```powershell
cd frontend
npm install
npm run dev
```

If the API is on 8088, or port 5173 is taken:

```powershell
cd frontend
$env:API_PROXY="http://localhost:8088"
npm run dev -- --port 5174 --strictPort --host 127.0.0.1
```

Then open the UI URL. Do not open the backend port as the recruiter website. The UI talks to the API through `/api`.

## Architecture

After login, open **Architecture** in the left menu. It shows full end-to-end design images for start, HLD, LLD, UI, backend and hiring.

Files:

- `docs\architecture\images\00-start-e2e.png`
- `docs\architecture\images\01-hld-e2e.png`
- `docs\architecture\images\02-lld-e2e.png`
- `docs\architecture\images\03-ui-e2e.png`
- `docs\architecture\images\04-backend-e2e.png`
- `docs\architecture\images\05-hiring-e2e.png`
- `docs\architecture\SmartRecruitAssistant-Architecture.pdf`
