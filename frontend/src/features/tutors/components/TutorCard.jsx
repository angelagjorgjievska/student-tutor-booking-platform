import { formatCurrency, formatRating } from '../../../shared/utils/formatters.js'
import { ArrowRight, Star, Clock, Heart } from 'lucide-react'
import { getSession } from '../../../shared/utils/session.js'
import { Link } from 'react-router-dom'

function TutorCard({
                       tutor,
                       selectedSubjectId = '',
                       isSaved = false,
                       isSaving = false,
                       saveDisabled = true,
                       onToggleSave,
                   }) {
    const session = getSession()
    const isStudent = session?.user?.role === 'STUDENT'
    const initials =
        `${tutor.name?.[0] ?? ''}${tutor.surname?.[0] ?? ''}`

    const reviewCount = tutor.reviewCount ?? 0

    const rating = Math.max(0, Math.min(5, Number(tutor.averageRating) || 0))

    const priceSubjects = selectedSubjectId
        ? tutor.subjects?.filter(
            (subject) =>
                String(subject.subjectId) === String(selectedSubjectId)
        )
        : tutor.subjects

    const prices = priceSubjects
        ?.map((subject) => Number(subject.price))
        .filter((price) => Number.isFinite(price)) ?? []

    const minimumPrice = prices.length > 0 ? Math.min(...prices) : null

    return (
        <article className="tutor-card">
            {isStudent && (
                <button
                    type="button"
                    className="tutor-card-save"
                    disabled={saveDisabled}
                    aria-pressed={isSaved}
                    aria-busy={isSaving}
                    aria-label={
                        isSaved ? 'Remove from saved tutors' : 'Save tutor'
                    }
                    title={
                        isSaved ? 'Remove from saved tutors' : 'Save tutor'
                    }
                    data-saved={isSaved}
                    onClick={onToggleSave}
                >
                    <Heart
                        size={20}
                        aria-hidden="true"
                        fill={isSaved ? 'currentColor' : 'none'}
                    />
                </button>
            )}

            {!session && (
                <Link
                    className="tutor-card-save"
                    to="/login"
                    state={{ from: `/tutors/${tutor.userId}` }}
                    aria-label="Sign in to save tutor"
                    title="Sign in to save tutor"
                >
                    <Heart size={20} aria-hidden="true" />
                </Link>
            )}

            <div className="tutor-card-top">
                <div className="tutor-avatar">
                    {tutor.profileImageUrl ? (
                        <img
                            src={tutor.profileImageUrl}
                            alt={`${tutor.name} ${tutor.surname}`}
                        />
                    ) : (
                        initials
                    )}
                </div>

                <div className="tutor-info">
                    <h3>{tutor.name} {tutor.surname}</h3>

                    <p className="tutor-subject">
                        {tutor.headline}
                    </p>

                    <div className="rating-summary tutor-card-rating">
                        <div>
                            <span className="rating-stars" aria-hidden="true">
                                {[1, 2, 3, 4, 5].map((star) => {
                                    const fillPercentage =
                                        Math.max(0, Math.min(1, rating - (star - 1))) * 100

                                    return (
                                        <span className="rating-star-slot" key={star}>
                                            <Star
                                                size={14}
                                                className="rating-star-base"
                                            />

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

                            <strong>{formatRating(rating)}</strong>
                        </div>

                        <small>
                            ({reviewCount} {reviewCount === 1 ? 'review' : 'reviews'})
                        </small>
                    </div>
                </div>
            </div>

            <div className="subject-tags">
                {tutor.subjects?.map((subject) => (
                    <span
                        key={subject.subjectId}
                        data-selected={
                            String(subject.subjectId) === String(selectedSubjectId)
                        }
                    >
                        {subject.subjectName}
                    </span>
                ))}
            </div>

            <div className="tutor-card-availability">
                <span
                    className="availability"
                    data-status={tutor.availabilityLabel ?? 'none'}
                >
                    <Clock size={14} aria-hidden="true" />

                    {tutor.availabilityLabel ?? 'No available slots'}
                </span>
            </div>

            <div className="tutor-card-footer">
                <div className="price-summary">
                    <span>{selectedSubjectId ? 'Price' : 'From'}</span>

                    <strong>
                        {minimumPrice !== null
                            ? formatCurrency(minimumPrice)
                            : 'Price unavailable'}
                    </strong>

                    {minimumPrice !== null && <small>/ lesson</small>}
                </div>

                <div className="tutor-card-actions">
                    <Link
                        className="profile-button"
                        to={`/tutors/${tutor.userId}`}
                    >
                        Profile
                    </Link>

                    <Link
                        className="book-button"
                        to={`/tutors/${tutor.userId}/book`}
                    >
                        Book now
                        <ArrowRight size={16} aria-hidden="true" />
                    </Link>
                </div>
            </div>

        </article>
    )
}

export default TutorCard
