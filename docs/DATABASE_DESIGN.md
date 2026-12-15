# Database design

Flyway migration `V1__schema.sql` creates:

- users
- skills
- candidates
- candidate_skills
- jobs
- job_skills
- applications
- application_status_history
- interviews
- follow_ups
- activities
- match_results
- match_feedback

Important constraints:

- Unique candidate email
- Unique user email
- Unique skill normalized name
- Unique candidate + job application
- Unique job + skill pair
- Indexes on candidate location, experience, active flag, job status, application status, interview schedule and follow-up due date

See [../design/ER_DIAGRAM.md](../design/ER_DIAGRAM.md).
