import { notHeldReasonLabels } from '../utils/bookingStatus.js'

function BookingLessonInfo({ booking }) {
    return (
        <>
            <div className="booking-details-topic">
                <h2>Lesson topic</h2>
                <p>{booking.topic?.trim() || 'No topic provided.'}</p>
            </div>

            {booking.status === 'NOT_HELD' && (
                <div className="booking-details-outcome">
                    <h2>Lesson not held</h2>
                    <p className="booking-details-outcome-reason">
                        {notHeldReasonLabels[booking.notHeldReason] ?? 'Reason not provided.'}
                    </p>
                    {booking.notHeldDescription?.trim() && (
                        <p className="booking-details-outcome-description">
                            {booking.notHeldDescription}
                        </p>
                    )}
                </div>
            )}
        </>
    )
}

export default BookingLessonInfo
