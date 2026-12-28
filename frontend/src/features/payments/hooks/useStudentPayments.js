import { useEffect, useState } from 'react'
import { getStudentPayments } from '../api/paymentApi.js'

function useStudentPayments() {
    const [paymentsOverview, setPaymentsOverview] = useState(null)
    const [paymentsStatus, setPaymentsStatus] = useState('loading')
    const [paymentsError, setPaymentsError] = useState('')

    useEffect(() => {
        const controller = new AbortController()

        getStudentPayments(controller.signal)
            .then((data) => {
                if(controller.signal.aborted) return

                setPaymentsOverview(data)
                setPaymentsStatus('success')
            })
            .catch((error) => {
                if(controller.signal.aborted) return

                setPaymentsError(error.message || 'Unable to load your payments.')
                setPaymentsStatus('error')
            })

        return () => controller.abort()
    }, []);

    return{paymentsOverview, paymentsStatus, paymentsError}
}

export default useStudentPayments