# Interview notes

## Why this architecture?

Java handles workflow, security and persistence. The model is a small classifier, so it can be exported to ONNX and loaded in the same Spring Boot process. That keeps laptop setup simple.

## How is a match score calculated?

Explain skill coverage, experience fit, location fit, configurable weights, then the ONNX probability blend. Show matched and missing skills.

## Why not let the model decide?

Hiring decisions need human review. The model only helps prioritize. Status changes are recorded with recruiter identity and timestamps.

## How does the system learn?

It stores labeled feature rows from recruiter decisions. Retraining is explicit and offline. That is safer and easier to explain than hidden online learning.

## How do you prevent duplicate work?

Unique candidate email, unique candidate-job application, and rediscovery that shows previous application history.

## How would you scale later?

Pagination already exists. Next steps are caching, search indexing, object storage and horizontal API replicas.
