export const bookingStatusLabels = {
    BOOKED: 'Booked',
    COMPLETED: 'Completed',
    NOT_HELD: 'Not held',
    CANCELLED: 'Cancelled',
}

function isAwaitingTutorUpdate(booking) {
    return booking?.awaitingTutorUpdate === true
}

export function getBookingStatusLabel(booking) {
    if (booking?.status === 'CANCELLED') {
        if (booking.cancelledBy === 'TUTOR') return 'Cancelled by Tutor'
        if (booking.cancelledBy === 'STUDENT') return 'Cancelled by Student'

        return 'Cancelled'
    }

    if (isAwaitingTutorUpdate(booking)) {
        return 'Awaiting tutor update'
    }

    return bookingStatusLabels[booking?.status]
        ?? booking?.status
        ?? ''
}

export const notHeldReasonLabels = {
    STUDENT_DID_NOT_ATTEND: 'Student did not attend',
    TUTOR_COULD_NOT_ATTEND: 'Tutor could not attend',
    TECHNICAL_PROBLEM: 'Technical problem',
    OTHER: 'Other reason',
}

export const bookingIssueStatusLabels = {
    OPEN: 'Issue reported',
    RESOLVED: 'Issue resolved',
}

export const bookingIssueTypeLabels = {
    TUTOR_DID_NOT_ATTEND: 'Tutor did not attend',
    TECHNICAL_PROBLEM: 'Technical problem',
    OTHER: 'Other problem',
}
