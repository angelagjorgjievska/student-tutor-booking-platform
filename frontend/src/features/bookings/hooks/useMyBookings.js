import { useEffect, useState } from 'react'
import { getMyBookings } from '../api/bookingApi.js'

function useMyBookings(
    page = 0,
    filter = 'ALL',
    outcome = 'ALL',
    openIssues = false,
    sortOrder
) {
    const [bookingsPage, setBookingsPage] = useState(null)
    const [status, setStatus] = useState('loading')
    const [error, setError] = useState(null)
    const [refreshKey, setRefreshKey] = useState(0)

    function reloadBookings() {
        setRefreshKey((previous) => previous + 1)
    }

    useEffect(() => {
        const controller = new AbortController()

        // eslint-disable-next-line react-hooks/set-state-in-effect -- Reset loading when booking filters or pagination change.
        setStatus('loading')
        setError(null)

        getMyBookings({
            page,
            filter,
            outcome,
            openIssues,
            sortOrder,
            signal: controller.signal,
        })
            .then((data) => {
                if (controller.signal.aborted) return

                setBookingsPage(data)
                setStatus('success')
            })
            .catch((error) => {
                if (controller.signal.aborted) return

                setError(error)
                setStatus('error')
            })

        return () => controller.abort()
    }, [page, filter, outcome, openIssues, sortOrder, refreshKey])

    return {bookingsPage, status, error, reloadBookings,}
}

export default useMyBookings