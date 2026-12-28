import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import { getSession } from '../../../shared/utils/session.js'
import TutorSidebar from '../../../shared/layout/TutorSidebar.jsx'
import './StudentDashboardPage.css'
import { CalendarDays, CircleCheck, Star, Clock3, ClipboardCheck, Video,} from 'lucide-react'
import useMyBookings from '../../bookings/hooks/useMyBookings.js'
import useMyTutorProfile from '../../tutors/hooks/useMyTutorProfile.js'
import { useEffect, useState } from 'react'
import { getGoogleMeetConnectionStatus, startGoogleMeetConnection,} from '../../google-meet/api/googleMeetApi.js'
import { Link } from 'react-router-dom'
import RecordLessonOutcomeDialog from '../../bookings/components/RecordLessonOutcomeDialog.jsx'
import {getBookingStatusLabel, bookingIssueStatusLabels,} from '../../bookings/utils/bookingStatus.js'
import { formatLocalDate } from '../../availability/utils/availability.js'
import { formatInitials } from '../../../shared/utils/formatters.js'
import DashboardStats from '../components/DashboardStats.jsx'

function TutorDashboardPage() {
    const session = getSession()

    const token = session?.token
    const [googleConnection, setGoogleConnection] = useState(null)
    const showGoogleNotice = googleConnection?.connected === false
    const reconnectRequired = googleConnection?.reconnectRequired === true

    const googleActionLabel = reconnectRequired
        ? 'Reconnect Google account'
        : 'Connect Google account'
    const [isReconnecting, setIsReconnecting] = useState(false)
    const [reconnectError, setReconnectError] = useState('')

    async function handleReconnect() {
        if (!token || isReconnecting) return

        setReconnectError('')
        setIsReconnecting(true)

        try {
            const { authorizationUrl } = await startGoogleMeetConnection(token)
            window.location.assign(authorizationUrl)
        } catch (error) {
            setReconnectError(error.message || 'Unable to start Google account connection.')
            setIsReconnecting(false)
        }
    }

    useEffect(() => {
        if (!token) return

        const controller = new AbortController()

        async function loadGoogleConnectionStatus() {
            try {
                const status = await getGoogleMeetConnectionStatus(
                    token,
                    controller.signal
                )

                if (!controller.signal.aborted) {
                    setGoogleConnection(status)
                }
            } catch {
                if (!controller.signal.aborted) {
                    setGoogleConnection(null)
                }
            }
        }

        void loadGoogleConnectionStatus()

        return () => controller.abort()
    }, [token])

    const tutorName = session?.user?.name ?? 'Tutor'
    const { profile, status, error } = useMyTutorProfile()

    const upcoming = useMyBookings(0, 'UPCOMING')
    const completed = useMyBookings(0, 'COMPLETED')
    const past = useMyBookings(0, 'PAST')

    const isLoadingStats = upcoming.status === 'loading' || completed.status === 'loading'

    const statsError = upcoming.error ?? completed.error

    const ratingLabel =
        profile?.reviewCount > 0 && profile?.averageRating != null
            ? Number(profile.averageRating).toFixed(1)
            : '—'

    const awaiting = useMyBookings(0, 'PAST', 'AWAITING_UPDATE')
    const [outcomeBooking, setOutcomeBooking] = useState(null)
    const todayKey = formatLocalDate(new Date())
    const todayLessons = (upcoming.bookingsPage?.content ?? [])
        .filter((lesson) => lesson.startTime.slice(0, 10) === todayKey)
        .slice(0, 3)
    const hasNoTodayLessons = upcoming.status === 'success' && todayLessons.length === 0
    const awaitingCount = awaiting.bookingsPage?.totalElements ?? 0
    const awaitingLessons = (awaiting.bookingsPage?.content ?? []).slice(0, 3)
    const recentSessions = (past.bookingsPage?.content ?? []).slice(0, 3)

    function handleDashboardOutcomeSaved() {
        setOutcomeBooking(null)
        awaiting.reloadBookings()
        completed.reloadBookings()
        past.reloadBookings()
    }

    const nextOpenSlot = profile?.nextAvailableSlot
        ? new Date(profile.nextAvailableSlot)
        : null

    const nextOpenSlotDate = nextOpenSlot
        ? new Intl.DateTimeFormat('en-US', {
            weekday: 'short',
            month: 'short',
            day: 'numeric',
            year: 'numeric',
        }).format(nextOpenSlot)
        : ''

    const slotTimeFormatter = new Intl.DateTimeFormat('en-GB', {
        hour: '2-digit',
        minute: '2-digit',
        hour12: false,
    })

    const nextOpenSlotTime = nextOpenSlot
        ? `${slotTimeFormatter.format(nextOpenSlot)}–${
            slotTimeFormatter.format(
                new Date(nextOpenSlot.getTime() + 60 * 60 * 1000)
            )
        }`
        : ''

    return(
        <>
            <Header />

            <main className="page-shell student-dashboard-page">
                <TutorSidebar />

                <div className="student-dashboard-content">
                    <div className="student-dashboard-heading">
                        <h1>Welcome back, {tutorName}</h1>
                        <p>Manage your profile, availability, and lessons.</p>
                    </div>


                    {showGoogleNotice && (
                        <section
                            className="tutor-google-reconnect"
                            aria-labelledby="tutor-google-reconnect-title"
                        >
                            <div>
                                <h2 id="tutor-google-reconnect-title" >
                                    {googleActionLabel}
                                </h2>
                                <p>
                                    {reconnectRequired
                                        ? 'Reconnect your Google account to resume online bookings. Existing bookings keep their Meet links.'
                                        : 'Connect your Google account to add time slots and accept bookings.'}
                                </p>
                            </div>

                            <div>
                                <button
                                    type="button"
                                    disabled={isReconnecting}
                                    onClick={handleReconnect}
                                >
                                    {isReconnecting ? 'Opening Google…' : googleActionLabel}
                                </button>

                                {reconnectError && <p role="alert">{reconnectError}</p>}
                            </div>
                        </section>
                    )}

                    {status === 'loading' && (
                        <p role="status">Loading your profile...</p>
                    )}

                    {status === 'error' && (
                        <p role="alert">{error}</p>
                    )}

                    {status === 'success' && !profile && (
                        <p>Create your tutor profile to get started.</p>
                    )}

                    {status === 'success' && profile && (
                        <>
                            {isLoadingStats && (
                                <p role="status">Loading lesson statistics...</p>
                            )}

                            {statsError && (
                                <p role="alert">{statsError.message}</p>
                            )}

                            <DashboardStats
                                label="Tutor statistics"
                                isBusy={isLoadingStats || awaiting.status === 'loading'}
                                items={[
                                    {
                                        key: 'upcoming',
                                        icon: CalendarDays,
                                        label: 'Upcoming sessions',
                                        value: upcoming.status === 'success'
                                            ? upcoming.bookingsPage.totalElements
                                            : '—',
                                    },
                                    {
                                        key: 'completed',
                                        icon: CircleCheck,
                                        label: 'Completed sessions',
                                        value: completed.status === 'success'
                                            ? completed.bookingsPage.totalElements
                                            : '—',
                                    },
                                    {
                                        key: 'rating',
                                        icon: Star,
                                        label: 'Student rating',
                                        value: ratingLabel,
                                        suffix: ratingLabel !== '—' ? '/ 5' : undefined,

                                    },
                                    {
                                        key: 'awaiting-outcome',
                                        icon: ClipboardCheck,
                                        label: 'Awaiting outcome',
                                        value: awaiting.status === 'success' ? awaitingCount : '—',
                                        highlight: awaiting.status === 'success' && awaitingCount > 0,
                                    },
                                ]}
                            />

                            <div
                                className="tutor-dashboard-main-grid"
                                data-empty-sessions={hasNoTodayLessons}
                            >
                                <section aria-labelledby="tutor-today-heading">
                                    <div className="tutor-dashboard-section-heading">
                                        <h2 id="tutor-today-heading">
                                            Today’s sessions
                                        </h2>
                                    </div>

                                    {upcoming.status === 'loading' && (
                                        <p role="status">Loading today’s sessions...</p>
                                    )}

                                    {upcoming.status === 'error' && (
                                        <p role="alert">{upcoming.error?.message}</p>
                                    )}

                                    {upcoming.status === 'success' && (
                                        todayLessons.length === 0 ? (
                                            <div className="tutor-dashboard-session-card tutor-dashboard-empty">
                                                <p>No lessons scheduled for today.</p>

                                                <Link
                                                    to="/tutor/availability"
                                                    className="tutor-dashboard-action"
                                                >
                                                    Manage availability
                                                </Link>
                                            </div>
                                        ) : (
                                            <ul className="tutor-dashboard-session-list">
                                                {todayLessons.map((lesson) => {
                                                    const canJoin =
                                                        lesson.meetLink &&
                                                        new Date(lesson.endTime) > new Date()

                                                    return (
                                                        <li
                                                            key={lesson.id}
                                                            className="tutor-dashboard-session-card tutor-dashboard-today-card"
                                                        >
                                                            <div className="tutor-dashboard-today-student">
                                                                <span className="tutor-dashboard-today-avatar" aria-hidden="true">
                                                                    {formatInitials(lesson.studentName)}
                                                                </span>
                                                                <div className="tutor-dashboard-today-identity">
                                                                    <h3>{lesson.studentName}</h3>
                                                                    <p className="tutor-dashboard-session-subject">
                                                                        {lesson.subjectName}
                                                                        {lesson.topic?.trim() && ` · ${lesson.topic.trim()}`}
                                                                    </p>
                                                                </div>
                                                            </div>

                                                            <div className="tutor-dashboard-today-footer">
                                                                <div className="tutor-dashboard-today-meta">
                                                                    <p className="tutor-dashboard-session-time">
                                                                        <Clock3 size={16} aria-hidden="true" />

                                                                        <span>
                                                                            <time dateTime={lesson.startTime}>
                                                                                {lesson.startTime.slice(11, 16)}
                                                                            </time>
                                                                            {'–'}
                                                                            <time dateTime={lesson.endTime}>
                                                                                {lesson.endTime.slice(11, 16)}
                                                                            </time>
                                                                        </span>
                                                                    </p>

                                                                    <span
                                                                        className="tutor-dashboard-today-status"
                                                                        data-status={lesson.status}
                                                                    >
                                                                        {getBookingStatusLabel(lesson)}
                                                                    </span>
                                                                </div>

                                                                <div className="tutor-dashboard-session-actions">
                                                                    <Link
                                                                        to={`/tutor/bookings/${lesson.id}`}
                                                                        className="tutor-dashboard-action"
                                                                    >
                                                                        View details
                                                                    </Link>

                                                                    {canJoin && (
                                                                        <a
                                                                            href={lesson.meetLink}
                                                                            target="_blank"
                                                                            rel="noopener noreferrer"
                                                                            className="tutor-dashboard-action tutor-dashboard-action--primary"
                                                                        >
                                                                            <Video size={16} aria-hidden="true" />
                                                                            Join session
                                                                        </a>
                                                                    )}
                                                                </div>
                                                            </div>
                                                        </li>
                                                    )
                                                })}
                                            </ul>
                                        )
                                    )}
                                </section>


                                <div className="tutor-dashboard-side-panels">
                                    <aside
                                        className="tutor-dashboard-outcome-panel"
                                        aria-label="Lesson outcomes"
                                    >
                                        <p className="tutor-dashboard-eyebrow">
                                            After your lessons
                                        </p>

                                        <ClipboardCheck size={24} aria-hidden="true" />

                                        {awaiting.status === 'loading' ? (
                                            <p role="status">Loading lesson outcomes...</p>
                                        ) : awaiting.status === 'error' ? (
                                            <>
                                                <p role="alert">{awaiting.error?.message}</p>

                                                <button
                                                    type="button"
                                                    className="tutor-dashboard-action"
                                                    onClick={awaiting.reloadBookings}
                                                >
                                                    Try again
                                                </button>
                                            </>
                                        ) : awaitingCount === 0 ? (
                                            <>
                                                <h2>You’re all caught up</h2>

                                                <p>
                                                    Once a lesson ends, you can record its outcome
                                                    here or from the booking details.
                                                </p>
                                            </>
                                        ) : (
                                            <>
                                                <h2>
                                                    {awaitingCount === 1
                                                        ? '1 session needs an outcome'
                                                        : `${awaitingCount} sessions need an outcome`}
                                                </h2>

                                                <p>Choose a lesson to record what happened.</p>

                                                <ul className="tutor-dashboard-outcome-list">
                                                    {awaitingLessons.map((lesson) => {
                                                        const dateLabel = new Intl.DateTimeFormat(
                                                            'en-US',
                                                            {
                                                                weekday: 'short',
                                                                month: 'short',
                                                                day: 'numeric',
                                                                year: 'numeric',
                                                            }
                                                        ).format(new Date(lesson.startTime))

                                                        const startTime = lesson.startTime.slice(11, 16)
                                                        const endTime = lesson.endTime.slice(11, 16)

                                                        return (
                                                            <li
                                                                key={lesson.id}
                                                                className="tutor-dashboard-outcome-item"
                                                            >
                                                                <h3>{lesson.studentName}</h3>

                                                                <p className="tutor-dashboard-outcome-subject">
                                                                    {lesson.subjectName}
                                                                </p>

                                                                <p className="tutor-dashboard-outcome-time">
                                                                    <time dateTime={lesson.startTime}>
                                                                        {dateLabel}
                                                                        <br />
                                                                        {startTime}–{endTime}
                                                                    </time>
                                                                </p>

                                                                <button
                                                                    type="button"
                                                                    className="tutor-dashboard-action"
                                                                    onClick={() => setOutcomeBooking(lesson)}
                                                                    aria-label={
                                                                        `Record outcome for ${lesson.studentName}, ` +
                                                                        `${lesson.subjectName}, ${dateLabel}, ${startTime}`
                                                                    }
                                                                >
                                                                    Record outcome
                                                                </button>
                                                            </li>
                                                        )
                                                    })}
                                                </ul>

                                                {awaitingCount > awaitingLessons.length && (
                                                    <Link
                                                        to="/tutor/bookings?filter=PAST&outcome=AWAITING_UPDATE"
                                                        className="tutor-dashboard-outcome-view-all"
                                                    >
                                                        View all {awaitingCount} sessions
                                                    </Link>
                                                )}
                                            </>
                                        )}
                                    </aside>

                                    <section
                                        className="tutor-dashboard-open-slot"
                                        aria-labelledby="tutor-next-open-slot-heading"
                                    >
                                        <div className="tutor-dashboard-open-slot-info">
                                            <h2
                                                id="tutor-next-open-slot-heading"
                                                className="tutor-dashboard-eyebrow"
                                            >
                                                Your next open slot
                                            </h2>

                                            {nextOpenSlot ? (
                                                <div className="tutor-dashboard-open-slot-details">
                                                    <p className="tutor-dashboard-open-slot-date">
                                                        {nextOpenSlotDate}
                                                    </p>

                                                    <p className="tutor-dashboard-open-slot-description">
                                                        {nextOpenSlotTime}
                                                    </p>
                                                </div>
                                            ) : (
                                                <p className="tutor-dashboard-open-slot-description">
                                                    No available slots. Add a time for students to book.
                                                </p>
                                            )}
                                        </div>

                                        <Link
                                            to="/tutor/availability"
                                            className="tutor-dashboard-action"
                                        >
                                            View calendar
                                        </Link>
                                    </section>
                                </div>



                            </div>



                            <section
                                className="tutor-dashboard-recent"
                                aria-labelledby="tutor-recent-heading"
                                aria-busy={past.status === 'loading'}
                            >
                                <div className="tutor-dashboard-section-heading">
                                    <h2 id="tutor-recent-heading">
                                        Recent sessions
                                    </h2>

                                    <Link to="/tutor/bookings?filter=PAST">
                                        View all bookings
                                    </Link>
                                </div>

                                {past.status === 'loading' && (
                                    <p role="status">Loading recent sessions...</p>
                                )}

                                {past.status === 'error' && (
                                    <p role="alert">{past.error?.message}</p>
                                )}

                                {past.status === 'success' && (
                                    recentSessions.length === 0 ? (
                                        <p className="tutor-dashboard-recent-empty">
                                            Your past lessons will appear here.
                                        </p>
                                    ) : (
                                        <ul className="tutor-dashboard-recent-list">
                                            {recentSessions.map((lesson) => {
                                                const dateLabel = new Intl.DateTimeFormat(
                                                    'en-US',
                                                    {
                                                        weekday: 'short',
                                                        month: 'short',
                                                        day: 'numeric',
                                                        year: 'numeric',
                                                    }
                                                ).format(new Date(lesson.startTime))

                                                return (
                                                    <li
                                                        key={lesson.id}
                                                        className="tutor-dashboard-recent-row"
                                                    >
                                                        <div className="tutor-dashboard-recent-info">
                                                            <h3>{lesson.studentName}</h3>

                                                            <p className="tutor-dashboard-session-subject">
                                                                {lesson.subjectName}
                                                            </p>
                                                        </div>

                                                        <div className="tutor-dashboard-recent-actions">
                                                            <time dateTime={lesson.startTime}>
                                                                {dateLabel}
                                                            </time>

                                                            <span
                                                                className="tutor-dashboard-recent-status"
                                                                data-status={lesson.status}
                                                                data-awaiting-update={
                                                                    lesson.awaitingTutorUpdate === true
                                                                }
                                                            >
                                                                {getBookingStatusLabel(lesson)}
                                                            </span>

                                                            {bookingIssueStatusLabels[lesson.issueStatus] && (
                                                                <span
                                                                    className="tutor-dashboard-recent-issue"
                                                                    data-issue-status={lesson.issueStatus}
                                                                >
                                                                    {bookingIssueStatusLabels[lesson.issueStatus]}
                                                                </span>
                                                            )}

                                                            <Link
                                                                to={`/tutor/bookings/${lesson.id}`}
                                                                className="tutor-dashboard-action"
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
                            </section>
                        </>
                    )}
                </div>
            </main>

            {outcomeBooking && (
                <RecordLessonOutcomeDialog
                    key={outcomeBooking.id}
                    booking={outcomeBooking}
                    onClose={() => setOutcomeBooking(null)}
                    onSaved={handleDashboardOutcomeSaved}
                />
            )}

            <Footer />
        </>
    )
}

export default TutorDashboardPage
