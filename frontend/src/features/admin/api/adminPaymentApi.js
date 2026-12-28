import { getSession } from '../../../shared/utils/session.js'
import { createRequestError, requestWithToken } from '../../../shared/services/apiClient.js'

async function requestAdminPayments(path, signal, params) {
    const session = getSession()

    if (!session?.token) {
        throw createRequestError('Please sign in to view payments.', 401)
    }

    if (session.user?.role !== 'ADMIN') {
        throw createRequestError('Only administrators can view payments.', 403)
    }

    return requestWithToken(session.token, {
        url: `/admin/payments${path}`,
        signal,
        params,
    }, {
        expired: 'Your session has expired. Please sign in again.',
        forbidden: 'Only administrators can view payments.',
        failed: 'Unable to load payments.',
    })
}

export async function getAdminPayments({search = '', status = 'ALL', page = 0, size = 10, signal,} = {}) {
    const params = { page, size }
    const trimmedSearch = search.trim()

    if (trimmedSearch) {
        params.search = trimmedSearch
    }

    if (status !== 'ALL') {
        params.status = status
    }

    const data = await requestAdminPayments('', signal, params)

    if (!Array.isArray(data?.content)) {
        throw new Error('The server returned an invalid payment list.')
    }

    return data
}

export async function getAdminPaymentSummary(signal) {
    const data = await requestAdminPayments('/summary', signal)

    if (
        !Number.isFinite(data?.transactionTotal) ||
        typeof data?.currency !== 'string' ||
        !Number.isSafeInteger(data?.paidCount) ||
        !Number.isSafeInteger(data?.refundedCount)
    ) {
        throw new Error('The server returned invalid payment statistics.')
    }

    return data
}