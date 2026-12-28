import { Link } from 'react-router-dom'
import { ArrowUpRight, CalendarCheck, CheckCircle2, Clock3, Trash2 } from 'lucide-react'
import { getBookingStatusLabel } from '../../bookings/utils/bookingStatus.js'

function TutorAvailabilityDay({ daySlots, selectedDateLabel, now, availableCount, bookedCount, isBusy, onHistory, onRemove }) {
    return (
        <section
            className="tutor-availability-day"
            aria-labelledby="tutor-availability-day-title"
            >

            <h2 id="tutor-availability-day-title">
                Time slots
            </h2>

            <p className="tutor-availability-date">
                {selectedDateLabel}
            </p>

            {daySlots.length === 0 ? (
                <p className="tutor-availability-empty">
                    No time slots on this day.
                </p>
            ) : (
                <ul className="tutor-availability-slots">
                    {daySlots.map((slot) => {
                        const hasStarted = new Date(slot.start) <= now
                        const hasEnded = new Date(slot.end) <= now

                        const awaitingTutorUpdate =
                            slot.bookingId != null &&
                            slot.bookingStatus === 'BOOKED' &&
                            hasEnded

                        let statusLabel = hasStarted
                            ? slot.booked
                                ? 'Past slot'
                                : 'Not booked'
                            : slot.booked
                                ? 'Booked'
                                : 'Available'

                        let statusClass = hasStarted
                            ? 'is-past'
                            : slot.booked
                                ? 'is-booked'
                                : 'is-available'

                        if (slot.bookingStatus) {
                            statusLabel = getBookingStatusLabel({
                                status: slot.bookingStatus,
                                cancelledBy: slot.cancelledBy,
                                awaitingTutorUpdate,
                            })

                            if (slot.bookingStatus === 'COMPLETED') {
                                statusClass = 'is-completed'
                            } else if (awaitingTutorUpdate) {
                                statusClass = 'is-awaiting'
                            } else if (
                                slot.bookingStatus === 'NOT_HELD' ||
                                slot.bookingStatus === 'CANCELLED'
                            ) {
                                statusClass = 'is-past'
                            } else {
                                statusClass = 'is-booked'
                            }
                        }

                        if (slot.rescheduled) {
                            statusLabel += ' · Rescheduled'
                        }

                        return (
                            <li key={slot.id}>
                                <div className="tutor-availability-slot-info">
                                    <span className="tutor-availability-time">
                                        {slot.start.slice(11, 16)}
                                        {' – '}
                                        {slot.end.slice(11, 16)}
                                    </span>

                                    <span className={`tutor-availability-status ${statusClass}`}>
                                        {statusClass === 'is-completed' ||
                                        statusClass === 'is-available' ? (
                                            <CheckCircle2 size={15} aria-hidden="true" />
                                        ) : statusClass === 'is-booked' ? (
                                            <CalendarCheck size={15} aria-hidden="true" />
                                        ) : (
                                            <Clock3 size={15} aria-hidden="true" />
                                        )}

                                        {statusLabel}
                                    </span>

                                    {slot.studentName && (
                                        <span className="tutor-availability-student">
                                        {slot.studentName}
                                    </span>
                                    )}

                                    {slot.hasHistory && (
                                        <button
                                            type="button"
                                            className="tutor-availability-history-button"
                                            disabled={isBusy}
                                            onClick={() => onHistory(slot)}
                                            aria-label={`View history for ${slot.start.slice(11, 16)}–${slot.end.slice(11, 16)}`}
                                        >
                                            View history
                                        </button>
                                    )}
                                </div>

                                {!slot.booked && !hasStarted && slot.bookingStatus !== 'CANCELLED' && (
                                    <button
                                        type="button"
                                        className="tutor-availability-remove-button"
                                        onClick={() => onRemove(slot)}
                                        disabled={isBusy}
                                        aria-label={`Remove slot ${slot.start.slice(11, 16)}–${slot.end.slice(11, 16)}`}
                                    >
                                        <Trash2 size={18} aria-hidden="true" />
                                    </button>
                                )}

                                {slot.booked && slot.bookingId != null && (
                                    <Link
                                        to={`/tutor/bookings/${slot.bookingId}`}
                                        className="tutor-availability-booking-link"
                                        aria-label={`View booking with ${slot.studentName || 'student'} at ${slot.start.slice(11, 16)}`}
                                    >
                                        <ArrowUpRight size={19} aria-hidden="true" />
                                    </Link>
                                )}
                            </li>
                        )
                    })}
                </ul>
            )}

            <p className="tutor-availability-summary" aria-live="polite">
                {availableCount} available · {bookedCount} booked
            </p>
        </section>
    )
}

export default TutorAvailabilityDay
