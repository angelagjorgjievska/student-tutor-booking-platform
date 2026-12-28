import { Star, CornerDownRight, ChevronDown } from 'lucide-react'
import { useId, useState } from 'react'
import {saveTutorReply, deleteTutorReply,} from '../api/reviewApi.js'

function TutorReview({ review, tutorName, canReply = false, onUpdated }) {
    const replyInputId = useId()

    const [isEditingReply, setIsEditingReply] = useState(false)
    const [isDeleteConfirmationOpen, setIsDeleteConfirmationOpen] =
        useState(false)
    const [replyDraft, setReplyDraft] = useState('')
    const [isSubmittingReply, setIsSubmittingReply] = useState(false)
    const [replyError, setReplyError] = useState('')

    function handleOpenReply() {
        if (isSubmittingReply || !canReply) return

        setReplyDraft(review.tutorReply ?? '')
        setReplyError('')
        setIsDeleteConfirmationOpen(false)
        setIsEditingReply(true)
    }

    function handleCancelReply() {
        if (isSubmittingReply) return

        setIsEditingReply(false)
        setReplyError('')
    }

    async function handleSaveReply(event) {
        event.preventDefault()

        if (isSubmittingReply || !canReply) return

        setReplyError('')

        const trimmedReply = replyDraft.trim()

        if (!trimmedReply) {
            setReplyError('Please enter a reply.')
            return
        }

        if (trimmedReply.length > 1000) {
            setReplyError('Reply must not exceed 1000 characters.')
            return
        }

        setIsSubmittingReply(true)

        try {
            const updatedReview = await saveTutorReply(
                review.id,
                trimmedReply
            )

            onUpdated(updatedReview)
            setIsEditingReply(false)
        } catch (error) {
            setReplyError(error.message || 'Unable to save your reply.')
        } finally {
            setIsSubmittingReply(false)
        }
    }

    function handleOpenDeleteReply() {
        if (isSubmittingReply || !canReply) return

        setReplyError('')
        setIsDeleteConfirmationOpen(true)
    }

    function handleCloseDeleteReply() {
        if (isSubmittingReply) return

        setIsDeleteConfirmationOpen(false)
        setReplyError('')
    }

    async function handleDeleteReply() {
        if (
            isSubmittingReply ||
            !canReply ||
            !isDeleteConfirmationOpen
        ) {
            return
        }

        setReplyError('')
        setIsSubmittingReply(true)

        try {
            await deleteTutorReply(review.id)

            onUpdated({
                ...review,
                tutorReply: null,
                tutorRepliedAt: null,
            })

            setIsDeleteConfirmationOpen(false)
        } catch (error) {
            setReplyError(error.message || 'Unable to delete your reply.')
        } finally {
            setIsSubmittingReply(false)
        }
    }

    const studentName =
        `${review.studentName ?? ''} ${review.studentSurname ?? ''}`.trim()

    const initials = (
        (review.studentName?.charAt(0) ?? '') +
        (review.studentSurname?.charAt(0) ?? '')
    ).toUpperCase() || 'S'

    const createdAt = review.createdAt ? new Date(review.createdAt) : null
    const reviewDate = createdAt && !Number.isNaN(createdAt.getTime())
        ? new Intl.DateTimeFormat('en-GB', {
            day: 'numeric',
            month: 'short',
            year: 'numeric',
        }).format(createdAt)
        : ''

    const comment = review.comment?.trim()
    const tutorInitials = tutorName
        ?.split(/\s+/)
        .slice(0, 2)
        .map((name) => name.charAt(0))
        .join('')
        .toUpperCase() || 'T'

    return (
        <article className="tutor-review">
            <div className="tutor-review-avatar" aria-hidden="true">
                {initials}
            </div>

            <div className="tutor-review-body">
                <div className="tutor-review-top">
                    <header className="tutor-review-heading">
                        <h3>{studentName || 'Student'}</h3>
                        <span>{review.subjectName}</span>
                    </header>

                    <div className="tutor-review-meta">
                        <span
                            className="rating-stars"
                            role="img"
                            aria-label={`${review.rating} out of 5 stars`}
                        >
                            {[1, 2, 3, 4, 5].map((star) => (
                                <Star
                                    key={star}
                                    size={14}
                                    aria-hidden="true"
                                    fill={star <= review.rating ? 'currentColor' : 'none'}
                                    className={star <= review.rating ? '' : 'rating-star-base'}
                                />
                            ))}
                        </span>

                        {reviewDate && (
                            <time dateTime={review.createdAt}>{reviewDate}</time>
                        )}
                    </div>
                </div>

                {comment && <p>{comment}</p>}

                {!canReply && review.tutorReply && (
                    <details className="public-review-response">
                        <summary>
                            Tutor’s response
                            <ChevronDown size={16} aria-hidden="true" />
                        </summary>

                        <div className="public-review-response-content">
                            <div className="public-review-response-author">
                                <span className="tutor-review-avatar" aria-hidden="true">
                                    {tutorInitials}
                                </span>

                                <strong>{tutorName || 'Tutor'}</strong>

                                {review.tutorRepliedAt && (
                                    <time dateTime={review.tutorRepliedAt}>
                                        {new Intl.DateTimeFormat('en-GB', {
                                            day: 'numeric',
                                            month: 'short',
                                            year: 'numeric',
                                        }).format(new Date(review.tutorRepliedAt))}
                                    </time>
                                )}
                                <p>{review.tutorReply}</p>
                            </div>
                        </div>
                    </details>
                )}

                {canReply && review.tutorReply && (
                    <div className="tutor-review-reply">
                        <div className="tutor-review-reply-heading">
                            <strong>
                                <CornerDownRight size={15} aria-hidden="true" />
                                Tutor’s response
                            </strong>

                            {review.tutorRepliedAt && (
                                <time dateTime={review.tutorRepliedAt}>
                                    {new Intl.DateTimeFormat('en-GB', {
                                        day: 'numeric',
                                        month: 'short',
                                        year: 'numeric',
                                    }).format(new Date(review.tutorRepliedAt))}
                                </time>
                            )}
                        </div>

                        <p>{review.tutorReply}</p>
                    </div>
                )}

                {canReply && (
                    <div className="tutor-review-reply-management">
                        {isEditingReply ? (
                            <form
                                className="tutor-review-reply-form"
                                onSubmit={handleSaveReply}
                                aria-busy={isSubmittingReply}
                            >
                                <label htmlFor={replyInputId}>
                                    Your public response
                                </label>

                                <textarea
                                    id={replyInputId}
                                    value={replyDraft}
                                    onChange={(event) =>
                                        setReplyDraft(event.target.value)
                                    }
                                    placeholder="Write a thoughtful response to your student..."
                                    maxLength={1000}
                                    rows={4}
                                    required
                                    disabled={isSubmittingReply}
                                    autoFocus
                                />

                                <div className="tutor-review-reply-form-footer">
                    <span className="tutor-review-reply-count">
                        {replyDraft.length}/1000
                    </span>

                                    <div className="tutor-review-reply-actions">
                                        <button
                                            type="button"
                                            className="tutor-review-reply-button"
                                            disabled={isSubmittingReply}
                                            onClick={handleCancelReply}
                                        >
                                            Back
                                        </button>

                                        <button
                                            type="submit"
                                            className="tutor-review-reply-button tutor-review-reply-primary"
                                            disabled={isSubmittingReply}
                                        >
                                            {isSubmittingReply
                                                ? 'Saving...'
                                                : review.tutorReply
                                                    ? 'Save changes'
                                                    : 'Publish reply'}
                                        </button>
                                    </div>
                                </div>
                            </form>
                        ) : isDeleteConfirmationOpen ? (
                            <div
                                className="tutor-review-reply-confirmation"
                                aria-busy={isSubmittingReply}
                            >
                                <p>
                                    Delete your response? The student’s review
                                    will remain unchanged.
                                </p>

                                <div className="tutor-review-reply-actions">
                                    <button
                                        type="button"
                                        className="tutor-review-reply-button"
                                        disabled={isSubmittingReply}
                                        onClick={handleCloseDeleteReply}
                                    >
                                        Back
                                    </button>

                                    <button
                                        type="button"
                                        className="tutor-review-reply-button tutor-review-reply-primary"
                                        disabled={isSubmittingReply}
                                        onClick={handleDeleteReply}
                                    >
                                        {isSubmittingReply
                                            ? 'Deleting...'
                                            : 'Confirm deletion'}
                                    </button>
                                </div>
                            </div>
                        ) : (
                            <div className="tutor-review-reply-actions">
                                <button
                                    type="button"
                                    className="tutor-review-reply-button"
                                    onClick={handleOpenReply}
                                >
                                    {review.tutorReply ? 'Edit reply' : 'Reply'}
                                </button>

                                {review.tutorReply && (
                                    <button
                                        type="button"
                                        className="tutor-review-reply-button"
                                        onClick={handleOpenDeleteReply}
                                    >
                                        Delete reply
                                    </button>
                                )}
                            </div>
                        )}

                        {replyError && (
                            <p className="tutor-review-reply-error" role="alert">
                                {replyError}
                            </p>
                        )}
                    </div>
                )}
            </div>
        </article>
    )
}

export default TutorReview
