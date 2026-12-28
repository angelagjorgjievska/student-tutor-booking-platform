import { Calendar, CalendarDays, Clock, Clock3, ClipboardList, CreditCard } from 'lucide-react'
import { bookingIssueStatusLabels, getBookingStatusLabel } from '../utils/bookingStatus.js'

function BookingFacts({ booking, dateLabel, startTime, endTime, paymentLabel, paymentContent, showBookingStatus = false, tutorView = false }) {
    const DateIcon = tutorView ? CalendarDays : Calendar
    const TimeIcon = tutorView ? Clock3 : Clock
    return (
        <dl className="booking-details-facts">
            <div>
                <dt><DateIcon size={18} aria-hidden="true" />Date</dt>
                <dd>{dateLabel}</dd>
            </div>
            <div>
                <dt><TimeIcon size={18} aria-hidden="true" />Time</dt>
                <dd>{startTime}–{endTime}</dd>
            </div>
            {showBookingStatus && (
                <div>
                    <dt><ClipboardList size={18} aria-hidden="true" />Booking status</dt>
                    <dd className="booking-details-statuses">
                        <span>{getBookingStatusLabel(booking)}</span>
                        {bookingIssueStatusLabels[booking.issueStatus] && (
                            <span className="booking-details-issue-status" data-issue-status={booking.issueStatus}>
                                {bookingIssueStatusLabels[booking.issueStatus]}
                            </span>
                        )}
                    </dd>
                </div>
            )}
            <div>
                <dt><CreditCard size={18} aria-hidden="true" />{paymentLabel}</dt>
                <dd aria-live="polite">{paymentContent}</dd>
            </div>
        </dl>
    )
}

export default BookingFacts
