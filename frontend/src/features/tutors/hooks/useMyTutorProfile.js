import { useEffect, useState } from 'react'
import { getMyTutorProfile } from '../api/tutorApi.js'

function  useMyTutorProfile() {
    const [profile, setProfile] = useState(null)
    const [status, setStatus] = useState('loading')
    const [error, setError] = useState('')

    useEffect(() => {
        const controller = new AbortController()

        getMyTutorProfile(controller.signal)
            .then((data) => {
                if(controller.signal.aborted) return

                setProfile(data)
                setStatus('success')
            })
            .catch((error) => {
                if (controller.signal.aborted) return

                setError(error.message || 'Unable to load your profile.')

                setStatus('error')
            })
        return () => controller.abort()

    }, []);

    return { profile, setProfile, status, error }
}

export default useMyTutorProfile