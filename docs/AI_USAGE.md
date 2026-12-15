# AI usage

This document separates three things.

## 1. Application matching

The product uses:

- A Java rule-based matching algorithm
- A small pretrained logistic regression model exported to ONNX
- Resume text extraction with PDFBox and Apache POI

Candidate ranking still uses the Java rules and the ONNX logistic regression model. The menu assistant is separate: it uses a ChatGPT-style LLM plus RAG.

The training labels are synthetic recruiter-style examples, later supplemented by actual recruiter shortlist, interview, select and reject decisions. Synthetic data is not the same as real hiring outcomes.

The model ranks candidates for human review. It does not automatically reject anyone. Protected characteristics are not used.

The in-app AI Assistant lives in the menu. Questions go through RAG: the backend indexes candidates, jobs, job descriptions, applications, rounds and interviews, retrieves the closest documents with a local hashed embedding model, then asks an LLM to answer from that context. The LLM can be a local Ollama model such as `llama3.2:1b`, or OpenAI `gpt-4o-mini` when `OPENAI_API_KEY` is set. `GET /api/v1/assistant/status` shows whether the LLM and RAG index are ready. If the LLM is offline, the assistant falls back to the earlier rule-based answers and still returns the retrieved RAG sources. The assistant never makes the hiring decision.

The AI Assistant menu is a chat page. A recruiter can ask hiring questions and upload a file in the composer. Role and JD interview work lives on the Initial Screen page. That agent builds questions from the job and required skills, scores typed answers with a deterministic check for detail, skill mention, hands-on work and outcomes, then updates the candidate summary, application notes and a completed typed interview. Application status stays in screening until a recruiter decides. After screening starts, the email assistant checks consent, email address, screening status and duplicate sends, then sends the initial screening invite. If `MAIL_HOST` is set, mail goes out through SMTP. Otherwise the invite is stored in the local outbox so a laptop demo can still show the sent message. Candidate info shows the current round, status history, initial-screen evaluation and interview history. The model ranks profiles; the recruiter decides who moves forward.

## 2. Learning from process data

Each shortlist, interview, selection or rejection stores a feature snapshot in `match_feedback`. When candidate, job, resume, application or interview data changes, `ModelTrainingService` retrains logistic regression in Java from the seed CSV, stored feedback and current decisive applications. The new weights are exported to `data/runtime-candidate-match.onnx` and reloaded in ONNX Runtime. `ml/retrain.py` remains an optional offline seed-model refresh.

## 3. Development assistance

AI coding assistance may have been used for code suggestions, debugging, test drafting and documentation. That assistance is separate from the application's matching algorithm. The matching behavior can be explained from `RuleBasedMatcher`, `OnnxMatchPredictor` and `ml/train.py`.
