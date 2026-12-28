import { getSession } from '../../../shared/utils/session.js'
import { createRequestError, requestWithToken } from '../../../shared/services/apiClient.js'

export async function getAdminDashboardStats(signal) {
    const session = getSession()

    if (!session?.token) {
        throw createRequestError('Please sign in to view the dashboard.', 401)
    }

    if (session.user?.role !== 'ADMIN') {
        throw createRequestError(
            'Only administrators can view dashboard statistics.',
            403
        )
    }

    const data = await requestWithToken(session.token, {
        url: '/platform/admin-stats',
        signal,
    }, {
        expired: 'Your session has expired. Please sign in again.',
        failed: 'Unable to load dashboard statistics.',
    })

    const counts = [
        data?.studentCount,
        data?.tutorCount,
        data?.pendingSubjectCount,
        data?.openIssueCount,
    ]

    if (!counts.every((value) => Number.isSafeInteger(value) && value >= 0)) {
        throw new Error('The server returned invalid dashboard statistics.')
    }

    return data
}