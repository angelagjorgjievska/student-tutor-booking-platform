import { useEffect, useState } from 'react'
import { requestPublic, requestWithToken } from '../../../shared/services/apiClient.js'
import { formatLocalDate } from '../utils/availability.js'
import { getSession } from '../../../shared/utils/session.js'

function useTutorCalendar(tutorId, month, isPrivate = false) {
    const [slots, setSlots] = useState([])
    const [status, setStatus] = useState('loading')
    const [reloadKey, setReloadKey] = useState(0)

    const year = month.getFullYear()
    const monthIndex = month.getMonth()

    const from = formatLocalDate(new Date(year, monthIndex, 1))
    const to = formatLocalDate(new Date(year, monthIndex + 1, 0))

    useEffect(() => {
        if (tutorId == null) return

        const controller = new AbortController()

        // eslint-disable-next-line react-hooks/set-state-in-effect
        setStatus('loading')
        setSlots([])

        async function loadCalendar() {
            try {
                const config = {
                    url: isPrivate
                        ? '/slots/me/calendar'
                        : `/slots/tutor/${tutorId}/calendar`,
                    params: { from, to },
                    signal: controller.signal,
                }

                const messages = {
                    expired: 'Please sign in again to view your calendar.',
                    failed: 'Failed to load calendar.',
                }

                let data

                if (isPrivate) {
                    const session = getSession()

                    if (!session?.token || session.user?.role !== 'TUTOR') {
                        throw new Error('Please sign in as a tutor to view your calendar.')
                    }

                    data = await requestWithToken(session.token, config, messages)
                } else {
                    data = await requestPublic(config, messages)
                }

                if (controller.signal.aborted) return

                if (!Array.isArray(data)) {
                    throw new Error('The server returned an invalid calendar.')
                }

                setSlots(data)
                setStatus('success')
            } catch {
                if (controller.signal.aborted) return

                setStatus('error')
            }
        }

        void loadCalendar()

        return () => controller.abort()
    }, [tutorId, from, to, reloadKey, isPrivate])

    function reload() {
        setReloadKey((previous) => previous + 1)
    }

    return { slots, status, reload }
}

export default useTutorCalendar