# SmartRecruitAssistant architecture pack

This folder holds the product architecture diagrams and the professional PDF dossier.

## What is inside

| Path | Purpose |
| --- | --- |
| `SmartRecruitAssistant-Architecture.pdf` | Printable HLD, LLD, UI, backend, workflow, Recruit CRM coverage and AI roadmap |
| `diagrams/` | SVG diagrams used by the PDF |
| `images/` | Full end-to-end design images for start, HLD, LLD, UI, backend and hiring |
| `source/architecture.html` | Print source for the PDF |
| `source/mermaid/` | Editable Mermaid sources for the main flows |
| `source/build_architecture.py` | Regenerates diagrams and HTML |

## Full design images

These are the end-to-end posters shown on the Architecture page:

1. `images/00-start-e2e.png` — start and runtime
2. `images/01-hld-e2e.png` — HLD
3. `images/02-lld-e2e.png` — LLD
4. `images/03-ui-e2e.png` — UI architecture
5. `images/04-backend-e2e.png` — backend architecture
6. `images/05-hiring-e2e.png` — hiring workflow

Rebuild them on Windows with PowerShell from the project root:

```powershell
python docs\architecture\source\full_design_diagrams.py
.\docs\architecture\source\render_full_design.ps1
```

If the PowerShell renderer is not present yet, use Google Chrome for Windows headless print against the HTML pages under `source\full-design\`.

## Diagrams

Basic understandable set:

0. `00-start-here.svg` — where the UI and API run
1. `11-hld-basic.svg` — basic HLD
2. `12-lld-basic.svg` — basic LLD
3. `13-ui-basic.svg` — basic UI architecture
4. `14-backend-basic.svg` — basic backend architecture

Detailed set:

1. `01-hld-context.svg` — system context
2. `02-hld-containers.svg` — runtime containers
3. `03-ui-architecture.svg` — React UI structure
4. `04-backend-architecture.svg` — Spring Boot layers
5. `05-lld-assistant.svg` — assistant request path
6. `06-lld-matching.svg` — matching and retrain loop
7. `07-hiring-workflow.svg` — hiring workflow
8. `08-assistant-workflow.svg` — AI Assistant HR desk workflow: match levels, scheduling and confirmations
9. `09-data-model.svg` — core data model
10. `10-future-ai.svg` — future AI roadmap

## Rebuild the PDF on Windows

Google Chrome for Windows is required for the print step.

```powershell
python docs\architecture\source\build_architecture.py
& "$env:ProgramFiles\Google\Chrome\Application\chrome.exe" `
  --headless --disable-gpu --no-pdf-header-footer `
  --print-to-pdf="$PWD\docs\architecture\SmartRecruitAssistant-Architecture.pdf" `
  ("file:///" + ((Resolve-Path .\docs\architecture\source\architecture.html).Path -replace '\\','/'))
```

Run those commands from the project root in PowerShell.

## How the product runs on Windows

See [START_HERE.md](../../START_HERE.md) and the root [README.md](../../README.md).

Fastest start from the project root:

```powershell
.\scripts\start-local.ps1
```

Default URLs:

- UI: http://localhost:5173
- API: http://localhost:8080
- Swagger: http://localhost:8080/swagger-ui.html

If those ports are already in use:

```powershell
cd backend
mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8088"

cd ..\frontend
$env:API_PROXY="http://localhost:8088"
npm run dev -- --port 5174 --strictPort --host 127.0.0.1
```

Then open http://localhost:5174

Demo login: `alea@smartrecruit.local` / `Password123!`
