CREATE TABLE users (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(180) NOT NULL,
    password_hash VARCHAR(120) NOT NULL,
    role VARCHAR(40) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE TABLE skills (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(80) NOT NULL,
    normalized_name VARCHAR(80) NOT NULL,
    CONSTRAINT uk_skills_name UNIQUE (name),
    CONSTRAINT uk_skills_normalized UNIQUE (normalized_name)
);

CREATE TABLE candidates (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(180) NOT NULL,
    phone VARCHAR(40),
    location VARCHAR(120),
    experience_years DECIMAL(4,1) NOT NULL DEFAULT 0,
    education VARCHAR(180),
    availability VARCHAR(40) NOT NULL DEFAULT 'AVAILABLE',
    consent_to_contact BOOLEAN NOT NULL DEFAULT TRUE,
    contact_preference VARCHAR(40) NOT NULL DEFAULT 'EMAIL',
    resume_file_name VARCHAR(255),
    resume_text TEXT,
    summary TEXT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    last_activity_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_candidates_email UNIQUE (email)
);

CREATE INDEX idx_candidates_location ON candidates (location);
CREATE INDEX idx_candidates_experience ON candidates (experience_years);
CREATE INDEX idx_candidates_active ON candidates (active);

CREATE TABLE candidate_skills (
    candidate_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,
    PRIMARY KEY (candidate_id, skill_id),
    CONSTRAINT fk_cs_candidate FOREIGN KEY (candidate_id) REFERENCES candidates (id),
    CONSTRAINT fk_cs_skill FOREIGN KEY (skill_id) REFERENCES skills (id)
);

CREATE TABLE jobs (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    title VARCHAR(160) NOT NULL,
    description TEXT NOT NULL,
    location VARCHAR(120),
    employment_type VARCHAR(40) NOT NULL,
    min_experience DECIMAL(4,1) NOT NULL,
    max_experience DECIMAL(4,1),
    salary_min INT,
    salary_max INT,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    created_by BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_jobs_user FOREIGN KEY (created_by) REFERENCES users (id)
);

CREATE INDEX idx_jobs_status ON jobs (status);

CREATE TABLE job_skills (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    job_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,
    required_flag BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_job_skill UNIQUE (job_id, skill_id),
    CONSTRAINT fk_js_job FOREIGN KEY (job_id) REFERENCES jobs (id),
    CONSTRAINT fk_js_skill FOREIGN KEY (skill_id) REFERENCES skills (id)
);

CREATE TABLE applications (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    candidate_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL,
    source VARCHAR(40) NOT NULL DEFAULT 'DIRECT',
    decision_notes VARCHAR(500),
    rejection_reason VARCHAR(500),
    applied_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_candidate_job UNIQUE (candidate_id, job_id),
    CONSTRAINT fk_app_candidate FOREIGN KEY (candidate_id) REFERENCES candidates (id),
    CONSTRAINT fk_app_job FOREIGN KEY (job_id) REFERENCES jobs (id)
);

CREATE INDEX idx_applications_status ON applications (status);

CREATE TABLE application_status_history (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    application_id BIGINT NOT NULL,
    from_status VARCHAR(30),
    to_status VARCHAR(30) NOT NULL,
    changed_by BIGINT,
    notes VARCHAR(500),
    changed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_hist_app FOREIGN KEY (application_id) REFERENCES applications (id),
    CONSTRAINT fk_hist_user FOREIGN KEY (changed_by) REFERENCES users (id)
);

CREATE TABLE interviews (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    application_id BIGINT NOT NULL,
    interviewer_name VARCHAR(120) NOT NULL,
    scheduled_at TIMESTAMP NOT NULL,
    duration_minutes INT NOT NULL DEFAULT 60,
    mode VARCHAR(40) NOT NULL DEFAULT 'VIDEO',
    status VARCHAR(30) NOT NULL DEFAULT 'SCHEDULED',
    feedback TEXT,
    rating INT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_int_app FOREIGN KEY (application_id) REFERENCES applications (id)
);

CREATE INDEX idx_interviews_scheduled ON interviews (scheduled_at);

CREATE TABLE follow_ups (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    candidate_id BIGINT NOT NULL,
    application_id BIGINT,
    assigned_to BIGINT NOT NULL,
    title VARCHAR(180) NOT NULL,
    notes VARCHAR(500),
    due_at TIMESTAMP NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    completed_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_fu_candidate FOREIGN KEY (candidate_id) REFERENCES candidates (id),
    CONSTRAINT fk_fu_app FOREIGN KEY (application_id) REFERENCES applications (id),
    CONSTRAINT fk_fu_user FOREIGN KEY (assigned_to) REFERENCES users (id)
);

CREATE INDEX idx_followups_due ON follow_ups (due_at);
CREATE INDEX idx_followups_status ON follow_ups (status);

CREATE TABLE activities (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    recruiter_id BIGINT,
    candidate_id BIGINT,
    application_id BIGINT,
    activity_type VARCHAR(40) NOT NULL,
    message VARCHAR(500) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_act_user FOREIGN KEY (recruiter_id) REFERENCES users (id),
    CONSTRAINT fk_act_candidate FOREIGN KEY (candidate_id) REFERENCES candidates (id),
    CONSTRAINT fk_act_app FOREIGN KEY (application_id) REFERENCES applications (id)
);

CREATE INDEX idx_activities_created ON activities (created_at);

CREATE TABLE match_results (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    job_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    rule_score DECIMAL(6,2) NOT NULL,
    ml_probability DECIMAL(6,4),
    final_score DECIMAL(6,2) NOT NULL,
    matched_skills VARCHAR(500),
    missing_skills VARCHAR(500),
    explanation VARCHAR(1000) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_mr_job FOREIGN KEY (job_id) REFERENCES jobs (id),
    CONSTRAINT fk_mr_candidate FOREIGN KEY (candidate_id) REFERENCES candidates (id)
);

CREATE INDEX idx_match_job_score ON match_results (job_id, final_score);

CREATE TABLE match_feedback (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    application_id BIGINT NOT NULL,
    skill_overlap DOUBLE NOT NULL,
    required_coverage DOUBLE NOT NULL,
    experience_fit DOUBLE NOT NULL,
    location_match DOUBLE NOT NULL,
    recency_score DOUBLE NOT NULL,
    rejection_pressure DOUBLE NOT NULL,
    interview_history DOUBLE NOT NULL,
    prior_selected DOUBLE NOT NULL,
    shortlisted INT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_mf_app FOREIGN KEY (application_id) REFERENCES applications (id)
);
