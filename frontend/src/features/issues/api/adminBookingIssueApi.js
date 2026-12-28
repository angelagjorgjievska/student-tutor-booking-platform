import { getSession } from '../../../shared/utils/session.js'
import { createRequestError, requestWithToken } from '../../../shared/services/apiClient.js'

async function requestBookingIssue({path = '', method = 'GET', body, params, signal, failureMessage,}) {
    const session = getSession()

    if (!session?.token) {
        throw createRequestError('Please sign in to view reported issues.', 401)
    }

    if (session.user?.role !== 'ADMIN') {
        throw createRequestError(
            'Only administrators can view reported issues.',
            403
        )
    }

    return requestWithToken(session.token, {
        url: `/admin/booking-issues${path}`,
        method,
        data: body,
        params,
        signal,
    }, {
        expired: 'Your session has expired. Please sign in again.',
        failed: failureMessage,
    })
}

export async function getReportedIssues({issueStatus = 'OPEN', page = 0, size = 10, signal,} = {}) {
    const data = await requestBookingIssue({
        params: { issueStatus, page, size },
        signal,
        failureMessage: 'Unable to load reported issues.',
    })

    if (!Array.isArray(data?.content)) {
        throw new Error('The server returned an invalid reported issue list.')
    }

    return data
}

export async function getReportedIssue(issueId, signal) {
    const data = await requestBookingIssue({
        path: `/${issueId}`,
        signal,
        failureMessage: 'Unable to load this reported issue.',
    })

    if (!data?.id || !data?.bookingId || !data?.issueStatus) {
        throw new Error('The server returned an invalid reported issue.')
    }

    return data
}

export async function resolveReportedIssue(issueId, resolution, { correctedStatus = null, notHeldReason = null } = {}) {
    const data = await requestBookingIssue({
        path: `/${issueId}/resolve`,
        method: 'PUT',
        body: {
            resolution: resolution.trim(),
            correctedStatus,
            notHeldReason: correctedStatus === 'NOT_HELD' ? notHeldReason : null,
        },
        failureMessage: 'Unable to resolve this reported issue.',
    })

    if (!data?.id || data.issueStatus !== 'RESOLVED') {
        throw new Error('The server returned an invalid resolution response.')
    }

    return data
}