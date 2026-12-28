import { useEffect, useState } from 'react'
import { getTutorMaterials } from '../api/lessonMaterialApi.js'

function useTutorMaterials() {
    const [lessons, setLessons] = useState([])
    const [status, setStatus] = useState('loading')
    const [error, setError] = useState(null)
    const [reloadKey, setReloadKey] = useState(0)

    function reloadMaterials() {
        setReloadKey((previous) => previous + 1)
    }

    useEffect(() => {
        const controller = new AbortController()

        // eslint-disable-next-line react-hooks/set-state-in-effect -- Reload materials after a successful change.
        setStatus('loading')
        setError(null)

        getTutorMaterials(controller.signal)
            .then((data) => {
                if (controller.signal.aborted) return

                setLessons(data)
                setStatus('success')
            })
            .catch((error) => {
                if (controller.signal.aborted) return

                setError(error)
                setStatus('error')
            })

        return () => controller.abort()
    }, [reloadKey])

    return {
        lessons,
        status,
        error,
        reloadMaterials,
    }
}

export default useTutorMaterials