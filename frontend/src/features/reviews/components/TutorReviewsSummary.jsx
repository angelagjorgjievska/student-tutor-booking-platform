import { Star } from 'lucide-react'
import { formatNumber, formatRating } from '../../../shared/utils/formatters.js';

function TutorReviewsSummary({ reviews }) {
    const totalReviews = reviews.length

    if(totalReviews === 0) return null

    const averageRating = reviews.reduce((sum, review) => sum + review.rating, 0) / totalReviews

    return (
        <div className="tutor-reviews-summary">
            <div className="tutor-reviews-average">
                <strong>{formatRating(averageRating)}</strong>
                <span className="rating-stars" aria-hidden="true">
                    {[1, 2, 3, 4, 5].map((star) => {
                        const fillPercentage =
                            Math.max(0, Math.min(1, averageRating - (star - 1))) * 100

                        return (
                            <span className="rating-star-slot" key={star}>
                                <Star size={14} className="rating-star-base" />
                                <span
                                    className="rating-star-fill"
                                    style={{ width: `${fillPercentage}%` }}
                                >
                                    <Star size={14} fill="currentColor" />
                                </span>

                            </span>
                        )
                    })}
                </span>
                <span>
                    {formatNumber(totalReviews)} {totalReviews === 1 ? 'review' : 'reviews'}
                </span>
            </div>
            <div className="tutor-reviews-distribution">
                {[5, 4, 3, 2, 1].map((rating) => {
                    const count = reviews.filter((review) => review.rating === rating).length
                    const percentage = (count / totalReviews) * 100

                    return (
                        <div className="tutor-review-distribution-row" key={rating}>
                            <span>{rating}</span>
                            <Star size={12} fill="currentColor" aria-hidden="true" />
                            <progress
                                value={percentage}
                                max={100}
                                aria-label={`${rating} stars: ${count} of ${totalReviews} reviews`}
                            />
                            <span>{Math.round(percentage)}%</span>
                        </div>
                    )
                })}
            </div>
        </div>
    )
}

export default TutorReviewsSummary