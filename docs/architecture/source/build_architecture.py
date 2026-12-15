#!/usr/bin/env python3
"""Generate SmartRecruitAssistant architecture diagrams and the print HTML."""

from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DIAGRAMS = ROOT / "diagrams"
SOURCE = ROOT / "source"


def svg(name: str, width: int, height: int, body: str) -> None:
    content = f'''<?xml version="1.0" encoding="UTF-8"?>
<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" viewBox="0 0 {width} {height}" role="img">
  <defs>
    <marker id="arrow" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="8" markerHeight="8" orient="auto-start-reverse">
      <path d="M 0 0 L 10 5 L 0 10 z" fill="#1f2a44"/>
    </marker>
    <filter id="shadow" x="-10%" y="-10%" width="120%" height="130%">
      <feDropShadow dx="0" dy="4" stdDeviation="4" flood-color="#1f2a44" flood-opacity="0.12"/>
    </filter>
  </defs>
  <rect width="{width}" height="{height}" fill="#f7f9fc"/>
  {body}
</svg>
'''
    (DIAGRAMS / name).write_text(content, encoding="utf-8")


def box(x, y, w, h, title, subtitle="", fill="#ffffff", stroke="#2f6bff", title_fill="#1f2a44"):
    text = f'<text x="{x + w / 2}" y="{y + (28 if subtitle else h / 2 + 5)}" text-anchor="middle" font-family="Arial, sans-serif" font-size="15" font-weight="700" fill="{title_fill}">{title}</text>'
    if subtitle:
        text += f'<text x="{x + w / 2}" y="{y + 48}" text-anchor="middle" font-family="Arial, sans-serif" font-size="12" fill="#5b6478">{subtitle}</text>'
    return f'''
  <rect x="{x}" y="{y}" width="{w}" height="{h}" rx="16" fill="{fill}" stroke="{stroke}" stroke-width="1.6" filter="url(#shadow)"/>
  {text}
'''


def arrow(x1, y1, x2, y2, label=""):
    mid_x = (x1 + x2) / 2
    mid_y = (y1 + y2) / 2 - 8
    label_svg = f'<text x="{mid_x}" y="{mid_y}" text-anchor="middle" font-family="Arial, sans-serif" font-size="11" fill="#5b6478">{label}</text>' if label else ""
    return f'<line x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}" stroke="#1f2a44" stroke-width="1.6" marker-end="url(#arrow)"/>{label_svg}'


def title(text, x=40, y=36):
    return f'<text x="{x}" y="{y}" font-family="Arial, sans-serif" font-size="22" font-weight="700" fill="#1f2a44">{text}</text>'


