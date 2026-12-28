import axios from 'axios'
import { API_BASE_URL } from '../config/api.js'

const client = axios.create({ baseURL: API_BASE_URL })

export function createRequestError(message, status) {
    return Object.assign(new Error(message), { status })
}

async function request(config, { expired, forbidden, failed }) {
    try {
        const { data } = await client.request(config)
        return data
    } catch (error) {
        if (axios.isCancel(error)) {
            throw error
        }

        if (!axios.isAxiosError(error)) {
            throw error
        }

        if (error.code === 'ERR_NETWORK') {
            const networkError = new Error(
                'Unable to connect to the server. Please try again.'
            )

            networkError.code = 'ERR_NETWORK'
            throw networkError
        }

        if (!error.response) {
            throw error
        }

        const status = error.response.status

        if (status === 401 && expired) {
            throw createRequestError(expired, status)
        }

        if (status === 403 && forbidden) {
            throw createRequestError(forbidden, status)
        }

        let data = error.response.data

        if (data instanceof Blob) {
            try {
                data = JSON.parse(await data.text())
            } catch {
                data = null
            }
        }

        throw createRequestError(data?.message || failed, status)
    }
}

export function requestPublic(config, messages) {
    return request(config, messages)
}

export function requestWithToken(token, config, messages) {
    return request({
        ...config,
        headers: {
            ...config.headers,
            Authorization: `Bearer ${token}`,
        },
    }, messages)
}