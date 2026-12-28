import { getSession } from '../../../shared/utils/session.js'
import { createRequestError, requestWithToken } from '../../../shared/services/apiClient.js'

function requireReviewSession(allowedRoles, signInMessage, forbiddenMessage) {
    const session = getSession()

    if (!session?.token) {
        throw createRequestError(signInMessage, 401)
    }

    if (!allowedRoles.includes(session.user?.role)) {
        throw createRequestError(forbiddenMessage, 403)
    }

    return session
}

export async function createReview({ bookingId, rating, comment = '' }) {
    const session = requireReviewSession(
        ['STUDENT'],
        'Please sign in to submit a review.',
        'Only students can submit reviews.'
    )

    return requestWithToken(session.token, {
        url: '/reviews',
        method: 'POST',
        data: {
            bookingId,
            rating,
            comment: comment.trim(),
        },
    }, {
        expired: 'Please sign in again to submit your review.',
        failed: 'Unable to submit your review.',
    })
}

export async function getBookingReview(bookingId, signal) {
    const session = requireReviewSession(
        ['STUDENT', 'TUTOR'],
        'Please sign in to view this review.',
        'Only students and tutors can view booking reviews.'
    )

    return requestWithToken(session.token, {
        url: `/reviews/booking/${bookingId}`,
        signal,
    }, {
        expired: 'Please sign in again to view your review.',
        failed: 'Unable to load your review.',
    })
}

export async function saveTutorReply(reviewId, reply) {
    const session = requireReviewSession(
        ['TUTOR'],
        'Please sign in to reply.',
        'Only tutors can reply to reviews.'
    )

    return requestWithToken(session.token, {
        url: `/reviews/${reviewId}/reply`,
        method: 'PUT',
        data: {
            reply: reply.trim(),
        },
    }, {
        expired: 'Please sign in again to save your reply.',
        failed: 'Unable to save your reply.',
    })
}

export async function deleteTutorReply(reviewId) {
    const session = requireReviewSession(
        ['TUTOR'],
        'Please sign in to delete your reply.',
        'Only tutors can delete review replies.'
    )

    await requestWithToken(session.token, {
        url: `/reviews/${reviewId}/reply`,
        method: 'DELETE',
    }, {
        expired: 'Please sign in again to delete your reply.',
        failed: 'Unable to delete your reply.',
    })
}