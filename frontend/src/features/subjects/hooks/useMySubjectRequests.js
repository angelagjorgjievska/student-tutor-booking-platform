import { useEffect, useState } from 'react'
import { getMySubjectRequests } from '../api/subjectApi.js'

function useMySubjectRequests() {
    const [requests, setRequests] = useState([])
    const [status, setStatus] = useState('loading')
    const [error, setError] = useState('')
    const [reloadKey, setReloadKey] = useState(0)

    useEffect(() => {
        const controller = new AbortController()

        getMySubjectRequests(controller.signal)
            .then((data) => {
                if(controller.signal.aborted) return

                setRequests(data)
                setStatus('success')
            })
            .catch((error) => {
                if(controller.signal.aborted) return

                setError(
                    error.code === 'ERR_NETWORK'
                        ? 'Unable to connect to the server. Please try again.'
                        : error.message || 'Unable to load your subject requests.'
                )

                setStatus('error')
            })

        return () => controller.abort()
    }, [reloadKey]);

    function reload(){
        setError('')
        setStatus('loading')
        setReloadKey((previous) => previous + 1)
    }

    return { requests, status, error, reload }
}

export default useMySubjectRequests