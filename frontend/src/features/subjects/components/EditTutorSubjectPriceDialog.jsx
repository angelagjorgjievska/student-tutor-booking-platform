import { useState } from 'react'
import BookingDialog from '../../../shared/components/BookingDialog.jsx'
import { updateMyTutorSubjectPrice } from '../../tutors/api/tutorApi.js'

function EditTutorSubjectPriceDialog({ subject, onClose, onUpdated }) {
    const [price, setPrice] = useState(String(subject.price ?? ''))
    const [isSaving, setIsSaving] = useState(false)
    const [error, setError] = useState('')

    const isUnchanged = Number(price) === Number(subject.price)

    async function handleSubmit(event) {
        event.preventDefault()

        if(isSaving || isUnchanged) return

        const numericPrice = Number(price)

        if(!Number.isFinite(numericPrice) || numericPrice <= 0){
            setError('Please enter a price greater than zero.')
            return
        }

        setError('')
        setIsSaving(true)

        try {
            const updatedSubject = await updateMyTutorSubjectPrice({
                subjectId: subject.subjectId,
                price: numericPrice,
            })

            onUpdated(updatedSubject)
        } catch (error) {
            setError(
                error.code === 'ERR_NETWORK'
                    ? 'Unable to connect to the server. Please try again.'
                    : error.message || 'Unable to update the price.'
            )
        } finally {
            setIsSaving(false)
        }
    }

    return (
        <BookingDialog
            title="Edit price"
            onClose={onClose}
            isBusy={isSaving}
        >
            <p className="booking-dialog-description">
                Update your price for <strong>{subject.subjectName}</strong>.
            </p>

            <form
                className="tutor-subject-form"
                onSubmit={handleSubmit}
                aria-busy={isSaving}
            >

                <div className="tutor-subject-field">
                    <label htmlFor="tutor-edit-subject-price">
                        Price per lesson (USD)
                    </label>

                    <input
                        id="tutor-edit-subject-price"
                        type="number"
                        min="0.01"
                        max="99999999.99"
                        step="0.01"
                        inputMode="decimal"
                        value={price}
                        onChange={(event) => {
                            setPrice(event.target.value)
                            setError('')
                        }}
                        disabled={isSaving}
                        required
                        autoFocus
                    />

                    <p className="tutor-subject-help">
                        Each lesson lasts exactly one hour.
                        The new price applies to new bookings.
                        Existing payments stay unchanged.
                    </p>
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
                        disabled={isSaving}
                    >
                        Cancel
                    </button>

                    <button
                        type="submit"
                        className="booking-dialog-primary"
                        disabled={isSaving || !price || isUnchanged}
                    >
                        {isSaving ? 'Saving...' : 'Save changes'}
                    </button>
                </div>
            </form>
        </BookingDialog>
    )
}

export default EditTutorSubjectPriceDialog