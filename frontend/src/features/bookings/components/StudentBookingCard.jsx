import { CalendarDays, Video, Clock, Star } from 'lucide-react'
import './StudentBookingCard.css'
import { Link, useLocation } from 'react-router-dom'
import { getBookingStatusLabel } from '../utils/bookingStatus.js'
import { formatInitials } from '../../../shared/utils/formatters.js'

function StudentBookingCard({ booking }) {
    const location = useLocation()
    const bookingNavigationState = location.pathname === '/student/bookings'
        ? { bookingsReturnTo: location.pathname + location.search } : undefined
    const dateLabel = new Intl.DateTimeFormat('en-US', {
        weekday: 'short',
        month: 'short',
        day: 'numeric'
    }).format(new Date(booking.startTime))

    const startTime = booking.startTime.slice(11,16)
    const endTime = booking.endTime.slice(11,16)

    const isUpcoming =
        booking.status === 'BOOKED' &&
        new Date(booking.endTime) > new Date()

    const canReview  = booking.status === 'COMPLETED' && booking.reviewed === false

    return (
        <li className="student-booking-card">
            <div className="student-booking-avatar" aria-hidden="true">
                {booking.tutorImageUrl ? (
                    <img
                        src={booking.tutorImageUrl}
                        alt=""
                        width={56}
                        height={56}
                        loading="lazy"
                    />
                ) : (
                    formatInitials(booking.tutorName)
                )}
            </div>

            <div className="student-booking-info">
                <h2>{booking.tutorName}</h2>

                <div className="student-booking-time">
                    <span className="student-booking-subject">{booking.subjectName}</span>
                    <span className="student-booking-separator" aria-hidden="true">•</span>

                    <p>
                        <CalendarDays size={16} aria-hidden="true" />
                        <time dateTime={booking.startTime}>{dateLabel}</time>
                    </p>

                    <span className="student-booking-separator" aria-hidden="true">•</span>

                    <p>
                        <Clock size={16} aria-hidden="true" />
                        <span>{startTime}–{endTime}</span>
                    </p>

                    <span className="student-booking-separator" aria-hidden="true">•</span>

                    <span
                        className="student-booking-status"
                        data-status={booking.status}
                    >
                        {getBookingStatusLabel(booking)}
                    </span>

                    {booking.status === 'COMPLETED' &&
                        booking.reviewed === true && (
                            <span className="student-booking-reviewed">
                                Reviewed
                            </span>
                        )}
                </div>
            </div>

            <div className="student-booking-actions">
                {isUpcoming && (
                    booking.meetLink ? (
                        <a
                            href={booking.meetLink}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="student-booking-details student-booking-join"
                        >
                            <Video size={16} aria-hidden="true" />
                            Join
                        </a>
                    ) : (
                        <button
                            type="button"
                            className="student-booking-details student-booking-join"
                            title="Meeting link is not available."
                            disabled
                        >
                            <Video size={16} aria-hidden="true" />
                            Join session
                        </button>
                    )
                )}

                {canReview && (
                    <Link
                        to={`/student/bookings/${booking.id}#booking-review`}
                        state={bookingNavigationState}
                        className="student-booking-details student-booking-leave-review"
                    >
                        <Star size={16}  aria-hidden="true" />
                        Review
                    </Link>
                )}

                <Link
                    to={`/student/bookings/${booking.id}`}
                    state={bookingNavigationState}
                    className="student-booking-details"
                >
                    View details
                </Link>


            </div>
        </li>
    )
}

export default StudentBookingCard
