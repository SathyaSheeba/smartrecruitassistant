# Architecture

SmartRecruitAssistant is a Windows-runnable full-stack recruitment CRM.

The UI is the React app in `frontend\`. The backend is the Spring Boot API in `backend\`. On Windows, start both with `.\scripts\start-local.ps1`, then open the UI URL. After login, the Architecture page shows the basic HLD, LLD, UI and backend diagrams.

The complete HLD, LLD, UI, backend, workflow and future-plan pack is in [architecture/](architecture/README.md). The printable dossier is [architecture/SmartRecruitAssistant-Architecture.pdf](architecture/SmartRecruitAssistant-Architecture.pdf).

```text
React Vite UI
    |  HTTPS/JSON REST + JWT
Spring Boot API
    |-- Controllers
    |-- Services
    |-- Repositories / JPA
    |-- Rule-based matcher
    |-- ONNX Runtime predictor
    |-- RAG index and LLM gateway
    |-- Resume extractor
    |-- Follow-up scheduler
MySQL
File storage for resumes
Java in-process retrainer on data updates
Offline Python trainer -> optional ONNX refresh
```

Java owns the business workflow. The pretrained ONNX model is loaded inside Spring Boot, then retrained in Java whenever hiring data changes. Python remains an optional offline trainer.

## Layers

- Controller: HTTP mapping, validation and status codes
- Service: business rules, matching, pipeline, follow-ups and assistant actions
- Repository: database access
- Entity: JPA mapping
- DTO: API request and response shapes

Constructor injection is used throughout.

## Runtime on Windows

Default local ports are UI `5173` and API `8080`. If those ports are occupied, run the API on `8088` and the UI on `5174` with `$env:API_PROXY="http://localhost:8088"`. See the root README for the full Windows start sequence.
