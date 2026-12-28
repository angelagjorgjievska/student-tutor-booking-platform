import { useEffect, useState } from 'react'
import { Link, Navigate } from 'react-router-dom'
import { GraduationCap, Users, BookOpen, Flag } from 'lucide-react'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import AdminSidebar from '../../../shared/layout/AdminSidebar.jsx'
import AdminIssueDetailsDialog from '../../issues/components/AdminIssueDetailsDialog.jsx'
import { getAdminDashboardStats } from '../api/adminDashboardApi.js'
import { getPendingSubjectRequests } from '../../subjects/api/subjectApi.js'
import { getReportedIssues } from '../../issues/api/adminBookingIssueApi.js'
import { bookingIssueTypeLabels } from '../../bookings/utils/bookingStatus.js'
import { formatNumber } from '../../../shared/utils/formatters.js'
import { getSession } from '../../../shared/utils/session.js'
import '../../dashboard/pages/StudentDashboardPage.css'
import './AdminSubjectRequestsPage.css'
import './AdminDashboardPage.css'
import DashboardStats from '../../dashboard/components/DashboardStats.jsx'

const statisticCards = [
    {
        key: 'studentCount',
        label: 'Students',
        icon: GraduationCap,
    },
    {
        key: 'tutorCount',
        label: 'Tutors',
        icon: Users,
    },
    {
        key: 'pendingSubjectCount',
        label: 'Pending subject requests',
        icon: BookOpen,
    },
    {
        key: 'openIssueCount',
        label: 'Open reported issues',
        icon: Flag,
    },
]

