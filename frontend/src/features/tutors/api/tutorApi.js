import { getSession } from '../../../shared/utils/session.js'
import { createRequestError, requestWithToken } from '../../../shared/services/apiClient.js'

async function requestTutor(config, failureMessage) {
    const session = getSession()

    if (!session?.token) {
        throw createRequestError('Please sign in to access your profile.', 401)
    }

    if (session.user?.role !== 'TUTOR') {
        throw createRequestError('Only tutors can access this profile.', 403)
    }

    return requestWithToken(session.token, config, {
        expired: 'Your session has expired. Please sign in again.',
        failed: failureMessage,
    })
}

export async function getMyTutorProfile(signal) {
    let data

    try {
        data = await requestTutor({
            url: '/tutors/me',
            signal,
        }, 'Unable to load your profile.')
    } catch (error) {
        if (error.status === 404) return null
        throw error
    }

    if (!data?.id) {
        throw new Error('The server returned an invalid profile.')
    }

    return data
}

export async function saveMyTutorProfile(
    { headline, bio, profileImageUrl },
    profileExists
) {
    const data = await requestTutor({
        url: '/tutors',
        method: profileExists ? 'PUT' : 'POST',
        data: {
            headline: headline.trim(),
            bio: bio.trim(),
            profileImageUrl: profileImageUrl.trim(),
        },
    }, 'Unable to save your profile.')

    if (!data?.id) {
        throw new Error('The server returned an invalid profile.')
    }

    return data
}

export async function addMyTutorSubject({ subjectId, price }) {
    const data = await requestTutor({
        url: '/tutors/me/subjects',
        method: 'POST',
        data: {
            subjectId: Number(subjectId),
            price: Number(price),
        },
    }, 'Unable to add this subject.')

    if (!data?.subjectId) {
        throw new Error('The server returned an invalid tutor subject.')
    }

    return data
}

export async function updateMyTutorSubjectPrice({ subjectId, price }) {
    const data = await requestTutor({
        url: `/tutors/me/subjects/${subjectId}/price`,
        method: 'PUT',
        data: {
            price: Number(price),
        },
    }, 'Unable to update the price.')

    if (!data?.subjectId) {
        throw new Error('The server returned an invalid tutor subject.')
    }

    return data
}

export async function deleteMyTutorSubject(subjectId) {
    await requestTutor({
        url: `/tutors/me/subjects/${subjectId}`,
        method: 'DELETE',
    }, 'Unable to remove this subject.')
}

export async function uploadMyTutorProfileImage(file) {
    const formData = new FormData()
    formData.append('file', file)

    const data = await requestTutor({
        url: '/tutors/me/profile-image',
        method: 'POST',
        data: formData,
    }, 'Unable to upload your profile image.')

    if (!data?.profileImageUrl) {
        throw new Error('The server returned an invalid image response.')
    }

    return data
}