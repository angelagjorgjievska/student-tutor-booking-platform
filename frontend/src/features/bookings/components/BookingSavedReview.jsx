import { Star } from 'lucide-react'

function BookingSavedReview({ review, dateLabel, showComment = Boolean(review.comment) }) {
    return (
        <>
            <div className="booking-saved-review-meta">
                <div className="booking-saved-review-rating">
                    <div
                        className="booking-review-stars booking-saved-review-stars"
                        role="img"
                        aria-label={`${review.rating} out of 5 stars`}
                    >
                        {[1, 2, 3, 4, 5].map((value) => (
                            <Star
                                key={value}
                                size={20}
                                aria-hidden="true"
                                data-filled={value <= review.rating}
                                fill={value <= review.rating ? 'currentColor' : 'none'}
                            />
                        ))}
                    </div>
                    <span aria-hidden="true">{review.rating} / 5</span>
                </div>
                {dateLabel && <time dateTime={review.createdAt}>{dateLabel}</time>}
            </div>
            {showComment && <p className="booking-saved-review-comment">{review.comment}</p>}
        </>
    )
}

export default BookingSavedReview
