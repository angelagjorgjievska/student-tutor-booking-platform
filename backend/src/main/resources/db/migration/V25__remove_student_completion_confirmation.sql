UPDATE bookings
SET status = 'COMPLETED'
WHERE status = 'AWAITING_STUDENT_CONFIRMATION';

UPDATE booking_history
SET previous_status = 'COMPLETED'
WHERE previous_status = 'AWAITING_STUDENT_CONFIRMATION';

UPDATE booking_history
SET new_status = 'COMPLETED'
WHERE new_status = 'AWAITING_STUDENT_CONFIRMATION';

ALTER TABLE bookings
    DROP CONSTRAINT IF EXISTS bookings_status_check;

ALTER TABLE bookings
    ADD CONSTRAINT bookings_status_check
        CHECK (status IN (
                          'BOOKED',
                          'IN_PROGRESS',
                          'COMPLETED',
                          'CANCELLED',
                          'DISPUTED'
            ));