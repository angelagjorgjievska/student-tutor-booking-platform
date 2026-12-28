-- Bookings remain BOOKED until the lesson outcome is recorded.
-- Recover the underlying outcome of legacy disputed history entries.
CREATE TEMP TABLE legacy_history_status ON COMMIT DROP AS
SELECT h.id,
       COALESCE(
           CASE WHEN h.previous_status IN ('BOOKED', 'IN_PROGRESS', 'COMPLETED', 'NOT_HELD', 'CANCELLED')
                THEN CASE WHEN h.previous_status = 'IN_PROGRESS' THEN 'BOOKED' ELSE h.previous_status END END,
           prior.status
       ) AS underlying_status
FROM booking_history h
LEFT JOIN LATERAL (
    SELECT CASE WHEN p.new_status = 'IN_PROGRESS' THEN 'BOOKED' ELSE p.new_status END AS status
    FROM booking_history p
    WHERE p.booking_id = h.booking_id AND p.id < h.id
      AND p.new_status IN ('BOOKED', 'IN_PROGRESS', 'COMPLETED', 'NOT_HELD', 'CANCELLED')
    ORDER BY p.id DESC
    LIMIT 1
) prior ON TRUE
WHERE h.previous_status = 'DISPUTED' OR h.new_status = 'DISPUTED';

CREATE TEMP TABLE legacy_booking_status ON COMMIT DROP AS
SELECT b.id,
       CASE WHEN latest.new_status = 'DISPUTED' THEN legacy.underlying_status
            WHEN latest.new_status = 'IN_PROGRESS' THEN 'BOOKED'
            ELSE latest.new_status END AS status
FROM bookings b
LEFT JOIN LATERAL (
    SELECT h.id, h.new_status
    FROM booking_history h
    WHERE h.booking_id = b.id
    ORDER BY h.id DESC
    LIMIT 1
) latest ON TRUE
LEFT JOIN legacy_history_status legacy ON legacy.id = latest.id
WHERE b.status = 'DISPUTED';

-- Stop for manual review when the old data cannot be recovered reliably.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM legacy_history_status WHERE underlying_status IS NULL)
       OR EXISTS (SELECT 1 FROM legacy_booking_status
                  WHERE status IS NULL OR status NOT IN ('BOOKED', 'COMPLETED', 'NOT_HELD', 'CANCELLED')) THEN
        RAISE EXCEPTION 'Legacy disputed statuses need manual review: no underlying status in booking history';
    END IF;
    IF EXISTS (
        SELECT 1 FROM legacy_booking_status b
        WHERE NOT EXISTS (SELECT 1 FROM booking_issues i WHERE i.booking_id = b.id)
    ) THEN
        RAISE EXCEPTION 'Legacy disputed bookings need manual review: associated issue is missing';
    END IF;
END
$$;

ALTER TABLE bookings DROP CONSTRAINT IF EXISTS bookings_status_check;

UPDATE bookings SET status = 'BOOKED' WHERE status = 'IN_PROGRESS';
UPDATE bookings b SET status = legacy.status
FROM legacy_booking_status legacy WHERE b.id = legacy.id;

UPDATE booking_history SET previous_status = 'BOOKED' WHERE previous_status = 'IN_PROGRESS';
UPDATE booking_history SET new_status = 'BOOKED' WHERE new_status = 'IN_PROGRESS';
UPDATE booking_history h
SET previous_status = CASE WHEN h.previous_status = 'DISPUTED' THEN legacy.underlying_status ELSE h.previous_status END,
    new_status = CASE WHEN h.new_status = 'DISPUTED' THEN legacy.underlying_status ELSE h.new_status END
FROM legacy_history_status legacy
WHERE h.id = legacy.id;

ALTER TABLE bookings ADD CONSTRAINT bookings_status_check
    CHECK (status IN ('BOOKED', 'COMPLETED', 'NOT_HELD', 'CANCELLED'));
