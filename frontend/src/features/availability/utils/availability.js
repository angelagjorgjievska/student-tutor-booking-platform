export function formatLocalDate(date) {
    const year = date.getFullYear()

    const month = String(date.getMonth() +1).padStart(2, '0')
    const day = String(date.getDate()).padStart(2, '0')

    return `${year}-${month}-${day}`

}


export function getAvailabilityDates(options) {
    const today = new Date()
    today.setHours(0, 0, 0, 0)

    const dates = new Set()

    function addDay(offset) {
        const date = new Date(today)
        date.setDate(today.getDate() + offset)

        dates.add(formatLocalDate(date))
    }

    const daysUntilSunday = (7 - today.getDay()) % 7

    if (options.includes('today')){
        addDay(0)
    }

    if (options.includes('tomorrow')) {
        addDay(1)
    }

    if (options.includes('week')) {
        for (let offset = 0; offset <= daysUntilSunday; offset++) {
            addDay(offset)
        }
    }

    if (options.includes('nextWeek')) {
        const nextMonday = daysUntilSunday + 1

        for (let offset = nextMonday; offset < nextMonday + 7; offset++){
            addDay(offset)
        }
    }

    return [...dates].sort()

}