def write_diagrams():
    svg("00-start-here.svg", 1100, 620, title("Start here — where the UI and API run") +
        box(40, 80, 240, 100, "1. Database", "MySQL :3306", "#fff7ea", "#ff9900") +
        box(320, 80, 240, 100, "2. Backend API", "backend/  :8080 or :8088") +
        box(600, 80, 240, 100, "3. UI", "frontend/  :5173 or :5174") +
        box(880, 80, 180, 100, "4. Browser", "open the UI URL", "#eef3ff") +
        box(40, 230, 500, 140, "UI folder", "frontend/  React screens, login, jobs, candidates, assistant") +
        box(560, 230, 500, 140, "Backend folder", "backend/  Spring Boot API, matching, MySQL writes") +
        box(40, 410, 1020, 150, "Open the UI, not the API port", "UI talks to /api. Login: alea@smartrecruit.local / Password123!. Architecture page shows HLD, LLD, UI and backend diagrams.") +
        arrow(280, 130, 320, 130) +
        arrow(560, 130, 600, 130) +
        arrow(840, 130, 880, 130)
    )

    svg("11-hld-basic.svg", 1100, 520, title("HLD — basic system view") +
        box(40, 90, 220, 110, "Recruiter", "Uses the browser UI", "#fff7ea", "#ff9900") +
        box(320, 90, 220, 110, "React UI", "frontend/") +
        box(600, 90, 220, 110, "Spring Boot API", "backend/") +
        box(880, 90, 180, 110, "MySQL", "Hiring records") +
        box(320, 280, 220, 110, "ONNX model", "Ranks candidates") +
        box(600, 280, 220, 110, "Optional LLM", "Ollama or OpenAI") +
        box(40, 420, 1020, 60, "HLD meaning", "Who uses the system, which programs run, and where data is stored.") +
        arrow(260, 145, 320, 145, "open UI") +
        arrow(540, 145, 600, 145, "/api") +
        arrow(820, 145, 880, 145, "JPA") +
        arrow(710, 200, 430, 280) +
        arrow(710, 200, 710, 280)
    )

    svg("12-lld-basic.svg", 1100, 560, title("LLD — basic request path") +
        box(40, 90, 180, 90, "UI click", "or chat question") +
        box(260, 90, 200, 90, "Controller", "HTTP /api/v1") +
        box(500, 90, 200, 90, "Service", "hiring rules") +
        box(740, 90, 150, 90, "Repository", "JPA") +
        box(920, 90, 140, 90, "MySQL", "tables") +
        box(40, 250, 320, 110, "Assistant LLD", "HR desk answers first, then RAG/LLM") +
        box(390, 250, 320, 110, "Matching LLD", "skills 60, experience 25, location 15, then ONNX") +
        box(740, 250, 320, 110, "Write LLD", "schedule, stage, email only after confirm") +
        box(40, 410, 1020, 100, "LLD meaning", "The detailed path inside one request: screen to API to service to database, then a JSON answer back to the UI.") +
        arrow(220, 135, 260, 135) +
        arrow(460, 135, 500, 135) +
        arrow(700, 135, 740, 135) +
        arrow(890, 135, 920, 135)
    )

    svg("13-ui-basic.svg", 1100, 560, title("UI architecture — basic view") +
        box(40, 80, 240, 90, "Login", "JWT session") +
        box(320, 80, 740, 90, "App shell", "menu, search, create job, ask assistant") +
        box(40, 210, 240, 80, "Jobs / Candidates") +
        box(300, 210, 240, 80, "Pipeline / Interviews") +
        box(560, 210, 240, 80, "AI Assistant") +
        box(820, 210, 240, 80, "Architecture") +
        box(40, 330, 500, 90, "UI folder", "frontend/src/pages and components") +
        box(560, 330, 500, 90, "API calls", "Axios /api/v1 with Bearer token") +
        box(40, 450, 1020, 70, "UI meaning", "What the recruiter sees. The UI never writes MySQL directly.") +
        arrow(280, 125, 320, 125) +
        arrow(690, 170, 160, 210) +
        arrow(690, 170, 420, 210) +
        arrow(690, 170, 680, 210) +
        arrow(690, 170, 940, 210)
    )

    svg("14-backend-basic.svg", 1100, 560, title("Backend architecture — basic view") +
        box(40, 80, 1020, 70, "Controllers", "/api/v1  auth, jobs, candidates, pipeline, interviews, assistant") +
        box(40, 180, 240, 90, "Auth", "JWT + BCrypt") +
        box(300, 180, 240, 90, "Hiring services", "jobs, people, stages") +
        box(560, 180, 240, 90, "Matching + ONNX", "explainable rank") +
        box(820, 180, 240, 90, "Assistant + LLM", "HR desk operations") +
        box(40, 310, 500, 90, "Repositories + Flyway", "MySQL schema") +
        box(560, 310, 500, 90, "Files + scheduler", "resumes, overdue follow-ups") +
        box(40, 440, 1020, 80, "Backend folder", "backend/  Java 21 Spring Boot. Start with mvn spring-boot:run.") +
        arrow(550, 150, 550, 180) +
        arrow(290, 270, 290, 310) +
        arrow(810, 270, 810, 310)
    )

    svg("01-hld-context.svg", 1100, 560, title("HLD — System context") +
        box(40, 80, 240, 90, "Recruiter / Admin", "Hiring decisions stay human", "#fff7ea", "#ff9900") +
        box(430, 80, 260, 90, "SmartRecruitAssistant", "ATS + recruiting copilot") +
        box(820, 70, 240, 70, "MySQL 8", "Hiring records") +
        box(820, 160, 240, 70, "Resume store", "PDF / DOCX / TXT") +
        box(820, 250, 240, 70, "Ollama or OpenAI", "Optional chat LLM") +
        box(40, 250, 240, 90, "ONNX Runtime", "In-process ranking model", "#eef3ff") +
        box(430, 250, 260, 90, "RAG index", "Live jobs, candidates, interviews", "#eef3ff") +
        box(40, 400, 1020, 110, "Hiring operating loop", "Post jobs  ·  source candidates  ·  match  ·  screen  ·  interview  ·  follow up  ·  select", "#ffffff", "#1f2a44") +
        arrow(280, 125, 430, 125, "JWT UI") +
        arrow(690, 110, 820, 105, "JPA") +
        arrow(690, 140, 820, 185, "files") +
        arrow(690, 160, 820, 275, "chat") +
        arrow(280, 295, 430, 295, "rank") +
        arrow(560, 170, 560, 250, "retrieve")
    )

    svg("02-hld-containers.svg", 1100, 640, title("HLD — Runtime containers") +
        box(40, 80, 240, 120, "React + Vite UI", "Dashboard, jobs, candidates, assistant", "#ffffff") +
        box(400, 80, 280, 120, "Spring Boot 3 API", "JWT, services, matching, RAG", "#eef3ff") +
        box(800, 80, 250, 120, "MySQL", "Users, jobs, pipeline, feedback", "#ffffff") +
        box(40, 280, 240, 110, "Browser storage", "JWT + assistant chat history") +
        box(400, 280, 280, 110, "ONNX + retrainer", "Java logistic regression loop", "#fff7ea", "#ff9900") +
        box(800, 280, 250, 110, "Upload directory", "Resumes and JD files") +
        box(40, 460, 240, 110, "Ollama llama3.2:1b", "Local ChatGPT-style answers") +
        box(400, 460, 280, 110, "Hashed embeddings", "256-d RAG retrieval") +
        box(800, 460, 250, 110, "Swagger / OpenAPI", "Interactive API docs") +
        arrow(280, 140, 400, 140, "REST /api/v1") +
        arrow(680, 140, 800, 140, "JPA") +
        arrow(160, 200, 160, 280) +
        arrow(540, 200, 540, 280) +
        arrow(925, 200, 925, 280) +
        arrow(540, 390, 540, 460) +
        arrow(280, 515, 400, 515, "optional")
    )

    svg("03-ui-architecture.svg", 1100, 680, title("UI architecture") +
        box(40, 70, 200, 70, "LoginPage", "JWT session") +
        box(280, 70, 780, 70, "AppLayout", "Sidebar, search, create job, ask assistant") +
        box(40, 180, 200, 80, "AuthContext", "token + user") +
        box(260, 180, 220, 80, "WorkspaceContext", "job modal + toast") +
        box(500, 180, 220, 80, "Axios client", "Bearer interceptor") +
        box(740, 180, 320, 80, "ECharts", "dashboard and profile charts") +
        box(40, 300, 150, 70, "Dashboard") +
        box(205, 300, 140, 70, "Jobs") +
        box(360, 300, 150, 70, "Candidates") +
        box(525, 300, 140, 70, "Matching") +
        box(680, 300, 140, 70, "Pipeline") +
        box(835, 300, 225, 70, "AI Assistant", "HR desk") +
        box(40, 390, 140, 70, "Interviews") +
        box(195, 390, 140, 70, "Follow-ups") +
        box(350, 390, 120, 70, "Email") +
        box(485, 390, 170, 70, "Initial Screen") +
        box(670, 390, 140, 70, "Analytics") +
        box(825, 390, 235, 70, "AI Insights") +
        box(40, 500, 320, 120, "Candidate profile", "Skill map, match level, rounds") +
        box(390, 500, 320, 120, "Assistant page", "Chat, match levels, schedule") +
        box(740, 500, 320, 120, "Initial Screen page", "Typed JD interview + evaluation") +
        arrow(240, 105, 280, 105) +
        arrow(140, 150, 140, 180) +
        arrow(670, 140, 610, 180)
    )

    svg("04-backend-architecture.svg", 1100, 700, title("Backend architecture") +
        box(40, 70, 1020, 70, "Controllers", "Auth, Jobs, Candidates, Pipeline, Interviews, Email, Initial Screen, Assistant") +
        box(40, 170, 240, 90, "Auth + JWT", "BCrypt, roles") +
        box(300, 170, 240, 90, "Hiring services", "jobs, people, pipeline") +
        box(560, 170, 240, 90, "Matching", "rules + ONNX") +
        box(820, 170, 240, 90, "Assistant", "HR desk + RAG") +
        box(40, 300, 240, 90, "Initial Screen Agent", "typed JD interview") +
        box(300, 300, 240, 90, "Email Assistant", "consent + invite") +
        box(560, 300, 240, 90, "Model trainer", "retrain on change") +
        box(820, 300, 240, 90, "LLM gateway", "Ollama / OpenAI") +
        box(40, 430, 500, 90, "Repositories / JPA / Flyway", "MySQL schema V1 to V4") +
        box(560, 430, 500, 90, "Schedulers + events", "overdue follow-ups, model refresh") +
        box(40, 560, 1020, 90, "Cross-cutting", "validation, CORS, activity log, OpenAPI, 5 MB upload limit") +
        arrow(550, 140, 550, 170) +
        arrow(420, 260, 420, 300) +
        arrow(680, 260, 680, 300) +
        arrow(940, 260, 940, 300) +
        arrow(290, 390, 290, 430) +
        arrow(810, 390, 810, 430)
    )

    svg("05-lld-assistant.svg", 1100, 720, title("LLD — AI Assistant request path") +
        box(40, 70, 220, 70, "Chat UI", "question / file / option") +
        box(300, 70, 240, 70, "AssistantController", "/ask  /upload") +
        box(580, 70, 240, 70, "AssistantService", "intent router") +
        box(860, 70, 200, 70, "Action executor", "post, screen, save") +
        box(40, 190, 240, 80, "Deterministic intents", "lists, match level, date") +
        box(310, 190, 240, 80, "HR desk", "schedule, shortlist, screen") +
        box(580, 190, 240, 80, "RAG retrieve", "top hiring chunks") +
        box(850, 190, 210, 80, "LLM gateway", "only after HR intents") +
        box(40, 320, 320, 90, "InterviewService", "schedule after recruiter yes") +
        box(390, 320, 320, 90, "Job / Candidate / Follow-up services", "write hiring records") +
        box(740, 320, 320, 90, "MySQL + RAG rebuild", "after committed changes") +
        box(40, 460, 1020, 100, "Response contract", "answer, items, match levels, options. Yes or can you schedule runs the pending HR action.") +
        box(40, 590, 1020, 90, "Guardrail", "The assistant performs HR operations. The recruiter still owns the hiring decision.") +
        arrow(260, 105, 300, 105) +
        arrow(540, 105, 580, 105) +
        arrow(820, 105, 860, 105) +
        arrow(700, 140, 160, 190) +
        arrow(700, 140, 430, 190) +
        arrow(700, 140, 700, 190) +
        arrow(700, 140, 950, 190) +
        arrow(200, 270, 200, 320) +
        arrow(550, 270, 550, 320) +
        arrow(900, 270, 900, 320)
    )

    svg("06-lld-matching.svg", 1100, 640, title("LLD — Matching and learning loop") +
        box(40, 80, 240, 90, "Job + candidate", "skills, experience, location") +
        box(340, 80, 260, 90, "RuleBasedMatcher", "skills 60 / exp 25 / loc 15") +
        box(660, 80, 180, 90, "Feature vector", "8 signals") +
        box(880, 80, 180, 90, "ONNX Runtime", "shortlist probability") +
        box(340, 230, 360, 90, "Final rank", "70% rule score + 30% model probability", "#fff7ea", "#ff9900") +
        box(40, 380, 300, 90, "Recruiter decision", "shortlist, interview, select, reject") +
        box(400, 380, 300, 90, "match_feedback", "feature snapshot + label") +
        box(760, 380, 300, 90, "Java retrainer", "new ONNX, reload in process") +
        arrow(280, 125, 340, 125) +
        arrow(600, 125, 660, 125) +
        arrow(840, 125, 880, 125) +
        arrow(520, 170, 520, 230) +
        arrow(190, 380, 190, 320) +
        arrow(340, 425, 400, 425) +
        arrow(700, 425, 760, 425) +
        arrow(910, 380, 970, 170, "reload")
    )

    svg("07-hiring-workflow.svg", 1100, 420, title("Hiring workflow") +
        box(30, 120, 140, 80, "1. Job", "post + JD") +
        box(200, 120, 140, 80, "2. Source", "candidates") +
        box(370, 120, 140, 80, "3. Match", "rank profiles") +
        box(540, 120, 140, 80, "4. Screen", "initial round") +
        box(710, 120, 140, 80, "5. Interview", "rounds + notes") +
        box(880, 120, 180, 80, "6. Decision", "select or reject") +
        box(200, 260, 320, 90, "Follow-ups", "pending, overdue, complete") +
        box(580, 260, 320, 90, "Insights", "drop-off, model status, analytics") +
        arrow(170, 160, 200, 160) +
        arrow(340, 160, 370, 160) +
        arrow(510, 160, 540, 160) +
        arrow(680, 160, 710, 160) +
        arrow(850, 160, 880, 160) +
        arrow(610, 200, 360, 260) +
        arrow(790, 200, 740, 260)
    )

    svg("08-assistant-workflow.svg", 1100, 560, title("AI Assistant HR workflow") +
        box(40, 80, 240, 80, "Recruiter message", "list, match level, schedule") +
        box(340, 80, 240, 80, "Intent router", "HR desk first, then RAG") +
        box(640, 80, 200, 80, "Need a choice?", "job, candidate, confirm") +
        box(880, 80, 180, 80, "Option chips", "schedule, move, send") +
        box(40, 220, 240, 90, "Write path", "interview, stage, email") +
        box(340, 220, 240, 90, "Read path", "candidates + match level") +
        box(640, 220, 420, 90, "Explain path", "ranking, initial screen, next HR step") +
        box(40, 370, 1020, 130, "Example", "list candidates with match level → schedule interview → confirm with yes or can you schedule → write the interview and move the pipeline. Initial Screen scores typed JD answers and updates the candidate.") +
        arrow(280, 120, 340, 120) +
        arrow(580, 120, 640, 120) +
        arrow(840, 120, 880, 120) +
        arrow(460, 160, 160, 220) +
        arrow(460, 160, 460, 220) +
        arrow(740, 160, 850, 220)
    )

    svg("09-data-model.svg", 1100, 620, title("Data model — core hiring entities") +
        box(40, 80, 180, 70, "users") +
        box(260, 80, 180, 70, "jobs") +
        box(480, 80, 180, 70, "candidates") +
        box(700, 80, 180, 70, "skills") +
        box(40, 210, 180, 70, "job_skills") +
        box(260, 210, 180, 70, "candidate_skills") +
        box(480, 210, 220, 70, "applications") +
        box(740, 210, 280, 70, "application_status_history") +
        box(40, 340, 160, 70, "interviews") +
        box(220, 340, 160, 70, "follow_ups") +
        box(400, 340, 160, 70, "email_messages") +
        box(580, 340, 200, 70, "initial_screen_sessions") +
        box(800, 340, 220, 70, "initial_screen_questions") +
        box(40, 470, 1020, 100, "Rules", "Unique candidate email. Unique candidate + job application. Skills normalized. Flyway owns schema through V4. Hibernate validates.") +
        arrow(350, 150, 130, 210) +
        arrow(570, 150, 350, 210) +
        arrow(350, 150, 590, 210) +
        arrow(570, 150, 590, 210) +
        arrow(590, 280, 130, 340) +
        arrow(590, 280, 350, 340)
    )

    svg("10-future-ai.svg", 1100, 560, title("Future AI roadmap") +
        box(40, 80, 240, 100, "Now", "Rules, ONNX rank, RAG chat, HR actions", "#eef3ff") +
        box(320, 80, 240, 100, "Next", "Stronger local model, better JD parser", "#fff7ea", "#ff9900") +
        box(600, 80, 220, 100, "Later", "Scheduler, outreach drafts, portal") +
        box(860, 80, 200, 100, "Always", "Human hiring decision") +
        box(40, 240, 320, 120, "Resume Intelligence Agent", "parse, skill level, duplicate check") +
        box(390, 240, 320, 120, "Interview Copilot", "slot suggest, question bank, notes") +
        box(740, 240, 320, 120, "Follow-up Writer", "draft email, recruiter approves send") +
        box(40, 400, 320, 110, "Fairness Monitor", "score drift, protected-attribute audit") +
        box(390, 400, 320, 110, "Candidate Rediscovery", "past applicants for new roles") +
        box(740, 400, 320, 110, "Client Submission Agent", "shortlist pack for hiring managers") +
        arrow(280, 130, 320, 130) +
        arrow(560, 130, 600, 130) +
        arrow(820, 130, 860, 130)
    )


