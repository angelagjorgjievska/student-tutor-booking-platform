import { formatLocalDate } from '../utils/availability.js'

function BookingCalendar({ month, onMonthChange, slots, selectedDate, onDateChange, mode = 'booking' }) {
    const isAvailabilityMode = mode === 'availability'
    const isStudentMode = mode === 'student'
    const canBrowseHistory = isAvailabilityMode || isStudentMode
    const year = month.getFullYear()
    const monthIndex = month.getMonth()



    const monthLabel = new Intl.DateTimeFormat('en-US', {
        month: 'long',
        year: 'numeric',
    }).format(month)

    const firstDay = new Date(year, monthIndex, 1)

    const emptyDays = (firstDay.getDay() + 6) % 7

    const daysInMonth = new Date(
        year,
        monthIndex + 1,
        0
    ).getDate()

    const weekdays = [
        'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun',
    ]

    const today = new Date()
    const currentMonth = new Date(
        today.getFullYear(),
        today.getMonth(),
        1
    )

    const canGoBack = canBrowseHistory || firstDay.getTime() > currentMonth.getTime()

    const calendarSlots = canBrowseHistory
        ? slots
        : slots.filter((slot) => {
            const start = new Date(slot.start)
            const end = new Date(slot.end)
            const duration = (end - start) / 60000


            return (
                duration === 60 && (slot.booked || start > today)
            )
        })

    const datesWithSlots = new Set(
        calendarSlots.map((slot) => slot.start.slice(0, 10))
    )

    const availableDates = new Set(
        calendarSlots
            .filter(
                (slot) =>
                    !slot.booked &&
                    new Date(slot.start) > today
            )
            .map((slot) => slot.start.slice(0, 10))
    )

    const bookedDates = new Set(
        calendarSlots
            .filter((slot) => slot.booked)
            .map((slot) => slot.start.slice(0, 10))
    )

    return (
        <section
            className={`booking-calendar ${
                isAvailabilityMode ? 'booking-calendar--availability' : ''
            }`}
        >
            <h2 id="booking-calendar-title">
                {isAvailabilityMode
                    ? 'Your availability'
                    : isStudentMode ? 'Your lessons' : 'Choose date & time'}
            </h2>

            <div className="booking-calendar-navigation">
                <button
                    type="button"
                    aria-label="Previous month"
                    disabled={!canGoBack}
                    onClick={() => onMonthChange(-1)}
                >
                    <span aria-hidden="true">‹</span>
                </button>

                <h3 aria-live="polite">{monthLabel}</h3>

                <button
                    type="button"
                    aria-label="Next month"
                    onClick={() => onMonthChange(1)}
                >
                    <span aria-hidden="true">›</span>
                </button>
            </div>

            <div className="booking-calendar-grid">
                {weekdays.map((day) => (
                    <span
                        key={day}
                        className="booking-calendar-weekday"
                    >
                        {day}
                    </span>
                ))}

                {Array.from({ length: emptyDays }, (_, index) => (
                    <span
                        key={`empty-${index}`}
                        aria-hidden="true"
                    />
                ))}

                {Array.from({ length: daysInMonth }, (_, index) => {
                    const day = index + 1
                    const date = new Date(year, monthIndex, day)
                    const dateKey = formatLocalDate(date)

                    const isAvailable = availableDates.has(dateKey)
                    const isBooked = bookedDates.has(dateKey)
                    const hasSlots = datesWithSlots.has(dateKey)
                    const isSelected = selectedDate === dateKey

                    const dateLabel = new Intl.DateTimeFormat('en-US', {
                        dateStyle: 'full',
                    }).format(date)

                    return (
                        <button
                            key={dateKey}
                            type="button"
                            className={`booking-calendar-day ${
                                isAvailable
                                    ? 'is-available'
                                    : isBooked
                                        ? 'is-booked-only'
                                        : ''
                            } ${isSelected ? 'is-selected' : ''}`}
                            disabled={!canBrowseHistory && !hasSlots}
                            aria-label={`${dateLabel}. ${
                                isAvailable ? 'Has available slots. ' : ''
                            }${
                                isBooked ? (isStudentMode ? 'Has lessons. ' : 'Has booked slots. ') : ''
                            }${
                                !hasSlots ? (isStudentMode ? 'No lessons.' : 'No slots.') : ''
                            }`}
                            aria-pressed={isSelected}
                            onClick={() => onDateChange(dateKey)}
                        >
                            <span>{day}</span>

                            {isAvailabilityMode && (
                                <span
                                    className="booking-calendar-markers"
                                    aria-hidden="true"
                                >
                                    {isAvailable && (
                                        <span className="booking-calendar-marker is-free" />
                                    )}

                                    {isBooked && (
                                        <span className="booking-calendar-marker is-reserved" />
                                    )}
                                </span>
                            )}
                        </button>
                    )
                })}
            </div>

            {isAvailabilityMode && (
                <div className="booking-calendar-legend">
                    <span>
                        <span className="booking-calendar-marker is-free" />
                        Available
                    </span>

                    <span>
                        <span className="booking-calendar-marker is-reserved" />
                            Booked
                    </span>
                </div>
            )}

        </section>
    )
}

export default BookingCalendar
