-- Prevent assigning an old report to a potentially incorrect slot.
DO $$
    BEGIN
        IF EXISTS (
            SELECT 1
            FROM bookings b
            WHERE (
                b.issue_status IS NOT NULL
                    OR b.issue_type IS NOT NULL
                )
              AND NOT EXISTS (
                SELECT 1
                FROM booking_history h
                WHERE h.booking_id = b.id
                  AND h.action = 'ISSUE_REPORTED'
            )
              AND EXISTS (
                SELECT 1
                FROM booking_history h
                WHERE h.booking_id = b.id
                  AND h.action = 'RESCHEDULED'
            )
        ) THEN
            RAISE EXCEPTION
                'Some existing reports have rescheduled bookings without report history. Their original slots require review before migration.';
        END IF;
    END
$$;

INSERT INTO booking_issues (
    booking_id,
    slot_id,
    reported_by_user_id,
    issue_type,
    status,
    description,
    reported_at,
    resolution,
    resolved_by_user_id,
    resolved_at
)
SELECT
    b.id,

    COALESCE(report_history.new_slot_id, b.slot_id),

    COALESCE(
            report_history.changed_by_user_id,
            CASE b.issue_reported_by
                WHEN 'STUDENT' THEN b.student_id
                WHEN 'TUTOR' THEN tutor.user_id
                ELSE NULL
                END
    ),

    COALESCE(b.issue_type, 'OTHER'),
    COALESCE(b.issue_status, 'OPEN'),
    b.issue_description,
    report_history.created_at,
    b.issue_resolution,
    b.issue_resolved_by_id,
    b.issue_resolved_at

FROM bookings b

         JOIN tutor_profiles tutor
              ON tutor.id = b.tutor_id

         LEFT JOIN LATERAL (
    SELECT
        h.new_slot_id,
        h.changed_by_user_id,
        h.created_at
    FROM booking_history h
    WHERE h.booking_id = b.id
      AND h.action = 'ISSUE_REPORTED'
    ORDER BY h.created_at DESC, h.id DESC
    LIMIT 1
    ) report_history ON TRUE

WHERE b.issue_status IS NOT NULL
   OR b.issue_type IS NOT NULL;