HTML = r'''<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8"/>
  <title>SmartRecruitAssistant Architecture</title>
  <style>
    @page { size: A4; margin: 16mm 14mm 18mm; }
    * { box-sizing: border-box; }
    body { margin: 0; color: #1f2a44; font-family: "Avenir Next", "Segoe UI", Arial, sans-serif; background: #fff; }
    h1, h2, h3 { margin: 0 0 10px; letter-spacing: -0.02em; }
    p, li { line-height: 1.5; }
    .cover { min-height: 250mm; padding: 28mm 8mm; background: linear-gradient(160deg, #1f2a44 0%, #2f6bff 72%, #ff9900 140%); color: #fff; page-break-after: always; }
    .kicker { letter-spacing: 0.16em; text-transform: uppercase; font-size: 12px; opacity: 0.8; }
    .cover h1 { font-size: 42px; margin-top: 18px; }
    .cover p { max-width: 620px; font-size: 16px; }
    .meta { margin-top: 48px; display: grid; gap: 8px; font-size: 14px; }
    h2 { font-size: 24px; margin-top: 8px; }
    h3 { font-size: 16px; margin-top: 18px; }
    .section { page-break-before: always; }
    .lead { color: #4b5568; }
    img.diagram { width: 100%; border: 1px solid #e7eaef; border-radius: 12px; margin: 12px 0 8px; background: #f7f9fc; }
    table { width: 100%; border-collapse: collapse; margin: 12px 0 18px; font-size: 12.5px; }
    th, td { border: 1px solid #e7eaef; padding: 8px 9px; text-align: left; vertical-align: top; }
    th { background: #eef3ff; }
    .pill { display: inline-block; padding: 2px 8px; border-radius: 999px; background: #eef3ff; color: #2f6bff; font-size: 11px; }
    .ok { background: #e8f8ee; color: #15803d; }
    .partial { background: #fff4e5; color: #c45500; }
    .plan { background: #f3f5f9; color: #4b5568; }
    .note { background: #f7f9fc; border-left: 4px solid #2f6bff; padding: 10px 12px; margin: 12px 0; }
    .footer { margin-top: 24px; color: #6b7280; font-size: 11px; }
    ul { padding-left: 18px; }
  </style>
</head>
<body>
  <section class="cover">
    <div class="kicker">Architecture dossier</div>
    <h1>SmartRecruitAssistant</h1>
    <p>High-level design, low-level design, UI and backend architecture, hiring workflows, current Recruit CRM feature coverage, and the AI roadmap.</p>
    <div class="meta">
      <div>Document type: HLD + LLD + operating model</div>
      <div>Audience: recruiters, engineers, reviewers</div>
      <div>Runtime: React, Spring Boot, MySQL, ONNX Runtime, optional Ollama</div>
      <div>Classification: internal product architecture</div>
      <div>Date: 14 December 2026</div>
    </div>
  </section>

  <section>
    <h2>1. Executive summary</h2>
    <p class="lead">SmartRecruitAssistant is a laptop-runnable recruitment CRM and applicant tracking workspace. Recruiters manage jobs, candidates, interviews and follow-ups from a React console. Spring Boot owns the hiring workflow, explainable matching, resume extraction, RAG retrieval and assistant actions. Ranking models suggest. People decide.</p>
    <div class="note">The assistant can greet, answer the live date, fetch lists, post a job, upload a JD or resume, compare role fit, create follow-ups, and ask with options when a hiring choice is incomplete. It does not hire or reject anyone on its own.</div>
    <h3>Contents</h3>
    <ol>
      <li>Start here: UI folder, backend folder, ports</li>
      <li>Current Recruit CRM feature coverage</li>
      <li>High-level design</li>
      <li>UI architecture</li>
      <li>Backend architecture</li>
      <li>Low-level design</li>
      <li>Hiring and assistant workflows</li>
      <li>Data, security and runtime</li>
      <li>Future AI plan</li>
    </ol>
  </section>

  <section class="section">
    <h2>2. Recruit CRM feature coverage</h2>
    <p>Recruit CRM is a commercial ATS + CRM used here as the feature benchmark. The table records what this product already supports, what is partial, and what belongs on the roadmap.</p>
    <table>
      <thead><tr><th>Capability</th><th>SmartRecruitAssistant today</th><th>Status</th></tr></thead>
      <tbody>
        <tr><td>Recruiter workspace and login</td><td>JWT login, recruiter and admin demo users, protected routes</td><td><span class="pill ok">Implemented</span></td></tr>
        <tr><td>Jobs / requisitions</td><td>Create, list, open, close, required and preferred skills, posted date</td><td><span class="pill ok">Implemented</span></td></tr>
        <tr><td>Candidate database</td><td>Create, search, filter, consent, profile, skill list</td><td><span class="pill ok">Implemented</span></td></tr>
        <tr><td>Resume parsing</td><td>PDF, DOCX and TXT extraction with recruiter review</td><td><span class="pill ok">Implemented</span></td></tr>
        <tr><td>AI matching</td><td>Explainable rule score plus ONNX shortlist probability</td><td><span class="pill ok">Implemented</span></td></tr>
        <tr><td>Pipeline</td><td>Applied, screening, shortlisted, interview, selected, rejected</td><td><span class="pill ok">Implemented</span></td></tr>
        <tr><td>Interviews</td><td>Schedule, round name, cancel, feedback and rating</td><td><span class="pill ok">Implemented</span></td></tr>
        <tr><td>Follow-ups</td><td>Create, overdue detection, complete, assistant create/complete</td><td><span class="pill ok">Implemented</span></td></tr>
        <tr><td>Analytics and insights</td><td>Dashboard KPIs, drop-off, ECharts, model status</td><td><span class="pill ok">Implemented</span></td></tr>
        <tr><td>AI assistant</td><td>Chat, RAG, job post, JD/resume upload, role match, option chips</td><td><span class="pill ok">Implemented</span></td></tr>
        <tr><td>Candidate 360</td><td>Journey, rounds, interview history, skill-level and role-match charts</td><td><span class="pill ok">Implemented</span></td></tr>
        <tr><td>Client / company CRM</td><td>Companies, contacts, deals and account notes</td><td><span class="pill plan">Roadmap</span></td></tr>
        <tr><td>Outreach sequences</td><td>Email, LinkedIn, SMS campaigns</td><td><span class="pill plan">Roadmap</span></td></tr>
        <tr><td>Hiring manager portal</td><td>Client review, structured feedback, submissions</td><td><span class="pill plan">Roadmap</span></td></tr>
        <tr><td>Billing and placements</td><td>Invoices, commissions, contractor timesheets</td><td><span class="pill plan">Roadmap</span></td></tr>
        <tr><td>Calendar and video</td><td>Google/Outlook calendar and meeting links</td><td><span class="pill partial">Partial — local schedule only</span></td></tr>
        <tr><td>Workflow automation builder</td><td>No-code trigger/action recipes</td><td><span class="pill partial">Partial — assistant actions and follow-up scheduler</span></td></tr>
      </tbody>
    </table>
    <p>The current product is an internal hiring CRM: jobs, candidates, matching, pipeline, interviews, follow-ups and an HR assistant. Agency revenue features from Recruit CRM are future scope.</p>
  </section>

  <section class="section">
    <h2>3. High-level design</h2>
    <p>The recruiter works in the browser. The UI calls a JWT-protected REST API. Spring Boot reads and writes MySQL, stores uploaded files, ranks candidates in process, and optionally asks a local or hosted LLM. Date answers and job posted dates come from the server clock.</p>
    <img class="diagram" src="../diagrams/00-start-here.svg" alt="Where the UI and API run"/>
    <img class="diagram" src="../diagrams/11-hld-basic.svg" alt="Basic HLD"/>
    <img class="diagram" src="../diagrams/01-hld-context.svg" alt="HLD system context"/>
    <img class="diagram" src="../diagrams/02-hld-containers.svg" alt="HLD runtime containers"/>
    <h3>Design principles</h3>
    <ul>
      <li>Java owns business rules. Python is optional and offline.</li>
      <li>Matching stays explainable: skills, experience and location are visible.</li>
      <li>The assistant uses live hiring data. It does not invent a hiring decision.</li>
      <li>When a required field is missing, the assistant asks with options.</li>
    </ul>
  </section>

  <section class="section">
    <h2>4. UI architecture</h2>
    <p>The React 18 application uses Vite, React Router, Axios and Apache ECharts. Private routes sit behind JWT session state. The shell provides navigation, candidate search, job creation and a direct path into the assistant.</p>
    <img class="diagram" src="../diagrams/13-ui-basic.svg" alt="Basic UI architecture"/>
    <img class="diagram" src="../diagrams/03-ui-architecture.svg" alt="UI architecture"/>
    <table>
      <thead><tr><th>Surface</th><th>Responsibility</th></tr></thead>
      <tbody>
        <tr><td>Dashboard</td><td>Hiring KPIs, meetings, follow-up attention, assistant entry</td></tr>
        <tr><td>Jobs</td><td>Open roles, posted date, match and ask-assistant actions</td></tr>
        <tr><td>Candidates / profile</td><td>Search, resume upload, skill map, role match, rounds, interviews</td></tr>
        <tr><td>Matching / pipeline</td><td>Ranked fit and stage movement</td></tr>
        <tr><td>Interviews / follow-ups</td><td>Schedule, feedback, overdue queue</td></tr>
        <tr><td>AI Assistant</td><td>Chat desk for match levels, scheduling, screening and follow-ups</td></tr>
        <tr><td>Email Assistant / Initial Screen</td><td>Screening invites and typed JD interview evaluation</td></tr>
        <tr><td>Analytics / insights</td><td>Funnel, drop-off and model health</td></tr>
      </tbody>
    </table>
  </section>

  <section class="section">
    <h2>5. Backend architecture</h2>
    <p>Spring Boot 3 on Java 21 exposes `/api/v1`. Controllers stay thin. Services own hiring rules. Repositories use JPA. Flyway applies schema. ONNX Runtime loads the ranking model inside the same process.</p>
    <img class="diagram" src="../diagrams/14-backend-basic.svg" alt="Basic backend architecture"/>
    <img class="diagram" src="../diagrams/04-backend-architecture.svg" alt="Backend architecture"/>
    <h3>Main modules</h3>
    <ul>
      <li>AuthService and JWT filter for stateless login</li>
      <li>JobService, CandidateService, ApplicationService, InterviewService, FollowUpService</li>
      <li>MatchingService, RuleBasedMatcher, OnnxMatchPredictor, ModelTrainingService</li>
      <li>ResumeService for document text extraction</li>
      <li>ScreeningService for JD validation, journey and insight</li>
      <li>InitialScreenAgentService for typed JD interviews and candidate updates</li>
      <li>EmailAssistantService for screening invite checks and local outbox or SMTP</li>
      <li>AssistantService, RagIndexService and LlmGateway for HR desk operations, match levels and scheduling</li>
      <li>FollowUpScheduler for overdue visibility</li>
    </ul>
  </section>

  <section class="section">
    <h2>6. Low-level design</h2>
    <h3>6.1 Assistant request path</h3>
    <p>A chat turn may be a question, a confirmed option, or a file. The HR desk handles match levels, interview scheduling, stage moves, screening emails and follow-ups before any LLM call. A yes or can-you-schedule reply runs the pending action. Other hiring questions retrieve RAG chunks and ask the LLM for a short grounded reply. Writes go through the same domain services used by the UI.</p>
    <img class="diagram" src="../diagrams/12-lld-basic.svg" alt="Basic LLD"/>
    <img class="diagram" src="../diagrams/05-lld-assistant.svg" alt="LLD assistant path"/>
    <h3>6.2 Matching and learning</h3>
    <p>The rule engine scores skills 60%, experience 25% and location 15%. Eight features feed the logistic model. Final rank is 70% rule score and 30% model probability. Recruiter outcomes become training feedback. After committed hiring-data changes, Java retrains and reloads ONNX.</p>
    <img class="diagram" src="../diagrams/06-lld-matching.svg" alt="LLD matching loop"/>
  </section>

  <section class="section">
    <h2>7. Workflows</h2>
    <h3>7.1 Hiring workflow</h3>
    <p>A recruiter posts a job, sources or uploads candidates, reviews ranked matches, starts the initial screen, schedules interviews, and records the human decision. Follow-ups and insights keep the queue moving.</p>
    <img class="diagram" src="../diagrams/07-hiring-workflow.svg" alt="Hiring workflow"/>
    <h3>7.2 Assistant HR workflow</h3>
    <p>The assistant behaves like an HR desk. It answers from the live clock and live records, posts jobs with the server date, uploads files, compares role fit, and asks the recruiter to choose when the next write is ambiguous.</p>
    <img class="diagram" src="../diagrams/08-assistant-workflow.svg" alt="Assistant workflow"/>
    <table>
      <thead><tr><th>Recruiter action</th><th>System behavior</th></tr></thead>
      <tbody>
        <tr><td>Ask “what the date?”</td><td>Return the live server date and time. Do not ask the small LLM to invent a date.</td></tr>
        <tr><td>Post a job with a description</td><td>Parse title, skills, location and experience. Save OPEN. Stamp createdAt. Offer screening.</td></tr>
        <tr><td>Upload a JD</td><td>Read the file, draft the role, ask to post or screen only.</td></tr>
        <tr><td>Upload a resume</td><td>Extract profile, score open roles, show a match chart, ask to save or apply.</td></tr>
        <tr><td>Ask for jobs or candidates</td><td>Fetch live lists with match level and show clickable cards.</td></tr>
        <tr><td>Ask for match level</td><td>Score every active candidate and return STRONG, REVIEW or WEAK.</td></tr>
        <tr><td>Schedule an interview</td><td>Confirm the candidate and role, then create the interview and move the application to Interview.</td></tr>
        <tr><td>Complete or create a follow-up</td><td>Update MySQL after the recruiter confirms when more than one task matches.</td></tr>
      </tbody>
    </table>
  </section>

  <section class="section">
    <h2>8. Data, security and runtime</h2>
    <img class="diagram" src="../diagrams/09-data-model.svg" alt="Data model"/>
    <h3>Security</h3>
    <ul>
      <li>JWT bearer tokens, BCrypt password hashes, recruiter and admin roles</li>
      <li>CORS limited to local UI origins</li>
      <li>Upload limit 5 MB; PDF, DOCX and TXT only</li>
      <li>Consent flag blocks contact and application when missing</li>
    </ul>
    <h3>Runtime map</h3>
    <table>
      <thead><tr><th>Component</th><th>Default</th><th>Local alternate</th></tr></thead>
      <tbody>
        <tr><td>Frontend</td><td>http://localhost:5173</td><td>http://localhost:5174</td></tr>
        <tr><td>Backend</td><td>http://localhost:8080</td><td>http://localhost:8088</td></tr>
        <tr><td>MySQL</td><td>localhost:3306</td><td>same</td></tr>
        <tr><td>Ollama</td><td>http://127.0.0.1:11434</td><td>same</td></tr>
        <tr><td>Swagger</td><td>/swagger-ui.html</td><td>same host as backend</td></tr>
      </tbody>
    </table>
  </section>

  <section class="section">
    <h2>9. Future plan and AI ideas</h2>
    <p>The next architecture keeps the same guardrail: AI prepares, ranks, drafts and reminds. A recruiter confirms every hire, reject, send and client submission.</p>
    <img class="diagram" src="../diagrams/10-future-ai.svg" alt="Future AI roadmap"/>
    <table>
      <thead><tr><th>Horizon</th><th>AI idea</th><th>Why it matters</th></tr></thead>
      <tbody>
        <tr><td>Near term</td><td>Stronger local chat model with the same RAG contract</td><td>Better open questions without changing hiring ownership</td></tr>
        <tr><td>Near term</td><td>Resume Intelligence Agent</td><td>Cleaner skill levels, duplicate detection, profile completion</td></tr>
        <tr><td>Near term</td><td>JD Quality Reviewer</td><td>Flag missing skills, experience and location before a job is posted</td></tr>
        <tr><td>Mid term</td><td>Interview Copilot</td><td>Suggest slots, question banks and structured notes</td></tr>
        <tr><td>Mid term</td><td>Follow-up Writer</td><td>Draft candidate emails; recruiter approves send</td></tr>
        <tr><td>Mid term</td><td>Candidate Rediscovery</td><td>Surface past applicants when a similar job opens</td></tr>
        <tr><td>Later</td><td>Hiring manager portal and submission agent</td><td>Share shortlists and collect client feedback</td></tr>
        <tr><td>Later</td><td>Fairness monitor</td><td>Watch score drift and keep protected attributes out of ranking</td></tr>
        <tr><td>Later</td><td>Agency CRM extensions</td><td>Companies, contacts, submissions and placement tracking</td></tr>
      </tbody>
    </table>
    <div class="note">Future agents should call the same domain services, write an activity record, and stop for approval whenever the action contacts a person or changes a hiring stage.</div>
  </section>

  <section class="section">
    <h2>10. How to run</h2>
    <p>Full commands live in the project README and in this folder’s README. The short path is:</p>
    <ol>
      <li>Start MySQL and create the <code>smart_recruit_assistant</code> database.</li>
      <li>Start the Spring Boot API from the <code>backend</code> folder.</li>
      <li>Start the React UI from the <code>frontend</code> folder.</li>
      <li>Or run <code>./scripts/start-local.sh</code> from the project root.</li>
      <li>Optional: start Ollama and pull <code>llama3.2:1b</code>.</li>
      <li>Sign in as <code>alea@smartrecruit.local</code> / <code>Password123!</code>.</li>
    </ol>
    <p class="footer">SmartRecruitAssistant architecture dossier · HLD, LLD, workflows, Recruit CRM coverage and AI roadmap · 14 December 2026</p>
  </section>
</body>
</html>
'''


