-- Reviews are retained when an outcome changes. Only completed lessons count.
UPDATE tutor_profiles tutor
SET average_rating = COALESCE((
    SELECT AVG(review.rating)::double precision
    FROM reviews review
    JOIN bookings booking ON booking.id = review.booking_id
    WHERE review.tutor_id = tutor.id AND booking.status = 'COMPLETED'
), 0.0);
