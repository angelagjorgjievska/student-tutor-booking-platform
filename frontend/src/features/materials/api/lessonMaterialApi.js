import { getSession } from '../../../shared/utils/session.js'
import { createRequestError, requestWithToken } from '../../../shared/services/apiClient.js'

const SESSION_EXPIRED = 'Your session has expired. Please sign in again.'

async function requestMaterial(config, {
    role,
    signIn,
    forbidden,
    expired = SESSION_EXPIRED,
    failed,
}) {
    const session = getSession()

    if (!session?.token) {
        throw createRequestError(signIn, 401)
    }

    if (role && session.user?.role !== role) {
        throw createRequestError(forbidden, 403)
    }

    return requestWithToken(session.token, config, { expired, failed })
}

function validateMaterialList(data, message) {
    if (!Array.isArray(data)) {
        throw new Error(message)
    }

    return data
}

export async function getBookingMaterials(bookingId, signal) {
    const data = await requestMaterial({
        url: `/bookings/${bookingId}/materials`,
        signal,
    }, {
        signIn: 'Please sign in to view lesson materials.',
        expired: 'Please sign in again to view lesson materials.',
        failed: 'Unable to load lesson materials.',
    })

    return validateMaterialList(data, 'Unable to load lesson materials.')
}

export async function getMaterialFile(materialId) {
    return requestMaterial({
        url: `/lesson-materials/${materialId}/file`,
        responseType: 'blob',
    }, {
        signIn: 'Please sign in to download lesson materials.',
        expired: 'Please sign in again to download lesson materials.',
        failed: 'Unable to download this file.',
    })
}

export async function getStudentMaterials(signal) {
    const data = await requestMaterial({
        url: '/student/materials',
        signal,
    }, {
        role: 'STUDENT',
        signIn: 'Please sign in to view lesson materials.',
        forbidden: 'Only students can view their lesson materials.',
        expired: 'Please sign in again to view lesson materials.',
        failed: 'Unable to load lesson materials.',
    })

    return validateMaterialList(data, 'Unable to load lesson materials.')
}

export async function createBookingMaterial(
    bookingId,
    { type, title, content = '', file = null }
) {
    if (!['TEXT', 'LINK', 'FILE'].includes(type)) {
        throw new Error('Choose a valid material type.')
    }

    let url = `/bookings/${bookingId}/materials`
    let body

    if (type === 'FILE') {
        if (!file) {
            throw new Error('Choose a file to upload.')
        }

        url += '/file'
        body = new FormData()
        body.append('title', title.trim())
        body.append('file', file)
    } else {
        body = {
            type,
            title: title.trim(),
            content: content.trim(),
        }
    }

    const data = await requestMaterial({
        url,
        method: 'POST',
        data: body,
    }, {
        role: 'TUTOR',
        signIn: 'Please sign in to share lesson materials.',
        forbidden: 'Only tutors can share lesson materials.',
        failed: 'Unable to share this material.',
    })

    if (!data?.id) {
        throw new Error('The server returned an invalid material.')
    }

    return data
}

export async function deleteLessonMaterial(materialId) {
    await requestMaterial({
        url: `/lesson-materials/${materialId}`,
        method: 'DELETE',
    }, {
        role: 'TUTOR',
        signIn: 'Please sign in to delete lesson materials.',
        forbidden: 'Only tutors can delete lesson materials.',
        failed: 'Unable to delete this material.',
    })
}

export async function getTutorMaterials(signal) {
    const data = await requestMaterial({
        url: '/tutor/materials',
        signal,
    }, {
        role: 'TUTOR',
        signIn: 'Please sign in to view lesson materials.',
        forbidden: 'Only tutors can view their shared lesson materials.',
        failed: 'Unable to load your lesson materials.',
    })

    return validateMaterialList(
        data,
        'The server returned invalid lesson materials.'
    )
}