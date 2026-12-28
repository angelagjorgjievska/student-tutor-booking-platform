import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import { getSession } from '../../../shared/utils/session.js'
import './StudentDashboardPage.css'
import StudentSidebar from '../../../shared/layout/StudentSidebar.jsx'
import useMyBookings from "../../bookings/hooks/useMyBookings.js";
import { Link } from 'react-router-dom'
import { Calendar, CircleCheck, CreditCard,BookOpen } from 'lucide-react'
import useStudentPayments from "../../payments/hooks/useStudentPayments.js";
import {formatCurrency} from "../../../shared/utils/formatters.js";
import useStudentSubjectsCount from '../../subjects/hooks/useStudentSubjectsCount.js'
import DashboardStats from '../components/DashboardStats.jsx'
import StudentBookingCard from '../../bookings/components/StudentBookingCard.jsx'


function StudentDashboardPage() {
    const { paymentsOverview, paymentsStatus, paymentsError, } = useStudentPayments()
    const { subjectsCount, subjectsStatus, subjectsError } = useStudentSubjectsCount()
    const session = getSession()
    const studentName = session?.user?.name ?? 'Student'
    const upcoming = useMyBookings(0, 'UPCOMING')
    const completed = useMyBookings(0, 'PAST', 'COMPLETED', false, 'NEWEST')

    const isLoadingStats = upcoming.status === 'loading' || completed.status === 'loading'

    const statsError = upcoming.error ?? completed.error

    const nextLesson = upcoming.bookingsPage?.content?.[0] ?? null

    const recentSessions = (completed.bookingsPage?.content ?? []).slice(0, 3)

    return(
        <>
            <Header />
            <main className="page-shell student-dashboard-page">
                <StudentSidebar />

                <div className="student-dashboard-content">
                    <div className="student-dashboard-heading">
                        <h1>Welcome back, {studentName}</h1>

                        <p>
                            Your lessons, tutors, and schedule — all in one place.
                        </p>
                    </div>
                    {isLoadingStats && (
                        <p role="status">Loading lesson statistics...</p>
                    )}

                    {statsError && (
                        <p role="alert">{statsError.message}</p>
                    )}

                    {upcoming.status === 'success' &&
                        completed.status === 'success' && (
                            <DashboardStats
                                label="Student statistics"
                                items={[
                                    {
                                        key: 'upcoming',
                                        icon: Calendar,
                                        label: 'Upcoming lessons',
                                        value: upcoming.bookingsPage.totalElements,
                                    },
                                    {
                                        key: 'completed',
                                        icon: CircleCheck,
                                        label: 'Completed sessions',
                                        value: completed.bookingsPage.totalElements,
                                    },
                                    {
                                        key: 'subjects',
                                        icon: BookOpen,
                                        label: 'Subjects',
                                        value: subjectsStatus === 'success' ? subjectsCount : '—',
                                        detail: subjectsStatus === 'loading'
                                            ? <span role="status">Loading subjects...</span>
                                            : subjectsStatus === 'error'
                                                ? <span role="alert">{subjectsError}</span>
                                                : null,
                                    },
                                    {
                                        key: 'spent',
                                        icon: CreditCard,
                                        label: 'Total spent',
                                        value: paymentsStatus === 'success' && paymentsOverview
                                            ? formatCurrency(paymentsOverview.totalSpent)
                                            : '—',
                                        detail: paymentsStatus === 'loading'
                                            ? <span role="status">Loading payments...</span>
                                            : paymentsStatus === 'error'
                                                ? <span role="alert">{paymentsError}</span>
                                                : null,
                                    },
                                ]}
                            />
                        )}
                    <section
                        className="student-next-lesson"
                        aria-labelledby="next-lesson-heading"
                    >
                        <h2 id="next-lesson-heading">Next session</h2>

                        {upcoming.status === 'loading' && (
                            <p role="status">Loading your next session...</p>
                        )}

                        {upcoming.status === 'error' && (
                            <p role="alert">{upcoming.error?.message}</p>
                        )}

                        {upcoming.status === 'success' && (
                            nextLesson ? (
                                <ul className="student-recent-sessions-list">
                                    <StudentBookingCard booking={nextLesson} />
                                </ul>
                            ) : (
                                <div className="student-next-lesson-empty">
                                    <p>You have no upcoming lessons.</p>

                                    <Link to="/find-tutors">
                                        Find a tutor
                                    </Link>
                                </div>
                            )
                        )}


                    </section>

                    <section
                        className="student-recent-sessions"
                        aria-labelledby="recent-sessions-heading"
                    >
                        <h2 id="recent-sessions-heading">Recent sessions</h2>

                        {completed.status === 'loading' && (
                            <p role="status">Loading your recent sessions...</p>
                        )}

                        {completed.status === 'error' && (
                            <p role="alert">{completed.error?.message}</p>
                        )}

                        {completed.status === 'success' && (
                            recentSessions.length > 0 ? (
                                <ul className="student-recent-sessions-list">
                                    {recentSessions.map((booking) => (
                                        <StudentBookingCard key={booking.id} booking={booking} />
                                    ))}
                                </ul>
                            ) : (
                                <p className="student-recent-sessions-empty">
                                    Your completed lessons will appear here.
                                </p>
                            )
                        )}
                    </section>

                </div>
            </main>

            <Footer />

        </>
    )
}

export default StudentDashboardPage
