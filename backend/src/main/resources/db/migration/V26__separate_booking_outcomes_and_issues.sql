ALTER TABLE bookings
    ADD COLUMN not_held_reason VARCHAR(50),
    ADD COLUMN not_held_description VARCHAR(1000),
    ADD COLUMN issue_status VARCHAR(20);

ALTER TABLE bookings
    DROP CONSTRAINT IF EXISTS bookings_status_check;

ALTER TABLE bookings
    ADD CONSTRAINT bookings_status_check
        CHECK (status IN (
                          'BOOKED',
                          'IN_PROGRESS',
                          'COMPLETED',
                          'NOT_HELD',
                          'CANCELLED',
                          'DISPUTED'
            ));

ALTER TABLE bookings
    ADD CONSTRAINT bookings_not_held_reason_check
        CHECK (not_held_reason IN (
                                   'STUDENT_DID_NOT_ATTEND',
                                   'TUTOR_COULD_NOT_ATTEND',
                                   'TECHNICAL_PROBLEM',
                                   'OTHER'
            ));

ALTER TABLE bookings
    ADD CONSTRAINT bookings_issue_status_check
        CHECK (issue_status IN (
                                'OPEN',
                                'RESOLVED'
            ));

-- Tutor-recorded non-attendance belongs to the lesson outcome.
UPDATE bookings
SET status = 'NOT_HELD',
    not_held_reason = issue_type,
    not_held_description = issue_description,
    issue_type = NULL,
    issue_reported_by = NULL,
    issue_description = NULL,
    issue_status = NULL
WHERE status = 'DISPUTED'
  AND issue_reported_by = 'TUTOR'
  AND issue_type IN (
                     'STUDENT_DID_NOT_ATTEND',
                     'TUTOR_COULD_NOT_ATTEND'
    );

-- Preserve any other existing reports as open issues.
UPDATE bookings
SET issue_status = 'OPEN'
WHERE issue_type IS NOT NULL
  AND issue_status IS NULL;