import { getSession } from '../../../shared/utils/session.js'
import { createRequestError, requestWithToken } from '../../../shared/services/apiClient.js'

export async function getAdminUsers({search = '', role = 'ALL', page = 0, size = 10, signal,} = {}) {
    const session = getSession()

    if (!session?.token) {
        throw createRequestError('Please sign in to view users.', 401)
    }

    if (session.user?.role !== 'ADMIN') {
        throw createRequestError('Only administrators can view users.', 403)
    }

    const params = { page, size }
    const trimmedSearch = search.trim()

    if (trimmedSearch) {
        params.search = trimmedSearch
    }

    if (role !== 'ALL') {
        params.role = role
    }

    const data = await requestWithToken(session.token, {
        url: '/admin/users',
        params,
        signal,
    }, {
        expired: 'Your session has expired. Please sign in again.',
        failed: 'Unable to load users.',
    })

    if (!Array.isArray(data?.content)) {
        throw new Error('The server returned an invalid user list.')
    }

    return data
}