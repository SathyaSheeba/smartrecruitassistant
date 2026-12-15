# Technical design

## Matching

Stage A is a Java rule engine:

- Required skill coverage, with a smaller preferred-skill contribution
- Experience fit against the job minimum and maximum
- Location fit, with remote jobs treated as compatible
- Weighted total using configurable properties

Stage B is a logistic regression model trained offline and exported to ONNX.

Features:

1. skill_overlap
2. required_coverage
3. experience_fit
4. location_match
5. recency_score
6. rejection_pressure
7. interview_history
8. prior_selected

Final score:

`0.70 * ruleScore + 0.30 * mlProbability * 100`

## Learning loop

Matching requests only score candidates. After a hiring-data change commits, `ModelTrainingService` retrains logistic regression from the seed CSV, `match_feedback` and current shortlist/interview/select/reject applications. The new coefficients are applied in `OnnxMatchPredictor`. This is incremental learning with human review, not autonomous hiring. `ml/retrain.py` can still rebuild the packaged ONNX file offline.

## Resume intelligence

PDF, DOCX and TXT files are parsed in Java. The extractor suggests name, email, experience and known skills. The recruiter reviews the preview and can correct the candidate profile.

## Security

- JWT authentication
- BCrypt password hashes
- Recruiter and admin roles
- Stateless API
- CORS limited to local frontend origins
