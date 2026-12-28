ALTER TABLE booking_issues
    ADD COLUMN tutor_response VARCHAR(1000),
    ADD COLUMN tutor_responded_at TIMESTAMP,
    ADD COLUMN tutor_response_updated_at TIMESTAMP;

ALTER TABLE booking_history
    ADD COLUMN booking_issue_id BIGINT;

ALTER TABLE booking_history
    ADD CONSTRAINT fk_booking_history_issue
        FOREIGN KEY (booking_issue_id)
            REFERENCES booking_issues(id);

CREATE INDEX idx_booking_history_issue_created
    ON booking_history (booking_issue_id, created_at, id);