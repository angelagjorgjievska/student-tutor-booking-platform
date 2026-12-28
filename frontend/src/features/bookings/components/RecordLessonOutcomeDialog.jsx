import { useState } from 'react'
import BookingDialog from '../../../shared/components/BookingDialog.jsx'
import {completeBooking, markBookingNotHeld,} from '../api/bookingApi.js'
import './RecordLessonOutcomeDialog.css'


function RecordLessonOutcomeDialog({ booking, onClose, onSaved }) {
    const [outcome, setOutcome] = useState('held')
    const [reason, setReason] = useState('STUDENT_DID_NOT_ATTEND')
    const [description, setDescription] = useState('')
    const [isSaving, setIsSaving] = useState(false)
    const [error, setError] = useState('')

    const lessonDate = new Intl.DateTimeFormat('en-US', {
        weekday: 'short',
        month: 'short',
        day: 'numeric',
    }).format(new Date(booking.startTime))

    async function handleSaveOutcome(event) {
        event.preventDefault()

        if (isSaving || !booking.awaitingTutorUpdate) return

        setError('')
        setIsSaving(true)

        if (outcome === 'not-held' && reason === 'OTHER' && !description.trim()) {
            setError('Please explain why the lesson was not held.')
            return
        }

        try {
            if (outcome === 'held') {
                await completeBooking(booking.id)
            } else {
                await markBookingNotHeld(booking.id, {
                    reason,
                    description,
                })
            }

            onSaved()
        } catch (error) {
            setError(error.message || 'Unable to save the lesson outcome.')
        } finally {
            setIsSaving(false)
        }
    }

    return (
        <BookingDialog
            title="Record lesson outcome"
            onClose={onClose}
            isBusy={isSaving}
        >
            <form
                className="lesson-outcome-form"
                onSubmit={handleSaveOutcome}
                aria-busy={isSaving}
            >
                <p className="booking-dialog-description">
                    {booking.studentName}
                    {' · '}
                    {lessonDate}
                    {' · '}
                    {booking.startTime.slice(11, 16)}
                    {'–'}
                    {booking.endTime.slice(11, 16)}
                </p>

                <fieldset
                    className="lesson-outcome-fields"
                    disabled={isSaving}
                >
                    <legend>Did this lesson take place?</legend>

                    <label className="lesson-outcome-choice">
                        <input
                            type="radio"
                            name="lesson-outcome"
                            value="held"
                            checked={outcome === 'held'}
                            onChange={() => setOutcome('held')}
                        />

                        <span>
                            <strong>Held as planned</strong>
                            <span className="lesson-outcome-description">
                                The lesson took place.
                            </span>
                        </span>
                    </label>

                    <label className="lesson-outcome-choice">
                        <input
                            type="radio"
                            name="lesson-outcome"
                            value="not-held"
                            checked={outcome === 'not-held'}
                            onChange={() => setOutcome('not-held')}
                        />

                        <span>
                            <strong>Not held</strong>
                            <span className="lesson-outcome-description">
                                The lesson could not take place.
                            </span>
                        </span>
                    </label>

                    {outcome === 'not-held' && (
                        <div className="lesson-outcome-reasons">
                            <label htmlFor="lesson-outcome-reason">
                                What happened?
                            </label>

                            <select
                                id="lesson-outcome-reason"
                                value={reason}
                                onChange={(event) => setReason(event.target.value)}
                                required
                            >
                                <option value="STUDENT_DID_NOT_ATTEND">
                                    The student did not attend
                                </option>

                                <option value="TUTOR_COULD_NOT_ATTEND">
                                    I could not attend
                                </option>

                                <option value="TECHNICAL_PROBLEM">
                                    Technical problem
                                </option>

                                <option value="OTHER">
                                    Other
                                </option>
                            </select>

                            <label htmlFor="lesson-outcome-description">
                                {reason === 'OTHER'
                                    ? 'Explanation (required)'
                                    : 'Additional information (optional)'}
                            </label>

                            <textarea
                                id="lesson-outcome-description"
                                rows={3}
                                maxLength={1000}
                                placeholder="Briefly explain what happened."
                                value={description}
                                required={reason === 'OTHER'}
                                onChange={(event) => setDescription(event.target.value)}
                            />
                        </div>
                    )}
                </fieldset>

                <p className="booking-dialog-description" role="status">
                    {outcome === 'held'
                        ? 'The lesson will be marked as completed.'
                        : reason === 'STUDENT_DID_NOT_ATTEND'
                            ? 'The lesson will be marked as not held. Student absence does not qualify for a refund or free rescheduling.'
                            : 'The lesson will be marked as not held. For paid lessons, the student will be able to request a refund or reschedule without paying again.'}
                </p>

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
                        Back
                    </button>

                    <button
                        type="submit"
                        className="booking-dialog-primary"
                        disabled={isSaving || !booking.awaitingTutorUpdate}
                    >
                        {isSaving ? 'Saving...' : 'Save outcome'}
                    </button>
                </div>
            </form>
        </BookingDialog>
    )
}

export default RecordLessonOutcomeDialog