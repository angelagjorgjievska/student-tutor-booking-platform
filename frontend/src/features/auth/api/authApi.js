import { requestPublic } from '../../../shared/services/apiClient.js'

function requestAuth(url, data, messages) {
    return requestPublic({
        url,
        method: 'POST',
        data,
    }, messages)
}

export async function loginUser({ email, password }) {
    const data = await requestAuth('/auth/login', {
        email: email.trim(),
        password,
    }, {
        expired: 'Incorrect email or password.',
        failed: 'Unable to sign in.',
    })

    if (!data?.token || !data?.user) {
        throw new Error('Unable to sign in. Please try again.')
    }

    return data
}

export async function registerUser({name, surname, email, password, repeatPassword, role,}) {
    const data = await requestAuth('/auth/register', {
        name: name.trim(),
        surname: surname.trim(),
        email: email.trim(),
        password,
        repeatPassword,
        role,
    }, {
        failed: 'Unable to create your account.',
    })

    if (!data?.id) {
        throw new Error('The server returned an invalid registration response.')
    }

    return data
}