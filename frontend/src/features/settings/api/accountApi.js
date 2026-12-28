import { getSession } from '../../../shared/utils/session.js'
import { createRequestError, requestWithToken } from '../../../shared/services/apiClient.js'

async function requestAccount({path = '', method = 'GET', body, signal, failureMessage,}) {
    const session = getSession()

    if (!session?.token) {
        throw createRequestError('Please sign in to manage your account.', 401)
    }

    return requestWithToken(session.token, {
        url: `/users/me${path}`,
        method,
        data: body,
        signal,
    }, {
        expired: 'Your session has expired. Please sign in again.',
        failed: failureMessage,
    })
}

export async function getMyAccount(signal) {
    const data = await requestAccount({
        signal,
        failureMessage: 'Unable to load your account.',
    })

    if (!data?.id) {
        throw new Error('The server returned an invalid account response.')
    }

    return data
}

export async function updateMyAccount({ name, surname }) {
    const data = await requestAccount({
        method: 'PUT',
        body: {
            name: name.trim(),
            surname: surname.trim(),
        },
        failureMessage: 'Unable to update your account.',
    })

    if (!data?.id) {
        throw new Error('The server returned an invalid account response.')
    }

    return data
}

export async function changeMyPassword({currentPassword, newPassword, repeatPassword,}) {
    await requestAccount({
        path: '/password',
        method: 'PUT',
        body: {
            currentPassword,
            newPassword,
            repeatPassword,
        },
        failureMessage: 'Unable to change your password.',
    })
}