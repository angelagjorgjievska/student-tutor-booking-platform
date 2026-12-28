import { Video } from 'lucide-react'

function BookingMeetingCard({ meetLink, hostEmail, showHost = false }) {
    return (
        <div className="booking-details-meeting">
            <Video size={24} aria-hidden="true" />
            <div className="booking-details-meeting-info">
                <h2>Online lesson</h2>
                <p>{meetLink || 'The meeting link is not available yet.'}</p>
                {showHost && meetLink && (
                    <p>
                        {hostEmail ? (
                            <>To host this session, join with <strong>{hostEmail}</strong>.</>
                        ) : (
                            'Host account not recorded for this session.'
                        )}
                    </p>
                )}
            </div>
            {meetLink && (
                <a
                    href={meetLink}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="booking-details-join"
                >
                    <Video size={18} aria-hidden="true" />
                    Join session
                </a>
            )}
        </div>
    )
}

export default BookingMeetingCard
