CREATE TABLE initial_screen_sessions (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    application_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL,
    overall_score INT,
    recommendation VARCHAR(30),
    summary TEXT,
    created_by BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_screen_session_application FOREIGN KEY (application_id) REFERENCES applications (id),
    CONSTRAINT fk_screen_session_candidate FOREIGN KEY (candidate_id) REFERENCES candidates (id),
    CONSTRAINT fk_screen_session_job FOREIGN KEY (job_id) REFERENCES jobs (id),
    CONSTRAINT fk_screen_session_user FOREIGN KEY (created_by) REFERENCES users (id)
);

CREATE TABLE initial_screen_questions (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    session_id BIGINT NOT NULL,
    question_index INT NOT NULL,
    skill_name VARCHAR(80),
    prompt TEXT NOT NULL,
    answer_text TEXT,
    score INT,
    evaluation TEXT,
    answered_at TIMESTAMP NULL,
    CONSTRAINT fk_screen_question_session FOREIGN KEY (session_id) REFERENCES initial_screen_sessions (id),
    CONSTRAINT uk_screen_question UNIQUE (session_id, question_index)
);

CREATE INDEX idx_screen_session_candidate ON initial_screen_sessions (candidate_id);
CREATE INDEX idx_screen_session_job ON initial_screen_sessions (job_id);
