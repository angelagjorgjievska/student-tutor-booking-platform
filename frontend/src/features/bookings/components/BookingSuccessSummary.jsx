import { BadgeCheck, CalendarDays, Video, CreditCard } from 'lucide-react'
import { Link } from 'react-router-dom'

function BookingSuccessSummary({ booking, tutorUserId }){
    const dateLabel = new Intl.DateTimeFormat('en-US', {
        weekday: 'long',
        month: 'long',
        day: 'numeric',
        year: 'numeric'
    }).format(new Date(booking.slot.start))

    const startTime = booking.slot.start.slice(11, 16)
    const endTime = booking.slot.end.slice(11, 16)

    const statusLabel = booking.status === 'BOOKED'
        ? 'Booked'
        : booking.status

    return (
        <div className="booking-success">
            <p className="booking-dialog-description" role="status">
                Your lesson with <strong>{booking.tutorName}</strong> is reserved.
            </p>

            <div className="booking-success-details">
                <p>
                    <BadgeCheck size={18} aria-hidden="true" />

                    <span>
                        Booking status: <strong>{statusLabel}</strong>
                    </span>
                </p>

                <p>
                    <CreditCard size={18} aria-hidden="true" />

                    <span>
                        Demo payment: <strong>Paid</strong>
                    </span>
                </p>

                <p>
                    <CalendarDays size={18} aria-hidden="true" />

                    <span>
                        {dateLabel} · {startTime}–{endTime}
                    </span>
                </p>
            </div>

            {booking.meetLink && (
                <a
                    className="booking-success-meeting"
                    href={booking.meetLink}
                    target="_blank"
                    rel="noopener noreferrer"
                >
                    <Video size={18} aria-hidden="true" />
                    <span>Open meeting link</span>
                </a>
            )}

            <div className="booking-success-actions">
                <Link
                    className="booking-dialog-secondary"
                    to={`/tutors/${tutorUserId}`}
                >
                    Back to profile
                </Link>
            </div>

            <p className="booking-success-id">
                Booking ID: #{booking.id}
            </p>
        </div>
    )
}

export default BookingSuccessSummary
