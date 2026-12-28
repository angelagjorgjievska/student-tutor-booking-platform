import { requestPublic } from '../../../shared/services/apiClient.js'

export async function sendContactMessage({ name, email, subject, message }) {
    await requestPublic({
        url: '/contact',
        method: 'POST',
        data: {
            name: name.trim(),
            email: email.trim(),
            subject: subject.trim(),
            message: message.trim(),
        },
    }, {
        failed: 'Unable to send your message. Please try again.',
    })
}