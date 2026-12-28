import { useState } from 'react'
import BookingDialog from '../../../shared/components/BookingDialog.jsx'
import { requestSubject } from '../api/subjectApi.js'

function RequestSubjectDialog({ onClose, onRequested }){
    const [name, setName] = useState('')
    const [proposalReason, setProposalReason] = useState('')
    const [isSubmitting, setIsSubmitting] = useState(false)
    const [error, setError] = useState('')

    async function handleSubmit(event){
        event.preventDefault()

        if(isSubmitting) return

        if(!name.trim()){
            setError('Please enter a subject name.')
            return
        }

        setError('')
        setIsSubmitting(true)

        try{
            const requestedSubject = await requestSubject({
                name,
                proposalReason,
            })
            onRequested(requestedSubject)
        } catch (error) {
            setError(
                error.code === 'ERR_NETWORK'
                    ? 'Unable to connect to the server. Please try again.'
                    : error.message || 'Unable to submit your subject request.'
            )
        } finally {
            setIsSubmitting(false)
        }
    }

    return (
        <BookingDialog
            title="Request a subject"
            onClose={onClose}
            isBusy={isSubmitting}
        >
            <p className="booking-dialog-description">
                Can't find your subject? Suggest it for administrator review.
                Once approved, you can add it to your profile and set a price.
            </p>

            <form
                className="tutor-subject-form"
                onSubmit={handleSubmit}
                aria-busy={isSubmitting}
            >
                <div className="tutor-subject-field">
                    <label htmlFor="requested-subject-name">
                        Subject name
                    </label>

                    <input
                        id="requested-subject-name"
                        type="text"
                        maxLength={100}
                        placeholder="For example, Machine Learning"
                        value={name}
                        onChange={(event) => {
                            setName(event.target.value)
                            setError('')
                        }}
                        disabled={isSubmitting}
                        required
                        autoFocus
                    />
                </div>

                <div className="tutor-subject-field">
                    <label htmlFor="requested-subject-reason">
                        Why should we add this subject? (optional)
                    </label>

                    <textarea
                        id="requested-subject-reason"
                        rows={4}
                        maxLength={1000}
                        placeholder="Briefly describe what you would teach."
                        value={proposalReason}
                        onChange={(event) => {
                            setProposalReason(event.target.value)
                            setError('')
                        }}
                        disabled={isSubmitting}
                    />
                </div>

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
                        disabled={isSubmitting}
                    >
                        Cancel
                    </button>

                    <button
                        type="submit"
                        className="booking-dialog-primary"
                        disabled={isSubmitting || !name.trim()}
                    >
                        {isSubmitting ? 'Submitting...' : 'Submit request'}
                    </button>
                </div>
            </form>
        </BookingDialog>
    )
}

export default RequestSubjectDialog