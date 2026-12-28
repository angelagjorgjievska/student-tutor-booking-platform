function BookingTimeSlots({selectedDate, slots, selectedSlotId, onSlotChange
}) {
    const dateLabel = new Intl.DateTimeFormat('en-US', {
        weekday: 'short',
        month: 'short',
        day: 'numeric',
    }).format(new Date(`${selectedDate}T00:00:00`))

    return (
        <section
            className="booking-time-slots"
            aria-labelledby="booking-times-title"
        >
            <h3 id="booking-times-title">
                Session times for {dateLabel}
            </h3>

            {slots.length === 0 ? (
                <p>No slots for this date.</p>
            ) : (
                <div className="booking-time-grid">
                    {slots.map((slot) => {
                        const isSelected = slot.id === selectedSlotId

                        return (
                            <button
                                key={slot.id}
                                type="button"
                                className={`booking-time-button ${
                                    isSelected ? 'is-selected' : ''
                                }`}
                                disabled={slot.booked}
                                aria-pressed={isSelected}
                                onClick={() => onSlotChange(slot.id)}
                            >
                                <span>
                                    {slot.start.slice(11, 16)}
                                </span>

                                {slot.booked && (
                                    <small>Booked</small>
                                )}

                            </button>
                        )
                    })}
                </div>
            )}
        </section>
    )
}

export default BookingTimeSlots