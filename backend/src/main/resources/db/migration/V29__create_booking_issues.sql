CREATE TABLE booking_issues (
                                id BIGSERIAL PRIMARY KEY,

                                booking_id BIGINT NOT NULL,
                                slot_id BIGINT NOT NULL,
                                reported_by_user_id BIGINT,

                                issue_type VARCHAR(50) NOT NULL,
                                status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
                                description VARCHAR(1000),
                                reported_at TIMESTAMP,

                                resolution VARCHAR(1000),
                                resolved_by_user_id BIGINT,
                                resolved_at TIMESTAMP,

                                CONSTRAINT fk_booking_issues_booking
                                    FOREIGN KEY (booking_id)
                                        REFERENCES bookings(id),

                                CONSTRAINT fk_booking_issues_slot
                                    FOREIGN KEY (slot_id)
                                        REFERENCES availability_slots(id),

                                CONSTRAINT fk_booking_issues_reporter
                                    FOREIGN KEY (reported_by_user_id)
                                        REFERENCES users(id),

                                CONSTRAINT fk_booking_issues_resolver
                                    FOREIGN KEY (resolved_by_user_id)
                                        REFERENCES users(id),

                                CONSTRAINT uk_booking_issues_booking_slot
                                    UNIQUE (booking_id, slot_id),

                                CONSTRAINT booking_issues_status_check
                                    CHECK (status IN ('OPEN', 'RESOLVED')),

                                CONSTRAINT booking_issues_type_check
                                    CHECK (issue_type IN (
                                                          'STUDENT_DID_NOT_ATTEND',
                                                          'TUTOR_DID_NOT_ATTEND',
                                                          'TUTOR_COULD_NOT_ATTEND',
                                                          'TECHNICAL_PROBLEM',
                                                          'OTHER'
                                        ))
);

CREATE INDEX idx_booking_issues_status_id
    ON booking_issues (status, id);