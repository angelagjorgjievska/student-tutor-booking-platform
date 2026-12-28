import { Star } from 'lucide-react'

function Stats ({ items, status }) {
    if(status === 'loading'){
        return <p className="stats-message">Loading platform stats...</p>
    }

    if(status === 'error'){
        return <p className="stats-message">Stats are unavailable right now.</p>
    }

    return (
        <div className="stats">
            {items.map((item) => (
                <div key={item.label}>
                    <strong>
                        {item.value}
                        {item.showStar && <Star className="stats-rating-star" size={18} aria-hidden="true" fill="currentColor" />}
                    </strong>
                    <span>{item.label}</span>
                </div>
            ))}
        </div>
    )
}

export default Stats;
