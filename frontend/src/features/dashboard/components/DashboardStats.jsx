import { Link } from 'react-router-dom'
import { ArrowRight } from 'lucide-react'
import './DashboardStats.css'

function DashboardStats({ label, items, isBusy = false }) {
    return (
        <section
            className="dashboard-stats"
            aria-label={label}
            aria-busy={isBusy}
        >
            {items.map((item) => {
                const Icon = item.icon

                return (
                    <article
                        key={item.key}
                        className="dashboard-stats-item"
                        data-highlight={item.highlight || undefined}
                    >
                        <div className="dashboard-stats-icon" aria-hidden="true">
                            <Icon size={19} />
                        </div>

                        <p className="dashboard-stats-value">
                            {item.value}
                            {item.suffix && <span>{item.suffix}</span>}
                        </p>

                        <h2 className="dashboard-stats-label">
                            {item.label}
                        </h2>

                        {item.detail && (
                            <div className="dashboard-stats-detail">
                                {item.detail}
                            </div>
                        )}

                        {item.to && (
                            <Link className="dashboard-stats-link" to={item.to}>
                                {item.linkLabel}
                                <ArrowRight size={14} aria-hidden="true" />
                            </Link>
                        )}
                    </article>
                )
            })}
        </section>
    )
}

export default DashboardStats