import { requestWithToken } from '../../../shared/services/apiClient.js'

export function getGoogleMeetConnectionStatus(token, signal) {
    return requestWithToken(token, {
        method: 'GET',
        url: '/integrations/google/status',
        signal,
    }, {
        failed: 'Unable to check your Google account connection.',
    })
}

export function startGoogleMeetConnection(token) {
    return requestWithToken(token, {
        method: 'POST',
        url: '/integrations/google/connect',
    }, {
        failed: 'Unable to start Google account connection.',
    })
}

export function disconnectGoogleMeetConnection(token) {
    return requestWithToken(token, {
        method: 'DELETE',
        url: '/integrations/google/connection',
    }, {
        failed: 'Unable to disconnect your Google account.',
    })
}