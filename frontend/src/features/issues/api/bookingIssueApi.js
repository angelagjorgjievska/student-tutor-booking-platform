import { getSession } from '../../../shared/utils/session.js'
import { createRequestError, requestWithToken } from '../../../shared/services/apiClient.js'

export async function respondToBookingIssue(issueId, responseText) {
    const session = getSession()

    if (!session?.token) {
        throw createRequestError('Please sign in to respond.', 401)
    }

    if (session.user?.role !== 'TUTOR') {
        throw createRequestError('Only tutors can respond to reports.', 403)
    }

    const data = await requestWithToken(session.token, {
        url: `/booking-issues/${issueId}/tutor-response`,
        method: 'PUT',
        data: {
            response: responseText.trim(),
        },
    }, {
        expired: 'Your session has expired. Please sign in again.',
        failed: 'Unable to save your response.',
    })

    if (!data?.id) {
        throw new Error('The server returned an invalid issue response.')
    }

    return data
}