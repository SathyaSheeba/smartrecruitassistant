# Scalability notes

The current design is intentionally simple for a laptop demo.

Future scale options:

- Cache dashboard summaries and job match results in Redis
- Add database indexes and covering queries for large candidate search
- Move resume files to object storage
- Run multiple Spring Boot instances behind a load balancer because the API is stateless
- Add a search index such as OpenSearch for skill and resume text search
- Retraining already runs after committed data changes. For larger datasets, move that work to a queue and export a new ONNX file instead of scoring from in-memory coefficients.
- Keep matching asynchronous for very large talent pools

These are future improvements. They are not required to run the project locally.
