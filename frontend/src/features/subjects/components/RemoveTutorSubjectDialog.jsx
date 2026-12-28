import { useState } from 'react'
import BookingDialog from '../../../shared/components/BookingDialog.jsx'
import { deleteMyTutorSubject } from '../../tutors/api/tutorApi.js'

function RemoveTutorSubjectDialog({ subject, onClose, onRemoved }){
    const [isRemoving, setIsRemoving] = useState(false)
    const [error, setError] = useState('')

    async function handleRemove() {
        if (isRemoving) return

        setError('')
        setIsRemoving(true)

        try {
            await deleteMyTutorSubject(subject.subjectId)

            onRemoved(subject.subjectId)
        } catch (error) {
            setError(
                error.code === 'ERR_NETWORK'
                    ? 'Unable to connect to the server. Please try again.'
                    : error.message || 'Unable to remove this subject'
            )
        } finally {
            setIsRemoving(false)
        }
    }

    return (
        <BookingDialog
            title="Remove subject?"
            onClose={onClose}
            isBusy={isRemoving}
        >
            <p className="booking-dialog-description">
                Remove <strong>{subject.subjectName}</strong> from your teaching subjects?
            </p>

            <div className="tutor-subject-form">
                {error && (
                    <p className="booking-dialog-error" role="alert">
                        {error}
                    </p>
                )}

                <div className="booking-dialog-actions">
                    <button
                        type="button"
                        className="booking-dialog-secondary"
                        onClick={onClose}
                        disabled={isRemoving}
                        autoFocus
                    >
                        Cancel
                    </button>

                    <button
                        type="button"
                        className="booking-dialog-primary"
                        onClick={handleRemove}
                        disabled={isRemoving}
                    >
                        {isRemoving ? 'Removing...' : 'Remove subject'}
                    </button>
                </div>
            </div>
        </BookingDialog>
    )
}

export default RemoveTutorSubjectDialog