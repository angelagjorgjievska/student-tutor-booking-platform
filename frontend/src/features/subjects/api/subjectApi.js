import { getSession } from '../../../shared/utils/session.js'
import {
    createRequestError,
    requestPublic,
    requestWithToken,
} from '../../../shared/services/apiClient.js'

const SESSION_EXPIRED = 'Your session has expired. Please sign in again.'

function requireSubjectSession(role, signInMessage, forbiddenMessage) {
    const session = getSession()

    if (!session?.token) {
        throw createRequestError(signInMessage, 401)
    }

    if (session.user?.role !== role) {
        throw createRequestError(forbiddenMessage, 403)
    }

    return session
}

function requireSubjectList(data, message) {
    if (!Array.isArray(data)) {
        throw new Error(message)
    }

    return data
}

function requireSubject(data, message) {
    if (!data?.id) {
        throw new Error(message)
    }

    return data
}

export async function getApprovedSubjects(signal) {
    const data = await requestPublic({
        url: '/subjects',
        signal,
    }, {
        failed: 'Unable to load subjects.',
    })

    return requireSubjectList(
        data,
        'The server returned an invalid subject list.'
    )
}

export async function requestSubject({ name, proposalReason = '' }) {
    const session = requireSubjectSession(
        'TUTOR',
        'Please sign in to request a subject.',
        'Only tutors can request subjects.'
    )

    const data = await requestWithToken(session.token, {
        url: '/subjects/propose',
        method: 'POST',
        data: {
            name: name.trim(),
            proposalReason: proposalReason.trim(),
        },
    }, {
        expired: SESSION_EXPIRED,
        failed: 'Unable to submit your subject request.',
    })

    return requireSubject(
        data,
        'The server returned an invalid subject request.'
    )
}

export async function getMySubjectRequests(signal) {
    const session = requireSubjectSession(
        'TUTOR',
        'Please sign in to view your subject requests.',
        'Only tutors can view subject requests.'
    )

    const data = await requestWithToken(session.token, {
        url: '/subjects/my-requests',
        signal,
    }, {
        expired: SESSION_EXPIRED,
        failed: 'Unable to load your subject requests.',
    })

    return requireSubjectList(
        data,
        'The server returned an invalid request list.'
    )
}

function requestAdminSubject({
                                 path = '',
                                 method = 'GET',
                                 body,
                                 signal,
                                 failureMessage,
                             }) {
    const session = requireSubjectSession(
        'ADMIN',
        'Please sign in to manage subject requests.',
        'Only administrators can manage subject requests.'
    )

    return requestWithToken(session.token, {
        url: `/subjects${path}`,
        method,
        data: body,
        signal,
    }, {
        expired: SESSION_EXPIRED,
        failed: failureMessage,
    })
}

export async function getPendingSubjectRequests(signal) {
    const data = await requestAdminSubject({
        path: '/pending',
        signal,
        failureMessage: 'Unable to load subject requests.',
    })

    return requireSubjectList(
        data,
        'The server returned an invalid subject request list.'
    )
}

export async function approveSubjectRequest(subjectId, adminMessage = '') {
    const data = await requestAdminSubject({
        path: `/${subjectId}/approve`,
        method: 'PUT',
        body: { adminMessage: adminMessage.trim() },
        failureMessage: 'Unable to approve this subject request.',
    })

    return requireSubject(
        data,
        'The server returned an invalid subject response.'
    )
}

export async function rejectSubjectRequest(subjectId, adminMessage = '') {
    const data = await requestAdminSubject({
        path: `/${subjectId}/reject`,
        method: 'PUT',
        body: { adminMessage: adminMessage.trim() },
        failureMessage: 'Unable to reject this subject request.',
    })

    return requireSubject(
        data,
        'The server returned an invalid subject response.'
    )
}

export async function createSubject(name) {
    const normalizedName = name.trim()

    if (!normalizedName) {
        throw new Error('Please enter a subject name.')
    }

    const data = await requestAdminSubject({
        method: 'POST',
        body: { name: normalizedName },
        failureMessage: 'Unable to create this subject.',
    })

    return requireSubject(
        data,
        'The server returned an invalid subject response.'
    )
}

export async function getSubjectRequests(signal) {
    const data = await requestAdminSubject({
        path: '/requests',
        signal,
        failureMessage: 'Unable to load subject requests.',
    })

    return requireSubjectList(
        data,
        'The server returned an invalid subject request list.'
    )
}