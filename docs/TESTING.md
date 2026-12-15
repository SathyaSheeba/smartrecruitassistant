# Testing

Run on Windows in PowerShell:

```powershell
cd backend
mvn test
```

Covered scenarios:

- Rule-based matching ranks a full skill match above a no-skill match
- Experience and location scoring
- ONNX model loads, predictions are reproducible, and Java fallback stays close to ONNX
- Overdue follow-up detection
- Unauthorized dashboard access
- Duplicate candidate email
- Invalid experience
- Job with no required skills
- Matching endpoint returns ranked scores
- Oversized resume rejection

`mvn test` was executed for this project and reported 11 tests, 0 failures. Re-run the command after any local change before claiming the suite is still green.
