import { useEffect, useState } from 'react'
import BookingDialog from '../../../shared/components/BookingDialog.jsx'
import { getApprovedSubjects } from '../api/subjectApi.js'
import { addMyTutorSubject } from '../../tutors/api/tutorApi.js'
import Select from 'react-select'

function AddTutorSubjectDialog({ subjects, onClose, onAdded }) {
    const [approvedSubjects, setApprovedSubjects] = useState([])
    const [loadStatus, setLoadStatus] = useState('loading')
    const [loadError, setLoadError] = useState('')

    const [selectedSubjectId, setSelectedSubjectId] = useState('')
    const [price, setPrice] = useState('')

    const [isSaving, setIsSaving] = useState(false)
    const [saveError, setSaveError] = useState('')

    useEffect(() => {
        const controller = new AbortController()

        getApprovedSubjects(controller.signal)
            .then((data) => {
                if (controller.signal.aborted) return

                setApprovedSubjects(data)
                setLoadStatus('success')
            })
            .catch((error) => {
                if (controller.signal.aborted) return

                setLoadError(error.message || 'Unable to load subjects.')

                setLoadStatus('error')
            })

        return () => controller.abort()
    }, [])

    const availableSubjects = approvedSubjects.filter(
        (subject) => !subjects.some(
            (assignedSubject) => assignedSubject.subjectId === subject.id
        )
    )

    async function handleSubmit(event) {
        event.preventDefault()

        if(isSaving || loadStatus !== 'success') return

        const selectedSubject = availableSubjects.find(
            (subject) => subject.id === Number(selectedSubjectId)
        )

        const numericPrice = Number(price)

        if (!selectedSubject) {
            setSaveError('Please select a subject.')
            return
        }

        if (!Number.isFinite(numericPrice) || numericPrice <= 0) {
            setSaveError('Please enter a price greater than zero.')
            return
        }

        setSaveError('')
        setIsSaving(true)

        try {
            const addedSubject = await addMyTutorSubject({
                subjectId: selectedSubject.id,
                price: numericPrice,
            })
            onAdded(addedSubject)
        } catch (error) {
            setSaveError(
                error.code === 'ERR_NETWORK'
                    ? 'Unable to connect to the server. Please try again.'
                    : error.message || 'Unable to add this subject.'
            )
        } finally {
            setIsSaving(false)
        }
    }

    return (
        <BookingDialog
            title="Add subject"
            onClose={onClose}
            isBusy={isSaving}
        >
            <p className="booking-dialog-description">
                Choose a subject and set your price for a one-hour lesson.
            </p>

            {loadStatus === 'loading' && (
                <p role="status">Loading subjects...</p>
            )}

            {loadStatus === 'error' && (
                <p className="booking-dialog-error" role="alert">
                    {loadError}
                </p>
            )}

            {loadStatus === 'success' && availableSubjects.length === 0 && (
                <p className="tutor-profile-empty">
                    There are no more approved subjects available to add.
                </p>
            )}

            <form
                className="tutor-subject-form"
                onSubmit={handleSubmit}
                aria-busy={isSaving}
            >
                {loadStatus === 'success' && availableSubjects.length > 0 && (
                    <>
                        <div className="tutor-subject-field">
                            <label htmlFor="tutor-add-subject">
                                Subject
                            </label>

                            <Select
                                inputId="tutor-add-subject"
                                className="tutor-subject-search"
                                classNamePrefix="tutor-subject-select"
                                options={availableSubjects}
                                getOptionLabel={(subject) => subject.name}
                                getOptionValue={(subject) => String(subject.id)}
                                value={
                                    availableSubjects.find(
                                        (subject) => subject.id === Number(selectedSubjectId)
                                     ) ?? null
                                }
                                onChange={(subject) => {
                                    setSelectedSubjectId(subject ? String(subject.id) : '')
                                    setSaveError('')
                                }}
                                placeholder="Choose or search for a subject..."
                                noOptionsMessage={() => 'No subjects found.'}
                                isSearchable
                                isClearable
                                isDisabled={isSaving}
                                menuPosition="fixed"
                                menuPlacement="auto"
                                maxMenuHeight={200}
                                required
                                autoFocus
                            />
                        </div>

                        <div className="tutor-subject-field">
                            <label htmlFor="tutor-add-subject-price">
                                Price per lesson (USD)
                            </label>

                            <input
                                id="tutor-add-subject-price"
                                type="number"
                                min="0.01"
                                max="99999999.99"
                                step="0.01"
                                inputMode="decimal"
                                placeholder="25.00"
                                value={price}
                                onChange={(event) => {
                                    setPrice(event.target.value)
                                    setSaveError('')
                                }}
                                disabled={isSaving}
                                required
                            />

                            <p className="tutor-subject-help">
                                Each lesson lasts exactly one hour.
                            </p>
                        </div>
                    </>
                )}

                {saveError && (
                    <p className="booking-dialog-error" role="alert">
                        {saveError}
                    </p>
                )}

                <div className="booking-dialog-actions">
                    <button
                        type="button"
                        className="booking-dialog-secondary"
                        onClick={onClose}
                        disabled={isSaving}
                    >
                        Cancel
                    </button>

                    <button
                        type="submit"
                        className="booking-dialog-primary"
                        disabled={
                            isSaving ||
                            loadStatus !== 'success' ||
                            !selectedSubjectId ||
                            !price ||
                            availableSubjects.length === 0
                        }
                    >
                        {isSaving ? 'Adding...' : 'Add subject'}
                    </button>
                </div>
            </form>
        </BookingDialog>
    )
}

export default AddTutorSubjectDialog