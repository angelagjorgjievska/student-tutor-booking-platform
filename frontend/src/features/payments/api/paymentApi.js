import { getSession } from '../../../shared/utils/session.js'
import { createRequestError, requestWithToken } from '../../../shared/services/apiClient.js'

function requireSession({ role, signInMessage, forbiddenMessage }) {
    const session = getSession()

    if (!session?.token) {
        throw createRequestError(signInMessage, 401)
    }

    if (role && session.user?.role !== role) {
        throw createRequestError(forbiddenMessage, 403)
    }

    return session
}

export async function getBookingPayment(bookingId, signal) {
    const session = requireSession({
        signInMessage: 'Please sign in to view your payment.',
    })

    return requestWithToken(session.token, {
        url: `/payments/booking/${bookingId}`,
        signal,
    }, {
        expired: 'Please sign in again to view your payment.',
        failed: 'Unable to load your payment.',
    })
}

export async function refundBookingPayment(bookingId) {
    const session = requireSession({
        role: 'STUDENT',
        signInMessage: 'Please sign in to request a refund.',
        forbiddenMessage: 'Only students can request a refund.',
    })

    return requestWithToken(session.token, {
        method: 'POST',
        url: `/payments/booking/${bookingId}/refund`,
    }, {
        expired: 'Please sign in again to request a refund.',
        failed: 'Unable to refund your payment.',
    })
}

export async function getStudentPayments(signal) {
    const session = requireSession({
        role: 'STUDENT',
        signInMessage: 'Please sign in to view your payments.',
        forbiddenMessage: 'Only students can view their payments.',
    })

    const data = await requestWithToken(session.token, {
        url: '/payments',
        signal,
    }, {
        expired: 'Please sign in again to view your payments.',
        failed: 'Unable to load your payments.',
    })

    if (!Array.isArray(data?.payments)) {
        throw new Error('Unable to load your payments.')
    }

    return data
}

export async function getTutorPayments({
                                           subjectId = '',
                                           paymentStatus = 'ALL',
                                           page = 0,
                                           size = 10,
                                           signal,
                                       } = {}) {
    const session = requireSession({
        role: 'TUTOR',
        signInMessage: 'Please sign in to view your payments.',
        forbiddenMessage: 'Only tutors can view tutor payments.',
    })

    const params = { page, size }

    if (subjectId != null && subjectId !== '') {
        params.subjectId = subjectId
    }

    if (paymentStatus !== 'ALL') {
        params.status = paymentStatus
    }

    const data = await requestWithToken(session.token, {
        url: '/payments/tutor',
        params,
        signal,
    }, {
        expired: 'Please sign in again to view your payments.',
        failed: 'Unable to load your payments.',
    })

    if (
        !Array.isArray(data?.payments?.content) ||
        !Array.isArray(data?.subjects) ||
        !Number.isFinite(data?.totalEarned) ||
        typeof data?.currency !== 'string'
    ) {
        throw new Error('The server returned invalid payment data.')
    }

    return data
}