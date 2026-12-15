CREATE TABLE email_messages (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    application_id BIGINT NULL,
    candidate_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    recipient VARCHAR(180) NOT NULL,
    subject VARCHAR(220) NOT NULL,
    body TEXT NOT NULL,
    email_type VARCHAR(40) NOT NULL,
    status VARCHAR(20) NOT NULL,
    skip_reason VARCHAR(255),
    delivery_channel VARCHAR(40) NOT NULL,
    sent_by BIGINT,
    sent_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_email_application FOREIGN KEY (application_id) REFERENCES applications (id),
    CONSTRAINT fk_email_candidate FOREIGN KEY (candidate_id) REFERENCES candidates (id),
    CONSTRAINT fk_email_job FOREIGN KEY (job_id) REFERENCES jobs (id),
    CONSTRAINT fk_email_user FOREIGN KEY (sent_by) REFERENCES users (id)
);

CREATE INDEX idx_email_job ON email_messages (job_id);
CREATE INDEX idx_email_status ON email_messages (status);
CREATE INDEX idx_email_type ON email_messages (email_type);
