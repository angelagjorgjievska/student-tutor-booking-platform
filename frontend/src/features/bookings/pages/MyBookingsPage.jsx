import { Navigate, useSearchParams } from 'react-router-dom'
import BookingFilters from '../components/BookingFilters.jsx'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import useMyBookings from '../hooks/useMyBookings.js'
import Pagination from "../../../shared/components/Pagination.jsx";
import './MyBookingsPage.css'
import StudentBookingCard from "../components/StudentBookingCard.jsx";
import { CalendarDays } from 'lucide-react'
import StudentSidebar from "../../../shared/layout/StudentSidebar.jsx";

const bookingFilters = [
    { value: 'ALL', label: 'All bookings' },
    { value: 'UPCOMING', label: 'Upcoming' },
    { value: 'PAST', label: 'Past' },
    { value: 'CANCELLED', label: 'Cancelled' },
]

const outcomeFilters = [
    { value: 'ALL', label: 'All outcomes' },
    { value: 'COMPLETED', label: 'Completed' },
    { value: 'NOT_HELD', label: 'Not held' },
    { value: 'AWAITING_UPDATE', label: 'Awaiting tutor update' },
]

const bookingEmptyMessages = {
    ALL: "You haven't booked any lessons yet.",
    UPCOMING: 'You have no upcoming sessions.',
    PAST: 'You have no past sessions.',
    CANCELLED: 'You have no cancelled bookings.',
}

function MyBookingsPage() {
    const [searchParams, setSearchParams] = useSearchParams()
    const requestedFilter = searchParams.get('filter') ?? 'ALL'
    const filter = bookingFilters.some((option) => option.value === requestedFilter)
        ? requestedFilter : 'ALL'
    const requestedOutcome = searchParams.get('outcome') ?? 'ALL'
    const outcome = filter === 'PAST' && outcomeFilters.some((option) => option.value === requestedOutcome)
        ? requestedOutcome : 'ALL'
    const sortOrder = searchParams.get('sortOrder') === 'OLDEST' ? 'OLDEST' : 'NEWEST'
    const openIssues = searchParams.get('openIssues') === 'true'
    const requestedPage = Number(searchParams.get('page') ?? '0')
    const page = Number.isSafeInteger(requestedPage) && requestedPage >= 0 ? requestedPage : 0

    function updateBookingSearch(changes) {
        setSearchParams({
            filter, outcome, sortOrder, openIssues: String(openIssues), page: String(page),
            ...changes,
        })
    }

    function setPage(nextPage) {
        updateBookingSearch({ page: String(nextPage) })
    }

    const { bookingsPage, status, error } = useMyBookings(
        page, filter, outcome, openIssues, filter === 'UPCOMING' ? undefined : sortOrder
    )

    const bookings = bookingsPage?.content ?? []
    const totalPages = bookingsPage?.totalPages ?? 0

    function handleFilterChange(nextFilter) {
        if (nextFilter === filter) return

        updateBookingSearch({ filter: nextFilter, outcome: 'ALL', page: '0' })
    }

    function handleOutcomeChange(nextOutcome) {
        if (nextOutcome === outcome) return

        updateBookingSearch({ outcome: nextOutcome, page: '0' })
    }

    function handleToggleOpenIssues() {
        updateBookingSearch({ openIssues: String(!openIssues), page: '0' })
    }

    function handleSortChange(nextSortOrder) {
        updateBookingSearch({ sortOrder: nextSortOrder, page: '0' })
    }

    if (error?.status === 401) {
        return (
            <Navigate
                to="/login"
                replace
                state={{ from: '/student/bookings' }}
            />
        )
    }

    return (
        <>
            <Header />

            <main className="page-shell my-bookings-page">
                <StudentSidebar />

                <div className="my-bookings-content">

                    <h1>My bookings</h1>

                    <BookingFilters
                        bookingFilters={bookingFilters}
                        outcomeFilters={outcomeFilters}
                        filter={filter}
                        outcome={outcome}
                        sortOrder={sortOrder}
                        openIssues={openIssues}
                        onFilterChange={handleFilterChange}
                        onOutcomeChange={handleOutcomeChange}
                        onSortChange={handleSortChange}
                        onToggleOpenIssues={handleToggleOpenIssues}
                        outcomeLabel="Filter past sessions by outcome"
                    />

                    {status === 'loading' && (
                        <p role="status">Loading your bookings...</p>
                    )}

                    {status === 'error' && (
                        <p role="alert">{error?.message}</p>
                    )}


                    {status === 'success' && (
                        bookings.length === 0 ? (
                            <div className="bookings-empty">
                            <span className="bookings-empty-icon" aria-hidden="true">
                                <CalendarDays size={26} strokeWidth={1.6} />
                            </span>

                                <p className="bookings-empty-message">
                                    {openIssues
                                        ? 'No bookings with open issues in this view.'
                                        : outcome !== 'ALL'
                                            ? 'No past sessions match this outcome.'
                                            : bookingEmptyMessages[filter]}
                                </p>
                            </div>
                        ) : (
                            <ul className="my-bookings-list">
                                {bookings.map((booking) => (
                                    <StudentBookingCard
                                        key={booking.id}
                                        booking={booking}
                                    />
                                ))}
                            </ul>
                        )
                    )}

                    {totalPages > 1 && (
                        <Pagination
                            page={page}
                            totalPages={totalPages}
                            onPageChange={setPage}
                            disabled={status !== 'success'}
                            label="Booking pages"
                        />

                    )}
                </div>
            </main>

            <Footer />
        </>
    )
}

export default MyBookingsPage
