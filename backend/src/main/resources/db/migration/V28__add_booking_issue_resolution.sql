ALTER TABLE bookings
    ADD COLUMN issue_resolution VARCHAR(1000),
    ADD COLUMN issue_resolved_at TIMESTAMP,
    ADD COLUMN issue_resolved_by_id BIGINT;

ALTER TABLE bookings
    ADD CONSTRAINT fk_bookings_issue_resolved_by
        FOREIGN KEY (issue_resolved_by_id)
            REFERENCES users(id);