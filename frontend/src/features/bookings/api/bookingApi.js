import { getSession } from '../../../shared/utils/session.js'
import { createRequestError, requestWithToken } from '../../../shared/services/apiClient.js'

const SESSION_EXPIRED = 'Your session has expired. Please sign in again.'

async function requestBooking(config, {role, signIn, forbidden, expired = SESSION_EXPIRED, failed,}) {
    const session = getSession()

    if (!session?.token) {
        throw createRequestError(signIn, 401)
    }

    if (role && session.user?.role !== role) {
        throw createRequestError(forbidden, 403)
    }

    return requestWithToken(session.token, config, { expired, failed })
}

export async function createBooking({ slotId, subjectId, topic, paymentToken }) {
    return requestBooking({
        url: '/bookings',
        method: 'POST',
        data: {
            booking: { slotId, subjectId, topic: topic.trim() },
            payment: { token: paymentToken },
        },
    }, {
        role: 'STUDENT',
        signIn: 'Please sign in to book a lesson.',
        forbidden: 'Only student accounts can book lessons.',
        expired: 'Please sign in again to continue.',
        failed: 'Unable to create the booking.',
    })
}

export async function getMyBookings({page = 0, size = 10, filter = 'ALL', outcome = 'ALL', openIssues = false, sortOrder, signal,} = {}) {
    const data = await requestBooking({
        url: '/bookings',
        params: { page, size, filter, outcome, openIssues: String(openIssues), sortOrder },
        signal,
    }, {
        signIn: 'Please sign in to view your bookings.',
        expired: 'Please sign in again to view your bookings.',
        failed: 'Unable to load your bookings.',
    })

    if (!Array.isArray(data?.content)) {
        throw new Error('Invalid booking data received.')
    }

    return data
}

export async function cancelBooking(bookingId, reason = '') {
    await requestBooking({
        url: `/bookings/${bookingId}/cancel`,
        method: 'PUT',
        data: { reason: reason.trim() },
    }, {
        signIn: 'Please sign in to cancel your booking.',
        expired: 'Please sign in again to continue.',
        failed: 'Unable to cancel the booking.',
    })
}

export async function holdSlot(slotId) {
    return requestBooking({
        url: `/slots/${slotId}/hold`,
        method: 'POST',
    }, {
        role: 'STUDENT',
        signIn: 'Please sign in to book a lesson.',
        forbidden: 'Only students can hold lesson slots.',
        expired: 'Please sign in again to continue.',
        failed: 'Unable to hold this slot.',
    })
}

export async function releaseSlotHold(slotId) {
    await requestBooking({
        url: `/slots/${slotId}/hold`,
        method: 'DELETE',
    }, {
        role: 'STUDENT',
        signIn: 'Please sign in to release the slot hold.',
        forbidden: 'Only students can release slot holds.',
        expired: 'Please sign in again to continue.',
        failed: 'Unable to release the slot hold.',
    })
}

export async function getBookingById(bookingId, signal) {
    return requestBooking({
        url: `/bookings/${bookingId}`,
        signal,
    }, {
        signIn: 'Please sign in to view your booking.',
        expired: 'Please sign in again to view your booking.',
        failed: 'Unable to load the booking.',
    })
}

export async function rescheduleBooking(bookingId, slotId) {
    return requestBooking({
        url: `/bookings/${bookingId}/reschedule`,
        method: 'PUT',
        data: { slotId },
    }, {
        role: 'STUDENT',
        signIn: 'Please sign in to reschedule your booking.',
        forbidden: 'Only students can reschedule bookings.',
        expired: 'Please sign in again to reschedule your booking.',
        failed: 'Unable to reschedule your booking.',
    })
}

export async function getStudentSubjectsCount(signal) {
    const data = await requestBooking({
        url: '/bookings/subjects/count',
        signal,
    }, {
        role: 'STUDENT',
        signIn: 'Please sign in to view your subject count.',
        forbidden: 'Only students can view their subject count.',
        expired: 'Please sign in again to view your subject count.',
        failed: 'Unable to load your subject count.',
    })

    if (!Number.isInteger(data) || data < 0) {
        throw new Error('Invalid subject count received.')
    }

    return data
}

export async function completeBooking(bookingId) {
    await requestBooking({
        url: `/bookings/${bookingId}/complete`,
        method: 'PUT',
    }, {
        role: 'TUTOR',
        signIn: 'Please sign in to update this lesson.',
        forbidden: 'Only tutors can mark lessons as completed.',
        failed: 'Unable to mark this lesson as completed.',
    })
}

export async function reportBookingIssue(
    bookingId,
    { issueType, description = '' }
) {
    const data = await requestBooking({
        url: `/bookings/${bookingId}/report-issue`,
        method: 'PUT',
        data: { issueType, description: description.trim() },
    }, {
        role: 'STUDENT',
        signIn: 'Please sign in as a student to report a problem.',
        forbidden: 'Please sign in as a student to report a problem.',
        failed: 'Unable to report this problem.',
    })

    if (!data?.id) {
        throw new Error('The server returned an invalid booking.')
    }

    return data
}

export async function markBookingNotHeld(
    bookingId,
    { reason, description = '' }
) {
    const data = await requestBooking({
        url: `/bookings/${bookingId}/not-held`,
        method: 'PUT',
        data: { reason, description: description.trim() },
    }, {
        role: 'TUTOR',
        signIn: 'Please sign in to update this lesson.',
        forbidden: 'Only tutors can record lesson outcomes.',
        failed: 'Unable to save the lesson outcome.',
    })

    if (!data?.id) {
        throw new Error('The server returned an invalid booking.')
    }

    return data
}
export async function getStudentCalendar(month, signal) {
    const data = await requestBooking({
        url: '/bookings/calendar',
        params: { month },
        signal,
    }, {
        role: 'STUDENT',
        signIn: 'Please sign in to view your calendar.',
        forbidden: 'Only students can view this calendar.',
        failed: 'Unable to load your calendar.',
    })
    if (!Array.isArray(data)) throw new Error('Unable to load your calendar.')
    return data
}
