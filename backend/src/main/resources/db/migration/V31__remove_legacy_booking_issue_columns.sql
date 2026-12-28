-- Check that legacy reports and their resolution text were preserved.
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
                FROM booking_issues issue
                WHERE issue.booking_id = b.id
                  AND issue.issue_type = COALESCE(b.issue_type, 'OTHER')
                  AND issue.description
                    IS NOT DISTINCT FROM b.issue_description
                  AND (
                    b.issue_resolution IS NULL
                        OR issue.resolution
                        IS NOT DISTINCT FROM b.issue_resolution
                        OR issue.resolved_at > b.issue_resolved_at
                    )
            )
        ) THEN
            RAISE EXCEPTION
                'Some legacy reports or resolution explanations have not been preserved. Legacy columns were not removed.';
        END IF;
    END
$$;

ALTER TABLE bookings
    DROP COLUMN issue_type,
    DROP COLUMN issue_reported_by,
    DROP COLUMN issue_description,
    DROP COLUMN issue_status,
    DROP COLUMN issue_resolution,
    DROP COLUMN issue_resolved_at,
    DROP COLUMN issue_resolved_by_id;