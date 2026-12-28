import { Users, Award, Star } from 'lucide-react'
import { formatNumber, formatRating } from '../../../shared/utils/formatters.js'

function TutorProfileStats({ tutor }) {
    const items = [
        {
            label: 'Session taught',
            value: formatNumber(tutor.totalSessions),
            icon: Users,
        },
        {
            label: 'Average rating',
            value: `${formatRating(tutor.averageRating)} /5`,
            icon: Award,
        },
        {
            label: 'Written reviews',
            value: formatNumber(tutor.reviewCount),
            icon: Star,
        },
    ]

    return (
        <div className="tutor-profile-stats" role="group" aria-label="Tutor statistics">
            {items.map(({ label, value, icon: Icon}) => (
                <div className="tutor-profile-stat" key={label}>
                    <Icon size={22} aria-hidden="true" />
                    <strong>{value}</strong>
                    <span>{label}</span>
                </div>
            ))}
        </div>
    )

}

export default TutorProfileStats