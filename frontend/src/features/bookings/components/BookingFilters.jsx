import BookingSortSelect from './BookingSortSelect.jsx'

function BookingFilters({
    bookingFilters, outcomeFilters, filter, outcome, sortOrder, openIssues,
    onFilterChange, onOutcomeChange, onSortChange, onToggleOpenIssues,
    outcomeLabel = 'Filter past sessions by outcome',
}) {
    return (
        <>
            <div className="booking-filter-bar">
                <div className="booking-filters" role="group" aria-label="Filter bookings">
                    {bookingFilters.map((option) => (
                        <button
                            key={option.value}
                            type="button"
                            className="booking-filter"
                            aria-pressed={filter === option.value}
                            onClick={() => onFilterChange(option.value)}
                        >
                            {option.label}
                        </button>
                    ))}
                </div>
                <div className="booking-filter-actions">
                    {filter !== 'UPCOMING' && (
                        <BookingSortSelect filter={filter} value={sortOrder} onChange={onSortChange} />
                    )}
                    <button
                        type="button"
                        className="tutor-booking-issues-filter"
                        aria-pressed={openIssues}
                        onClick={onToggleOpenIssues}
                    >
                        Open issues
                    </button>
                </div>
            </div>
            {filter === 'PAST' && (
                <div
                    className="tutor-booking-outcome-filters"
                    role="group"
                    aria-label={outcomeLabel}
                >
                    {outcomeFilters.map((option) => (
                        <button
                            key={option.value}
                            type="button"
                            className="tutor-booking-outcome-filter"
                            aria-pressed={outcome === option.value}
                            onClick={() => onOutcomeChange(option.value)}
                        >
                            {option.label}
                        </button>
                    ))}
                </div>
            )}
        </>
    )
}

export default BookingFilters
