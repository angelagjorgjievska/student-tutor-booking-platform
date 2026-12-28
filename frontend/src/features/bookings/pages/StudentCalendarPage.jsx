import { useEffect, useState } from 'react'
import { Navigate } from 'react-router-dom'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import StudentSidebar from '../../../shared/layout/StudentSidebar.jsx'
import BookingCalendar from '../../availability/components/BookingCalendar.jsx'
import StudentBookingCard from '../components/StudentBookingCard.jsx'
import { getStudentCalendar } from '../api/bookingApi.js'
import { formatLocalDate } from '../../availability/utils/availability.js'
import './MyBookingsPage.css'
import './BookingPage.css'
import './StudentCalendarPage.css'

function StudentCalendarPage() {
    const [selectedDate, setSelectedDate] = useState(() => formatLocalDate(new Date()))
    const [month, setMonth] = useState(() => new Date(new Date().getFullYear(), new Date().getMonth(), 1))
    const [result, setResult] = useState({ key: '', bookings: [], error: null })
    const [retry, setRetry] = useState(0)
    const monthKey = formatLocalDate(month).slice(0, 7)

    useEffect(() => {
        const controller = new AbortController()
        getStudentCalendar(monthKey, controller.signal)
            .then((bookings) => {
                if (!controller.signal.aborted) setResult({ key: monthKey, bookings, error: null })
            })
            .catch((error) => {
                if (!controller.signal.aborted) setResult({ key: monthKey, bookings: [], error })
            })
        return () => controller.abort()
    }, [monthKey, retry])

    function changeMonth(offset) {
        const nextMonth = new Date(month.getFullYear(), month.getMonth() + offset, 1)
        setMonth(nextMonth)
        setSelectedDate(formatLocalDate(nextMonth))
    }

    function goToToday() {
        const today = new Date()
        setMonth(new Date(today.getFullYear(), today.getMonth(), 1))
        setSelectedDate(formatLocalDate(today))
    }

    if (result.error?.status === 401) {
        return <Navigate to="/login" replace state={{ from: '/student/calendar' }} />
    }

    const isLoading = result.key !== monthKey
    const bookings = isLoading ? [] : result.bookings
    const slots = bookings.map((booking) => ({
        start: booking.startTime,
        end: booking.endTime,
        booked: true,
    }))
    const dailyBookings = bookings.filter((booking) => booking.startTime.slice(0, 10) === selectedDate)
    const dateLabel = new Intl.DateTimeFormat('en-US', { dateStyle: 'full' })
        .format(new Date(selectedDate + 'T00:00:00'))

    return (
        <>
            <Header />
            <main className="page-shell my-bookings-page">
                <StudentSidebar />
                <div className="my-bookings-content student-calendar-content">
                    <div className="student-calendar-heading">
                        <div>
                            <h1>Calendar</h1>
                            <p>View your lessons and open their booking details.</p>
                        </div>
                        <button type="button" className="student-calendar-today" onClick={goToToday}>
                            Today
                        </button>
                    </div>
                    <div className="student-calendar-layout">
                        <BookingCalendar
                            month={month}
                            onMonthChange={changeMonth}
                            slots={slots}
                            selectedDate={selectedDate}
                            onDateChange={setSelectedDate}
                            mode="student"
                        />
                        <section className="student-calendar-agenda" aria-labelledby="student-agenda-title" aria-busy={isLoading}>
                            <h2 id="student-agenda-title">{dateLabel}</h2>
                            {isLoading ? <p role="status">Loading your calendar…</p> : result.error ? (
                                <div role="alert">
                                    <p>{result.error.message}</p>
                                    <button type="button" className="student-calendar-today" onClick={() => {
                                        setResult({ key: '', bookings: [], error: null })
                                        setRetry((value) => value + 1)
                                    }}>Try again</button>
                                </div>
                            ) : dailyBookings.length === 0 ? (
                                <p className="student-calendar-empty">No lessons on this date.</p>
                            ) : (
                                <ul className="student-calendar-lessons">
                                    {dailyBookings.map((booking) => <StudentBookingCard key={booking.id} booking={booking} />)}
                                </ul>
                            )}
                        </section>
                    </div>
                </div>
            </main>
            <Footer />
        </>
    )
}

export default StudentCalendarPage
