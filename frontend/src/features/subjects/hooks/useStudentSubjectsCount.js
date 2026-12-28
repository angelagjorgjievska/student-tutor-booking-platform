import { useEffect, useState } from 'react'
import { getStudentSubjectsCount } from '../../bookings/api/bookingApi.js'

function useStudentSubjectsCount() {
    const [subjectsCount, setSubjectsCount] = useState(null)
    const [subjectsStatus, setSubjectsStatus] = useState('loading')
    const [subjectsError, setSubjectsError] = useState('')

    useEffect(() => {
        const controller = new AbortController()

        getStudentSubjectsCount(controller.signal)
            .then((count) => {
                if (controller.signal.aborted) return

                setSubjectsCount(count)
                setSubjectsStatus('success')
            })
            .catch((error) => {
                if (controller.signal.aborted) return

                setSubjectsError(error.message || 'Unable to load your subject count.')
                setSubjectsStatus('error')
            })

        return () => controller.abort()
    }, []);

    return {subjectsCount, subjectsStatus, subjectsError}

}

export default useStudentSubjectsCount