function AdminDashboardPage() {
    const name = getSession()?.user?.name ?? 'Administrator'

    const [stats, setStats] = useState(null)
    const [subjectRequests, setSubjectRequests] = useState([])
    const [issues, setIssues] = useState([])

    const [status, setStatus] = useState('loading')
    const [error, setError] = useState('')
    const [reloadKey, setReloadKey] = useState(0)
    const [isSessionExpired, setIsSessionExpired] = useState(false)

    const [selectedIssueId, setSelectedIssueId] = useState(null)

    useEffect(() => {
        const controller = new AbortController()

        async function loadDashboard() {
            setStatus('loading')
            setError('')

            try {
                const [statsData, requestsData, issuesData] =
                    await Promise.all([
                        getAdminDashboardStats(controller.signal),
                        getPendingSubjectRequests(controller.signal),
                        getReportedIssues({
                            issueStatus: 'OPEN',
                            page: 0,
                            size: 3,
                            signal: controller.signal,
                        }),
                    ])

                if (controller.signal.aborted) return

                setStats(statsData)

                setSubjectRequests(
                    [...requestsData]
                        .sort((first, second) => second.id - first.id)
                        .slice(0, 3)
                )

                setIssues(issuesData.content)
                setStatus('success')
            } catch (error) {
                if (controller.signal.aborted) return

                if (error.status === 401) {
                    setIsSessionExpired(true)
                    return
                }

                setError(
                    error.message || 'Unable to load the dashboard.'
                )
                setStatus('error')
            }
        }

        loadDashboard()

        return () => controller.abort()
    }, [reloadKey])

    function reloadDashboard() {
        setReloadKey((previous) => previous + 1)
    }

    function handleIssueResolved() {
        setSelectedIssueId(null)
        reloadDashboard()
    }

    if (isSessionExpired) {
        return (
            <Navigate
                to="/login"
                replace
                state={{ from: '/admin/dashboard' }}
            />
        )
    }

    return (
        <>
            <Header />

            <main className="page-shell student-dashboard-page admin-dashboard-page">
                <AdminSidebar />

                <div className="student-dashboard-content">
                    <div className="admin-subject-page-heading">
                        <div className="student-dashboard-heading">
                            <h1>Welcome back, {name}</h1>
                            <p>
                                Your platform overview and requests that need attention.
                            </p>
                        </div>

                    </div>

                    {status === 'loading' && (
                        <p role="status">Loading dashboard...</p>
                    )}

                    {status === 'error' && (
                        <div className="admin-subject-card">
                            <p role="alert">{error}</p>

                            <button
                                type="button"
                                className="admin-subject-button"
                                onClick={reloadDashboard}
                            >
                                Try again
                            </button>
                        </div>
                    )}

                    {status === 'success' && stats && (
                        <>
                            <DashboardStats
                                label="Platform statistics"
                                items={statisticCards.map((card) => ({
                                    ...card,
                                    value: formatNumber(stats[card.key]),
                                    highlight: card.key === 'openIssueCount' && stats.openIssueCount > 0,
                                }))}
                            />

                            <div className="admin-dashboard-panels">
                                <section
                                    className="admin-dashboard-panel"
                                    aria-labelledby="dashboard-pending-requests"
                                >
                                    <div className="admin-dashboard-panel-heading">
                                        <h2 id="dashboard-pending-requests">
                                            <BookOpen size={18} aria-hidden="true" />
                                            <span>Pending subject requests</span>
                                            <span className="admin-dashboard-panel-count">
                                                {formatNumber(stats.pendingSubjectCount)}
                                            </span>
                                        </h2>

                                        <Link
                                            to="/admin/subject-requests"
                                            aria-label="View all subject requests"
                                        >
                                            View all
                                        </Link>
                                    </div>

                                    {subjectRequests.length === 0 ? (
                                        <p className="admin-dashboard-empty">
                                            No subject requests waiting for review.
                                        </p>
                                    ) : (
                                        <ul className="admin-dashboard-list">
                                            {subjectRequests.map((subject) => (
                                                <li key={subject.id} className="admin-dashboard-row">
                                                    <h3>{subject.name}</h3>
                                                    <p>
                                                        {subject.proposedByEmail
                                                            ? `Requested by ${subject.proposedByEmail}`
                                                            : 'Tutor request'}
                                                    </p>
                                                </li>
                                            ))}
                                        </ul>
                                    )}
                                </section>

                                <section
                                    className="admin-dashboard-panel admin-dashboard-panel--issues"
                                    aria-labelledby="dashboard-open-issues"
                                >
                                    <div className="admin-dashboard-panel-heading">
                                        <h2 id="dashboard-open-issues">
                                            <Flag size={18} aria-hidden="true" />
                                            <span>Issues requiring attention</span>
                                            <span className="admin-dashboard-panel-count">
                                                {formatNumber(stats.openIssueCount)}
                                            </span>
                                        </h2>

                                        <Link
                                            to="/admin/reported-issues"
                                            aria-label="View all reported issues"
                                        >
                                            View all
                                        </Link>
                                    </div>

                                    {issues.length === 0 ? (
                                        <p className="admin-dashboard-empty">
                                            No open issues waiting for review.
                                        </p>
                                    ) : (
                                        <ul className="admin-dashboard-list">
                                            {issues.map((issue) => (
                                                <li key={issue.id} className="admin-dashboard-row">
                                                    <button
                                                        type="button"
                                                        className="admin-dashboard-issue-button"
                                                        onClick={() => setSelectedIssueId(issue.id)}
                                                    >
                                                        <span className="admin-dashboard-issue-copy">
                                                            <strong>
                                                                {bookingIssueTypeLabels[issue.issueType]
                                                                    || 'Reported problem'}
                                                                {issue.subjectName && ` · ${issue.subjectName}`}
                                                            </strong>
                                                            <span>
                                                                {issue.studentName} and {issue.tutorName}
                                                            </span>
                                                        </span>

                                                        {issue.reportedAt && (
                                                            <time dateTime={issue.reportedAt}>
                                                                {new Date(issue.reportedAt).toLocaleDateString(
                                                                    'en-GB',
                                                                    { day: 'numeric', month: 'short' }
                                                                )}
                                                            </time>
                                                        )}
                                                    </button>
                                                </li>
                                            ))}
                                        </ul>
                                    )}
                                </section>
                            </div>
                        </>
                    )}
                </div>
            </main>

            {selectedIssueId !== null && (
                <AdminIssueDetailsDialog
                    key={selectedIssueId}
                    issueId={selectedIssueId}
                    onClose={() => setSelectedIssueId(null)}
                    onResolved={handleIssueResolved}
                />
            )}

            <Footer />
        </>
    )
}

export default AdminDashboardPage
