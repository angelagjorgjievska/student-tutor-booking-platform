import { useEffect, useState } from 'react'
import { getSession } from '../../../shared/utils/session.js'
import { getSavedTutors, updateSavedTutor } from '../api/savedTutorApi.js'

function useSavedTutors() {
    const session = getSession()
    const isStudent = session?.user?.role === 'STUDENT'
    const studentId = isStudent ? session.user.id : null

    const [savedTutors, setSavedTutors] = useState([])
    const [savedStatus, setSavedStatus] = useState('loading')
    const [savedError, setSavedError] = useState('')
    const [updatingTutorIds, setUpdatingTutorIds] = useState([])

    useEffect(() => {
        if(studentId === null) return

        const controller = new AbortController()

        // eslint-disable-next-line react-hooks/set-state-in-effect -- Reload saved tutors when the student changes.
        setSavedStatus('loading')
        setSavedTutors([])
        setSavedError('')

        getSavedTutors(controller.signal)
            .then((data) => {
                if(controller.signal.aborted) return

                setSavedTutors(data)
                setSavedStatus('success')
            })
            .catch((error) => {
                if(controller.signal.aborted) return

                setSavedError(error.message || 'Unable to load saved tutors.')

                setSavedStatus('error')
            })

        return () => controller.abort()
    }, [studentId])

    async function handleToggleSavedTutor(tutor) {
        if (!isStudent || savedStatus !== 'success' || updatingTutorIds.includes(tutor.id)) return

        const shouldSave = !savedTutors.some((saved) => saved.id === tutor.id)

        setSavedError('')
        setUpdatingTutorIds((previous) => [
            ...previous,
            tutor.id,
        ])

        try {
            await updateSavedTutor(tutor.id, shouldSave)

            setSavedTutors((previous) => {
                if (shouldSave) {
                    return [tutor, ...previous]
                }

                return previous.filter(
                    (saved) => saved.id !== tutor.id
                )
            })
        } catch (error) {
            setSavedError(
                error.message || 'Unable to update saved tutor.'
            )
        } finally {
            setUpdatingTutorIds((previous) =>
                previous.filter((id) => id !== tutor.id))
        }

    }

    return {savedTutors, savedStatus, savedError, isStudent, updatingTutorIds, handleToggleSavedTutor}
}

export default useSavedTutors