function BookingSortSelect({ filter, value, onChange }) {
    return (
        <label className="booking-sort">
            <span>{filter === 'CANCELLED' ? 'Sort by cancellation date' : 'Sort by lesson date'}</span>
            <select value={value} onChange={(event) => onChange(event.target.value)}>
                <option value="NEWEST">Latest first</option>
                <option value="OLDEST">Earliest first</option>
            </select>
        </label>
    )
}

export default BookingSortSelect
