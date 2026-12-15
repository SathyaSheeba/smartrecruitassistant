# API documentation

Base path: `/api/v1`

All endpoints except login and Swagger require `Authorization: Bearer <token>`.

| Module | Method | Path |
| --- | --- | --- |
| Auth | POST | `/auth/login` |
| Auth | GET | `/auth/me` |
| Candidates | POST | `/candidates` |
| Candidates | GET | `/candidates` |
| Candidates | GET | `/candidates/search` |
| Candidates | GET | `/candidates/{id}` |
| Candidates | PUT | `/candidates/{id}` |
| Candidates | DELETE | `/candidates/{id}` |
| Resume | POST | `/candidates/{id}/resume` |
| Jobs | POST | `/jobs` |
| Jobs | GET | `/jobs` |
| Jobs | GET | `/jobs/{id}` |
| Jobs | PUT | `/jobs/{id}` |
| Jobs | POST | `/jobs/{id}/close` |
| Jobs | POST | `/jobs/{id}/open` |
| Matching | GET | `/jobs/{jobId}/matches` |
| Rediscovery | GET | `/jobs/{jobId}/rediscovery` |
| Applications | POST | `/applications` |
| Applications | GET | `/applications` |
| Applications | PATCH | `/applications/{id}/status` |
| Interviews | POST | `/applications/{id}/interviews` |
| Interviews | GET | `/interviews` |
| Interviews | PUT | `/interviews/{id}` |
| Interviews | POST | `/interviews/{id}/cancel` |
| Interviews | POST | `/interviews/{id}/feedback` |
| Follow-ups | POST | `/follow-ups` |
| Follow-ups | GET | `/follow-ups` |
| Follow-ups | PATCH | `/follow-ups/{id}/complete` |
| Dashboard | GET | `/dashboard/summary` |
| Dashboard | GET | `/dashboard/insights` |
| Analytics | GET | `/dashboard/analytics` |
| Model | GET | `/ml/status` |
| Assistant | POST | `/assistant/ask` |
| Assistant | GET | `/assistant/status` |
| Assistant | GET | `/assistant/suggestions` |
| Assistant | POST | `/assistant/screen` |
| Assistant | POST | `/assistant/screen/{jobId}/start` |
| Assistant | POST | `/assistant/upload` |
| Email assistant | GET | `/email-assistant/status` |
| Email assistant | GET | `/email-assistant/outbox` |
| Email assistant | GET | `/email-assistant/jobs/{jobId}/check` |
| Email assistant | POST | `/email-assistant/jobs/{jobId}/send-screening` |
| Email assistant | GET | `/email-assistant/applications/{applicationId}/preview` |
| Initial screen | GET | `/initial-screen/jobs/{jobId}/candidates` |
| Initial screen | POST | `/initial-screen/sessions` |
| Initial screen | GET | `/initial-screen/sessions/{id}` |
| Initial screen | POST | `/initial-screen/sessions/{id}/answers` |
| Initial screen | POST | `/initial-screen/sessions/{id}/evaluate` |
| Initial screen | GET | `/initial-screen/candidates/{candidateId}` |
| Candidates | GET | `/candidates/{id}/journey` |
| Candidates | GET | `/candidates/{id}/insight` |

Candidate list supports `q`, `skill`, `location`, `availability`, `minExperience`, `maxExperience`, `page`, `size` and `sort`.

Errors use a standard body with timestamp, status, message, path and validation details.

Interactive docs: `/swagger-ui.html`
