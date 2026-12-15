# SmartRecruitAssistant ER Diagram

```mermaid
erDiagram
    USERS ||--o{ JOBS : creates
    USERS ||--o{ FOLLOW_UPS : assigned
    USERS ||--o{ ACTIVITIES : records
    USERS ||--o{ APPLICATION_STATUS_HISTORY : changes
    CANDIDATES ||--o{ CANDIDATE_SKILLS : has
    SKILLS ||--o{ CANDIDATE_SKILLS : used_by
    JOBS ||--o{ JOB_SKILLS : requires
    SKILLS ||--o{ JOB_SKILLS : listed_on
    CANDIDATES ||--o{ APPLICATIONS : applies
    JOBS ||--o{ APPLICATIONS : receives
    APPLICATIONS ||--o{ APPLICATION_STATUS_HISTORY : tracks
    APPLICATIONS ||--o{ INTERVIEWS : schedules
    APPLICATIONS ||--o{ FOLLOW_UPS : related
    CANDIDATES ||--o{ FOLLOW_UPS : needs
    APPLICATIONS ||--o{ MATCH_FEEDBACK : labels
    JOBS ||--o{ MATCH_RESULTS : scores
    CANDIDATES ||--o{ MATCH_RESULTS : ranked
    CANDIDATES ||--o{ ACTIVITIES : mentioned
    APPLICATIONS ||--o{ ACTIVITIES : mentioned

    USERS {
        bigint id PK
        string email UK
        string role
    }
    CANDIDATES {
        bigint id PK
        string email UK
        decimal experience_years
        boolean consent_to_contact
        boolean active
    }
    SKILLS {
        bigint id PK
        string normalized_name UK
    }
    JOBS {
        bigint id PK
        string status
        decimal min_experience
    }
    APPLICATIONS {
        bigint id PK
        string status
        string rejection_reason
    }
    MATCH_FEEDBACK {
        bigint id PK
        double required_coverage
        int shortlisted
    }
```

Relationships:

- One candidate has many skills.
- One job has many required or preferred skills.
- Applications connect one candidate to one job and are unique per pair.
- Interviews, follow-ups and match feedback hang off the application whenever possible.
- Recruiters own follow-ups, activities and status history.
