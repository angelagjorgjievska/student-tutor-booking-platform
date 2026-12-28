import { useEffect, useState } from 'react'
import { requestPublic } from '../../../shared/services/apiClient.js'

function useTutor(userId) {
    const [tutor, setTutor] = useState(null)
    const [status, setStatus] = useState('loading')

    useEffect(() => {
        const controller = new AbortController()

        // eslint-disable-next-line react-hooks/set-state-in-effect
        setStatus('loading')

        requestPublic({
            url: `/tutors/${userId}`,
            signal: controller.signal,
        }, {
            failed: 'Failed to load tutor.',
        })
            .then((data) => {
                if (controller.signal.aborted) return

                setTutor(data)
                setStatus('success')
            })
            .catch(() => {
                if (controller.signal.aborted) return

                setStatus('error')
            })

        return () => controller.abort()
    }, [userId])

    return { tutor, status }
}

export default useTutor