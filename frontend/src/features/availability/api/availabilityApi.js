import { getSession } from '../../../shared/utils/session.js'
import { createRequestError, requestWithToken } from '../../../shared/services/apiClient.js'

const SESSION_EXPIRED = 'Your session has expired. Please sign in again.'

function requireTutorSession(signInMessage, forbiddenMessage) {
    const session = getSession()

    if (!session?.token) {
        throw createRequestError(signInMessage, 401)
    }

    if (session.user?.role !== 'TUTOR') {
        throw createRequestError(forbiddenMessage, 403)
    }

    return session
}

export async function createAvailabilitySlot({ start, end }) {
    const session = requireTutorSession(
        'Please sign in to add availability slots.',
        'Only tutors can add availability slots.'
    )

    const data = await requestWithToken(session.token, {
        url: '/slots',
        method: 'POST',
        data: { start, end },
    }, {
        expired: SESSION_EXPIRED,
        failed: 'Unable to add this time slot.',
    })

    if (!data?.id) {
        throw new Error('The server returned an invalid time slot.')
    }

    return data
}

export async function withdrawAvailabilitySlot(slotId) {
    const session = requireTutorSession(
        'Please sign in to remove availability slots.',
        'Only tutors can remove availability slots.'
    )

    await requestWithToken(session.token, {
        url: `/slots/${slotId}`,
        method: 'DELETE',
    }, {
        expired: SESSION_EXPIRED,
        failed: 'Unable to remove this time slot.',
    })
}

export async function getSlotHistory(slotId, signal) {
    const session = requireTutorSession(
        'Please sign in to view slot history.',
        'Only tutors can view slot history.'
    )

    const data = await requestWithToken(session.token, {
        url: `/slots/${slotId}/history`,
        signal,
    }, {
        expired: SESSION_EXPIRED,
        failed: 'Unable to load slot history.',
    })

    if (!Array.isArray(data)) {
        throw new Error('The server returned an invalid slot history.')
    }

    return data
}