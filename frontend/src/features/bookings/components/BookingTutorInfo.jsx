import { Star } from 'lucide-react'
import { formatRating } from "../../../shared/utils/formatters.js";

function BookingTutorInfo({ tutor }) {
    const fullName = `${tutor.name ?? ''} ${tutor.surname ?? ''}`.trim() || 'Tutor'

    const initials = `${tutor.name?.[0] ?? ''}${tutor.surname?.[0] ?? ''}`.toUpperCase() || 'T'

    return (
        <div className="booking-tutor-info">
            <div className="booking-tutor-avatar" aria-hidden="true">
                {tutor.profileImageUrl ? (
                    <img src={tutor.profileImageUrl} alt="" />
                ) : (
                    initials
                )}
            </div>

            <div className="booking-tutor-details">
                <h2>{fullName}</h2>
                <p className="booking-tutor-headline">{tutor.headline}</p>

                <div className="booking-tutor-rating">
                    <Star
                        size={14}
                        fill="currentColor"
                        aria-hidden="true"
                    />
                    <span>{formatRating(tutor.averageRating)} rating</span>
                </div>
            </div>
        </div>
    )
}

export default BookingTutorInfo