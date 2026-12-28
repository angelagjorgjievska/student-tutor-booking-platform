import { bookingIssueTypeLabels } from '../../bookings/utils/bookingStatus.js'
import { useId, useState } from 'react'
import { respondToBookingIssue } from '../api/bookingIssueApi.js'
import TutorIssueResponse from './TutorIssueResponse.jsx'
import { Reply } from 'lucide-react'

function BookingIssueSummary({ booking, canRespond = false, onIssueChanged, }) {
    const responseInputId = useId()

    const [isEditingResponse, setIsEditingResponse] = useState(false)
    const [responseText, setResponseText] = useState('')
    const [isSavingResponse, setIsSavingResponse] = useState(false)
    const [responseError, setResponseError] = useState('')

    if (!booking?.issueStatus) return null

    const isResolved = booking.issueStatus === 'RESOLVED'

    const resolvedDate = booking.issueResolvedAt
        ? new Date(booking.issueResolvedAt)
        : null

    const resolvedDateLabel =
        resolvedDate && !Number.isNaN(resolvedDate.getTime())
            ? new Intl.DateTimeFormat('en-GB', {
                day: 'numeric',
                month: 'short',
                year: 'numeric',
                hour: '2-digit',
                minute: '2-digit',
                hour12: false,
            }).format(resolvedDate)
            : ''

    function handleOpenResponse() {
        if (isSavingResponse || !canRespond || isResolved) return

        setResponseText(booking.tutorResponse ?? '')
        setResponseError('')
        setIsEditingResponse(true)
    }

    function handleCloseResponse() {
        if (isSavingResponse) return

        setResponseError('')
        setIsEditingResponse(false)
    }

    async function handleSaveResponse(event) {
        event.preventDefault()

        if (
            isSavingResponse ||
            !canRespond ||
            isResolved ||
            !booking.issueId
        ) {
            return
        }

        setResponseError('')

        if (!responseText.trim()) {
            setResponseError('Please enter your response.')
            return
        }

        setIsSavingResponse(true)

        try {
            await respondToBookingIssue(
                booking.issueId,
                responseText
            )

            setIsEditingResponse(false)
            onIssueChanged?.()
        } catch (error) {
            setResponseError(error.message || 'Unable to save your response.')

            if (error.status === 409) {
                onIssueChanged?.()
            }
        } finally {
            setIsSavingResponse(false)
        }
    }

    return (
        <section
            className="booking-details-issue"
            data-issue-status={booking.issueStatus}
            aria-label="Problem report"
        >
            <h2>Problem report</h2>

            <p className="booking-details-issue-reason">
                {bookingIssueTypeLabels[booking.issueType]
                    ?? booking.issueType
                    ?? 'Reason not provided.'}
            </p>

            {booking.issueDescription?.trim() && (
                <p className="booking-details-issue-description">
                    {booking.issueDescription}
                </p>
            )}

            <TutorIssueResponse issue={booking} />

            {canRespond && !isResolved && booking.issueId && (
                <div className="booking-issue-response-controls">
                    {isEditingResponse ? (
                        <form
                            onSubmit={handleSaveResponse}
                            aria-busy={isSavingResponse}
                        >
                            <div className="booking-issue-field">
                                <label htmlFor={responseInputId}>
                                    Your response
                                </label>

                                <textarea
                                    id={responseInputId}
                                    value={responseText}
                                    onChange={(event) =>
                                        setResponseText(event.target.value)
                                    }
                                    placeholder="Explain what happened from your perspective..."
                                    rows={5}
                                    maxLength={1000}
                                    required
                                    disabled={isSavingResponse}
                                    autoFocus
                                />
                            </div>

                            <p className="booking-issue-response-hint">
                                Your response will be visible to the student
                                and administrator. You can edit it while
                                the report is open.
                            </p>

                            <div className="booking-dialog-actions">
                                <button
                                    type="button"
                                    className="booking-dialog-secondary"
                                    disabled={isSavingResponse}
                                    onClick={handleCloseResponse}
                                >
                                    Back
                                </button>

                                <button
                                    type="submit"
                                    className="booking-dialog-primary"
                                    disabled={isSavingResponse}
                                >
                                    {isSavingResponse
                                        ? 'Saving...'
                                        : 'Save response'}
                                </button>
                            </div>
                        </form>
                    ) : (
                        <button
                            type="button"
                            className="booking-issue-response-button"
                            onClick={handleOpenResponse}
                        >
                            <Reply size={18} aria-hidden="true" />
                            <span>{booking.tutorResponse
                                ? 'Edit response'
                                : 'Respond to report'}</span>
                        </button>
                    )}

                    {responseError && (
                        <p className="booking-dialog-error" role="alert">
                            {responseError}
                        </p>
                    )}
                </div>
            )}

            {isResolved ? (
                <div className="booking-issue-resolution">
                    <h3>Administrator’s resolution</h3>

                    <p className="booking-issue-resolution-text">
                        {booking.issueResolution?.trim()
                            || 'This report has been closed. No resolution explanation is available.'}
                    </p>

                    <div className="booking-issue-resolution-meta">
                        {booking.issueResolvedByName && (
                            <span>Resolved by administrator</span>
                        )}

                        {resolvedDateLabel && (
                            <time dateTime={booking.issueResolvedAt}>
                                {resolvedDateLabel}
                            </time>
                        )}
                    </div>
                </div>
            ) : (
                <p className="booking-issue-awaiting-review">
                    This report is awaiting administrator review.
                </p>
            )}
        </section>
    )
}

export default BookingIssueSummary
