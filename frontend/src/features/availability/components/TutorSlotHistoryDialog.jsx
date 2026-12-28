import { useEffect, useState } from 'react'
import { Navigate } from 'react-router-dom'
import BookingDialog from '../../../shared/components/BookingDialog.jsx'
import { getSlotHistory } from '../api/availabilityApi.js'
import { bookingStatusLabels } from '../../bookings/utils/bookingStatus.js'
import './TutorSlotHistoryDialog.css'

const actionLabels = {
    CREATED: 'Booking created',
    CANCELLED: 'Booking cancelled',
    COMPLETED: 'Lesson completed',
    NOT_HELD: 'Lesson marked as not held',
    RESCHEDULED: 'Booking rescheduled',
    OUTCOME_CORRECTED: 'Lesson outcome corrected',
}

const roleLabels = {
    STUDENT: 'Student',
    TUTOR: 'Tutor',
    ADMIN: 'Administrator',
}

const dateFormatter = new Intl.DateTimeFormat('en-GB', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
})

function formatMoment(value) {
    if (!value) return '—'

    const date = new Date(value)

    return Number.isNaN(date.getTime())
        ? '—'
        : dateFormatter.format(date)
}

function formatSlot(start, end) {
    return `${formatMoment(start)}–${end?.slice(11, 16) ?? '—'}`
}

function TutorSlotHistoryDialog({ slot, onClose }) {
    const [history, setHistory] = useState([])
    const [status, setStatus] = useState('loading')
    const [error, setError] = useState('')
    const [reloadKey, setReloadKey] = useState(0)
    const [isSessionExpired, setIsSessionExpired] = useState(false)

    useEffect(() => {
        const controller = new AbortController()

        async function loadHistory() {
            setStatus('loading')
            setError('')

            try {
                const data = await getSlotHistory(
                    slot.id,
                    controller.signal
                )

                if (controller.signal.aborted) return

                setHistory(data)
                setStatus('success')
            } catch (error) {
                if (controller.signal.aborted) return

                if (error.status === 401) {
                    setIsSessionExpired(true)
                    return
                }

                setError(
                    error.message || 'Unable to load slot history.'
                )
                setStatus('error')
            }
        }

        loadHistory()

        return () => controller.abort()
    }, [slot.id, reloadKey])

    if (isSessionExpired) {
        return (
            <Navigate
                to="/login"
                replace
                state={{ from: '/tutor/availability' }}
            />
        )
    }

    return (
        <BookingDialog title="Slot history" onClose={onClose}>
            <div className="slot-history">
                <p className="slot-history-date">
                    {formatSlot(slot.start, slot.end)}
                </p>

                {status === 'loading' && (
                    <p role="status">Loading slot history...</p>
                )}

                {status === 'error' && (
                    <div>
                        <p className="booking-dialog-error" role="alert">
                            {error}
                        </p>

                        <button
                            type="button"
                            className="booking-dialog-secondary"
                            onClick={() =>
                                setReloadKey((previous) => previous + 1)
                            }
                        >
                            Try again
                        </button>
                    </div>
                )}

                {status === 'success' && (
                    history.length === 0 ? (
                        <p>No booking history recorded for this slot.</p>
                    ) : (
                        <ol className="slot-history-list">
                            {history.map((event) => {
                                const isRescheduled =
                                    event.action === 'RESCHEDULED'

                                const movedAway =
                                    isRescheduled &&
                                    event.previousSlotId === slot.id &&
                                    event.newSlotId !== slot.id

                                const eventTitle = isRescheduled
                                    ? movedAway
                                        ? 'Rescheduled to another slot'
                                        : 'Rescheduled into this slot'
                                    : actionLabels[event.action]
                                    ?? event.action

                                const slotStatus = movedAway
                                    ? event.previousStatus
                                    : event.newStatus

                                return (
                                    <li
                                        key={event.id}
                                        className="slot-history-item"
                                    >
                                        <div className="slot-history-heading">
                                            <h3>{eventTitle}</h3>

                                            {event.createdAt && (
                                                <time dateTime={event.createdAt}>
                                                    {formatMoment(event.createdAt)}
                                                </time>
                                            )}
                                        </div>

                                        <p className="slot-history-student">
                                            {event.studentName}
                                            {' · '}
                                            Booking #{event.bookingId}
                                        </p>

                                        {isRescheduled && (
                                            <p>
                                                {movedAway ? 'New slot: ' : 'Previous slot: '}

                                                {movedAway
                                                    ? formatSlot(
                                                        event.newStartTime,
                                                        event.newEndTime
                                                    )
                                                    : formatSlot(
                                                        event.previousStartTime,
                                                        event.previousEndTime
                                                    )}
                                            </p>
                                        )}

                                        {event.action === 'OUTCOME_CORRECTED' ? (
                                            <p>
                                                {bookingStatusLabels[event.previousStatus]
                                                    ?? event.previousStatus}
                                                {' → '}
                                                {bookingStatusLabels[event.newStatus]
                                                    ?? event.newStatus}
                                            </p>
                                        ) : slotStatus && (
                                            <p>
                                                {movedAway
                                                    ? 'Outcome before rescheduling: '
                                                    : 'Status at this event: '}
                                                {bookingStatusLabels[slotStatus]
                                                    ?? slotStatus}
                                            </p>
                                        )}

                                        {event.reason?.trim() && (
                                            <p className="slot-history-reason">
                                                {event.reason}
                                            </p>
                                        )}

                                        <span className="slot-history-actor">
                                            Recorded by{' '}
                                            {roleLabels[event.changedByRole]
                                                ?? event.changedByRole}
                                        </span>
                                    </li>
                                )
                            })}
                        </ol>
                    )
                )}

                <div className="booking-dialog-actions">
                    <button
                        type="button"
                        className="booking-dialog-secondary"
                        onClick={onClose}
                    >
                        Close
                    </button>
                </div>
            </div>
        </BookingDialog>
    )
}

export default TutorSlotHistoryDialog