def write_mermaid_sources():
    mermaid = {
        "hld-context.mmd": """flowchart LR
  Recruiter --> UI[React UI]
  UI --> API[Spring Boot API]
  API --> DB[(MySQL)]
  API --> Files[Resume store]
  API --> ONNX[ONNX Runtime]
  API --> RAG[RAG index]
  RAG --> LLM[Ollama or OpenAI]
""",
        "assistant-workflow.mmd": """flowchart TD
  Message[Recruiter message or file] --> Router[AssistantService]
  Router --> Direct[Greeting, date, lists, complete job post]
  Router --> Options[Ask with options when unclear]
  Router --> RAG[Retrieve hiring context]
  RAG --> LLM[Short grounded answer]
  Options --> Write[Domain services write MySQL]
  Direct --> UI[Chat cards, charts, next actions]
""",
        "matching-loop.mmd": """flowchart LR
  Profile[Job and candidate] --> Rules[RuleBasedMatcher]
  Rules --> Features[Eight features]
  Features --> Model[ONNX logistic model]
  Rules --> Rank[70/30 final rank]
  Model --> Rank
  Rank --> Human[Recruiter decision]
  Human --> Feedback[match_feedback]
  Feedback --> Retrain[Java retrainer]
  Retrain --> Model
""",
    }
    folder = SOURCE / "mermaid"
    folder.mkdir(parents=True, exist_ok=True)
    for name, text in mermaid.items():
        (folder / name).write_text(text, encoding="utf-8")


def main():
    DIAGRAMS.mkdir(parents=True, exist_ok=True)
    write_diagrams()
    write_mermaid_sources()
    (SOURCE / "architecture.html").write_text(HTML, encoding="utf-8")
    print("Wrote diagrams and HTML")


if __name__ == "__main__":
    main()
