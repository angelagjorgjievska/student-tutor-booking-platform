import { Link, Navigate, useSearchParams } from 'react-router-dom'
import { CalendarDays, Clock, Video } from 'lucide-react'
import { formatInitials } from '../../../shared/utils/formatters.js'
import BookingFilters from '../components/BookingFilters.jsx'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import TutorSidebar from '../../../shared/layout/TutorSidebar.jsx'
import Pagination from '../../../shared/components/Pagination.jsx'
import useMyBookings from '../hooks/useMyBookings.js'
import { getBookingStatusLabel, bookingIssueStatusLabels } from '../utils/bookingStatus.js'
import './MyBookingsPage.css'
import '../components/StudentBookingCard.css'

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
    { value: 'AWAITING_UPDATE', label: 'Awaiting update' },
]

const bookingEmptyMessages = {
    ALL: 'You have no bookings yet.',
    UPCOMING: 'You have no upcoming lessons.',
    PAST: 'You have no past lessons.',
    CANCELLED: 'You have no cancelled bookings.',
}

const outcomeEmptyMessages = {
    ALL: 'You have no past lessons.',
    COMPLETED: 'You have no completed lessons yet.',
    NOT_HELD: 'You have no lessons marked as not held.',
    AWAITING_UPDATE: 'No lessons are awaiting your update.',
}

function TutorBookingsPage() {
    const [searchParams, setSearchParams] = useSearchParams()

    const requestedFilter = searchParams.get('filter') ?? 'ALL'

    const filter = bookingFilters.some(
        (option) => option.value === requestedFilter
    )
        ? requestedFilter
        : 'ALL'

    const requestedOutcome = searchParams.get('outcome') ?? 'ALL'

    const outcome =
        filter === 'PAST' &&
        outcomeFilters.some((option) => option.value === requestedOutcome)
            ? requestedOutcome
            : 'ALL'

    const sortOrder = searchParams.get('sortOrder') === 'OLDEST' ? 'OLDEST' : 'NEWEST'
    const openIssues = searchParams.get('openIssues') === 'true'

    const requestedPage = Number(searchParams.get('page') ?? '0')

    const page = Number.isSafeInteger(requestedPage) && requestedPage >= 0
            ? requestedPage
            : 0

    const { bookingsPage, status, error } = useMyBookings(page, filter, outcome, openIssues, filter === 'UPCOMING' ? undefined : sortOrder)

    const bookings = bookingsPage?.content ?? []
    const totalPages = bookingsPage?.totalPages ?? 0

    const emptyMessage = openIssues
        ? 'No open issues match your selected filters.'
        : filter === 'PAST'
            ? outcomeEmptyMessages[outcome]
            : bookingEmptyMessages[filter]

    function updateBookingSearch(changes) {
        setSearchParams({
            filter,
            outcome,
            openIssues: String(openIssues),
            sortOrder,
            page: String(page),
            ...changes,
        })
    }

    function handleFilterChange(nextFilter) {
        if (nextFilter === filter) return

        updateBookingSearch({
            filter: nextFilter,
            outcome: 'ALL',
            page: '0',
        })
    }

    function handleOutcomeChange(nextOutcome) {
        if (filter !== 'PAST' || nextOutcome === outcome) return

        updateBookingSearch({
            outcome: nextOutcome,
            page: '0',
        })
    }

    function handleToggleOpenIssues() {
        updateBookingSearch({
            openIssues: String(!openIssues),
            page: '0',
        })
    }

    function handleSortChange(nextSortOrder) {
        updateBookingSearch({ sortOrder: nextSortOrder, page: '0' })
    }

    if (error?.status === 401) {
        return (
            <Navigate
                to="/login"
                replace
                state={{ from: '/tutor/bookings' }}
            />
        )
    }

    return (
        <>
            <Header />

            <main className="page-shell my-bookings-page">
                <TutorSidebar />

                <div className="my-bookings-content">
                    <h1>Bookings</h1>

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
                        outcomeLabel="Filter past lessons by outcome"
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
                                <span
                                    className="bookings-empty-icon"
                                    aria-hidden="true"
                                >
                                    <CalendarDays size={26} />
                                </span>

                                <p className="bookings-empty-message">
                                    {emptyMessage}
                                </p>
                            </div>
                        ) : (
                            <ul className="my-bookings-list">
                                {bookings.map((booking) => {
                                    const dateLabel = new Intl.DateTimeFormat(
                                        'en-US',
                                        {
                                            weekday: 'short',
                                            month: 'short',
                                            day: 'numeric',
                                            year: 'numeric',
                                        }
                                    ).format(new Date(booking.startTime))

                                    const startTime = booking.startTime.slice(11, 16)
                                    const endTime = booking.endTime.slice(11, 16)

                                    const isUpcoming =
                                        booking.status === 'BOOKED' &&
                                        new Date(booking.endTime) > new Date()

                                    return (
                                        <li
                                            key={booking.id}
                                            className="student-booking-card"
                                        >
                                            <div
                                                className="student-booking-avatar"
                                                data-role="STUDENT"
                                                aria-hidden="true"
                                            >
                                                {formatInitials(booking.studentName)}
                                            </div>

                                            <div className="student-booking-info">
                                                <h2>{booking.studentName}</h2>

                                                <div className="student-booking-time">
                                                    <span className="student-booking-subject">{booking.subjectName}</span>
                                                    <span className="student-booking-separator" aria-hidden="true">•</span>
                                                    <p>
                                                        <CalendarDays
                                                            size={16}
                                                            aria-hidden="true"
                                                        />

                                                        <time dateTime={booking.startTime}>
                                                            {dateLabel}
                                                        </time>
                                                    </p>

                                                    <p>
                                                        <Clock
                                                            size={16}
                                                            aria-hidden="true"
                                                        />
                                                        <span>
                                                            {startTime}–{endTime}
                                                        </span>
                                                    </p>

                                                    <span
                                                        className="student-booking-status"
                                                        data-status={booking.status}
                                                    >
                                                        {getBookingStatusLabel(booking)}
                                                    </span>

                                                    {bookingIssueStatusLabels[booking.issueStatus] && (
                                                        <span
                                                            className="tutor-booking-issue-badge"
                                                            data-issue-status={booking.issueStatus}
                                                        >
                                                            {bookingIssueStatusLabels[booking.issueStatus]}
                                                        </span>
                                                    )}
                                                </div>
                                            </div>

                                            <div className="student-booking-actions">
                                                {isUpcoming && booking.meetLink && (
                                                    <a
                                                        href={booking.meetLink}
                                                        target="_blank"
                                                        rel="noopener noreferrer"
                                                        className="student-booking-details student-booking-join"
                                                    >
                                                        <Video size={16} aria-hidden="true" />
                                                        Join
                                                    </a>
                                                )}

                                                <Link
                                                    to={`/tutor/bookings/${booking.id}`}
                                                    state={{ bookingsReturnTo: `/tutor/bookings?${searchParams.toString()}` }}
                                                    className="student-booking-details"
                                                >
                                                    View details
                                                </Link>
                                            </div>
                                        </li>
                                    )
                                })}
                            </ul>
                        )
                    )}

                    {totalPages > 1 && (
                        <Pagination
                            page={page}
                            totalPages={totalPages}
                            onPageChange={(nextPage) =>
                                updateBookingSearch({ page: String(nextPage) })
                            }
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

export default TutorBookingsPage
