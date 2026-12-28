import { useEffect, useState} from "react";
import { requestPublic } from '../../../shared/services/apiClient.js'
import TutorReview from "../../reviews/components/TutorReview.jsx";
import TutorReviewsSummary from "../../reviews/components/TutorReviewsSummary.jsx";

function TutorProfileReviews({ tutorId, tutorName, variant = 'profile' }) {
    const [reviews, setReviews] = useState([])
    const [status, setStatus] = useState('loading')

    const [selectedRating, setSelectedRating] = useState('ALL')
    const [sortOrder, setSortOrder] = useState('NEWEST')

    const isWorkspace = variant === 'workspace'

    const visibleReviews = reviews
        .filter((review) =>
            !isWorkspace ||
            selectedRating === 'ALL' ||
            review.rating === Number(selectedRating)
        )
        .sort((first, second) => {
            const dateDifference =
                new Date(second.createdAt).getTime() -
                new Date(first.createdAt).getTime()

            const newestFirst = dateDifference || second.id - first.id

            if (!isWorkspace) return newestFirst

            switch (sortOrder) {
                case 'OLDEST':
                    return -newestFirst

                case 'HIGHEST':
                    return second.rating - first.rating || newestFirst

                case 'LOWEST':
                    return first.rating - second.rating || newestFirst

                default:
                    return newestFirst
            }
        })

    useEffect(() => {
        const controller = new AbortController()

        // eslint-disable-next-line react-hooks/set-state-in-effect
        setStatus('loading')

        async function loadReviews() {
            try {
                const data = await requestPublic({
                    url: `/reviews/tutor/${tutorId}`,
                    signal: controller.signal,
                }, {
                    failed: 'Failed to load reviews.',
                })

                if (controller.signal.aborted) return

                if (!Array.isArray(data)) {
                    throw new Error('The server returned an invalid review list.')
                }

                setReviews(data)
                setStatus('success')
            } catch {
                if (controller.signal.aborted) return

                setStatus('error')
            }
        }

        void loadReviews()

        return () => controller.abort()
    }, [tutorId])

    function handleReviewUpdated(updatedReview) {
        setReviews((previous) =>
            previous.map((review) =>
                review.id === updatedReview.id
                    ? updatedReview
                    : review
            )
        )
    }

    return (
        <section
            className={
                isWorkspace
                    ? 'tutor-profile-reviews tutor-reviews-workspace'
                    : 'tutor-profile-reviews'
            }
            aria-label="Student reviews"
        >
            {!isWorkspace && <h2>Student reviews</h2>}

            {status === 'loading' && (
                <p role="status">Loading reviews...</p>
            )}

            {status === 'error' && (
                <p role="alert">Unable to load reviews.</p>
            )}

            {status === 'success' && (
                reviews.length === 0 ? (
                    <p>No reviews yet.</p>
                ) : (
                    <div className="tutor-reviews-layout">
                        <div className="tutor-reviews-overview">
                            {isWorkspace && (
                                <h2 className="tutor-reviews-eyebrow">
                                    Overall rating
                                </h2>
                            )}

                            <TutorReviewsSummary
                                reviews={reviews}
                            />
                        </div>

                        <div className="tutor-reviews-results">
                            {isWorkspace && (
                                <div className="tutor-reviews-controls">
                                    <label>
                                    <span className="tutor-reviews-control-label">
                                        Rating
                                    </span>

                                        <select
                                            value={selectedRating}
                                            onChange={(event) =>
                                                setSelectedRating(event.target.value)
                                            }
                                        >
                                            <option value="ALL">All ratings</option>

                                            {[5, 4, 3, 2, 1].map((rating) => (
                                                <option key={rating} value={rating}>
                                                    {rating} {rating === 1 ? 'star' : 'stars'}
                                                </option>
                                            ))}
                                        </select>
                                    </label>

                                    <label>
                                    <span className="tutor-reviews-control-label">
                                        Sort by
                                    </span>

                                        <select
                                            value={sortOrder}
                                            onChange={(event) =>
                                                setSortOrder(event.target.value)
                                            }
                                        >
                                            <option value="NEWEST">
                                                Most recent
                                            </option>
                                            <option value="OLDEST">
                                                Oldest first
                                            </option>
                                            <option value="HIGHEST">
                                                Highest rated
                                            </option>
                                            <option value="LOWEST">
                                                Lowest rated
                                            </option>
                                        </select>
                                    </label>
                                </div>
                            )}

                            {visibleReviews.length === 0 ? (
                                <p className="tutor-reviews-empty" role="status">
                                    No reviews with this rating yet.
                                </p>
                            ) : (
                                <div className="tutor-reviews-list">
                                    {visibleReviews.map((review) => (
                                        <TutorReview
                                            key={review.id}
                                            review={review}
                                            tutorName={tutorName}
                                            canReply={isWorkspace}
                                            onUpdated={handleReviewUpdated}
                                        />
                                    ))}
                                </div>
                            )}
                        </div>
                    </div>
                )
            )}
        </section>
    )
}

export default TutorProfileReviews