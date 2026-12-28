import { Star, BookOpen, Clock, Mail } from 'lucide-react'
import { formatNumber, formatRating} from "../../../shared/utils/formatters.js";

function TutorProfileHeader({ tutor }) {
    const fullName = `${tutor.name ?? ''} ${tutor.surname ?? ''}`
    const initials = `${tutor.name?.[0] ?? ''}${tutor.surname?.[0] ?? ''}`
    const reviewCount = tutor.reviewCount ?? 0

    return (
        <section className="tutor-profile-header" aria-label="Tutor overview">
            <div className="tutor-profile-avatar">
                {tutor.profileImageUrl ? (
                    <img src={tutor.profileImageUrl} alt={fullName} />
                ) : (
                    initials
                )}
            </div>

            <div className="tutor-profile-identity">
                <h1>{fullName}</h1>
                <p className="tutor-profile-headline">{tutor.headline}</p>

                {tutor.email && (
                    <a className="tutor-profile-email" href={`mailto:${tutor.email}`}>
                        <Mail size={16} aria-hidden="true" />
                        <span>{tutor.email}</span>
                    </a>
                )}

                <div className="tutor-profile-meta">
                    <span>
                        <Star size={16} aria-hidden="true" />
                        <strong>{formatRating(tutor.averageRating)} / 5</strong>
                        ({reviewCount} {reviewCount === 1 ? 'review' : 'reviews'})
                    </span>
                    <span>
                        <BookOpen size={16} aria-hidden="true" />
                        {formatNumber(tutor.totalSessions)} sessions
                    </span>
                    <span>
                        <Clock size={16} aria-hidden="true" />
                        {tutor.availabilityLabel ?? 'No available slots'}
                    </span>
                </div>
            </div>
        </section>
    )
}

export default TutorProfileHeader