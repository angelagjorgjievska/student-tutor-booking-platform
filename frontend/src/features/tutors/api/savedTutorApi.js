import { getSession } from '../../../shared/utils/session.js'
import { createRequestError, requestWithToken } from '../../../shared/services/apiClient.js'

function requireStudentSession(action) {
    const session = getSession()

    if (!session?.token) {
        throw createRequestError(
            `Please sign in to ${action} saved tutors.`,
            401
        )
    }

    if (session.user?.role !== 'STUDENT') {
        throw createRequestError(
            `Only students can ${action} saved tutors.`,
            403
        )
    }

    return session
}

export async function getSavedTutors(signal) {
    const session = requireStudentSession('view')

    const data = await requestWithToken(session.token, {
        url: '/saved-tutors',
        signal,
    }, {
        expired: 'Please sign in again to view saved tutors.',
        failed: 'Unable to load saved tutors.',
    })

    if (!Array.isArray(data)) {
        throw new Error('Unable to load saved tutors.')
    }

    return data
}

export async function getSavedTutorStatus(tutorId, signal) {
    const session = requireStudentSession('manage')

    const data = await requestWithToken(session.token, {
        url: `/saved-tutors/${tutorId}/status`,
        signal,
    }, {
        expired: 'Please sign in again to manage saved tutors.',
        failed: 'Unable to check saved tutor status.',
    })

    if (typeof data !== 'boolean') {
        throw new Error('Unable to check saved tutor status.')
    }

    return data
}

export async function updateSavedTutor(tutorId, shouldSave) {
    const session = requireStudentSession('manage')

    await requestWithToken(session.token, {
        url: `/saved-tutors/${tutorId}`,
        method: shouldSave ? 'PUT' : 'DELETE',
    }, {
        expired: 'Please sign in again to manage saved tutors.',
        failed: 'Unable to update saved tutor.',
    })
}