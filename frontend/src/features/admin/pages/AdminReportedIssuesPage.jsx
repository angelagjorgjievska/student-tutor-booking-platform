import { useEffect, useState } from 'react'
import { Navigate } from 'react-router-dom'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import AdminSidebar from '../../../shared/layout/AdminSidebar.jsx'
import Pagination from '../../../shared/components/Pagination.jsx'
import { getReportedIssues } from '../../issues/api/adminBookingIssueApi.js'
import AdminReportedIssueCard from '../../issues/components/AdminReportedIssueCard.jsx'
import AdminIssueDetailsDialog from '../../issues/components/AdminIssueDetailsDialog.jsx'
import '../../dashboard/pages/StudentDashboardPage.css'
import '../../bookings/pages/MyBookingsPage.css'
import './AdminSubjectRequestsPage.css'
import './AdminReportedIssuesPage.css'

const PAGE_SIZE = 10

const issueFilters = [
    { value: 'OPEN', label: 'Open' },
    { value: 'RESOLVED', label: 'Resolved' },
]

function AdminReportedIssuesPage() {
    const [issuesPage, setIssuesPage] = useState(null)
    const [status, setStatus] = useState('loading')
    const [error, setError] = useState('')
    const [reloadKey, setReloadKey] = useState(0)
    const [isSessionExpired, setIsSessionExpired] = useState(false)
    const [selectedIssueId, setSelectedIssueId] = useState(null)

    const [query, setQuery] = useState({
        issueStatus: 'OPEN',
        page: 0,
    })

    const issues = issuesPage?.content ?? []
    const totalPages = issuesPage?.totalPages ?? 0
    const totalElements = issuesPage?.totalElements ?? 0
    const isLoading = status === 'loading'

    useEffect(() => {
        const controller = new AbortController()

        async function loadIssues() {
            setStatus('loading')
            setError('')

            try {
                const data = await getReportedIssues({
                    ...query,
                    size: PAGE_SIZE,
                    signal: controller.signal,
                })

                if (controller.signal.aborted) return

                setIssuesPage(data)
                setStatus('success')
            } catch (error) {
                if (controller.signal.aborted) return

                if (error.status === 401) {
                    setIsSessionExpired(true)
                    return
                }

                setError(
                    error.message || 'Unable to load reported issues.'
                )
                setStatus('error')
            }
        }

        loadIssues()

        return () => controller.abort()
    }, [query, reloadKey])


    function handleFilterChange(issueStatus) {
        if (issueStatus === query.issueStatus) return

        setQuery({
            issueStatus,
            page: 0,
        })
    }

    function handlePageChange(page) {
        if (isLoading) return

        setQuery((previous) => ({
            ...previous,
            page,
        }))
    }

    function reloadIssues() {
        setReloadKey((previous) => previous + 1)
    }

    if (isSessionExpired) {
        return (
            <Navigate
                to="/login"
                replace
                state={{ from: '/admin/reported-issues' }}
            />
        )
    }

    function handleIssueResolved() {
        setSelectedIssueId(null)

        setQuery((previous) => ({
            ...previous,
            page: 0,
        }))
    }

    return (
        <>
            <Header />

            <main className="page-shell student-dashboard-page">
                <AdminSidebar />

                <div className="student-dashboard-content">
                    <div className="admin-subject-page-heading">
                        <div className="student-dashboard-heading">
                            <h1>Reported issues</h1>
                            <p>Review student reports and track their resolutions.</p>
                        </div>
                    </div>

                    <section className="admin-issue-queue" aria-label="Reported issues queue">
                        <header className="admin-issue-queue-header">
                            <div className="admin-issues-filters" role="group" aria-label="Filter reported issues">
                                {issueFilters.map((filter) => (
                                    <button
                                        key={filter.value}
                                        type="button"
                                        className="admin-issues-filter"
                                        aria-pressed={query.issueStatus === filter.value}
                                        onClick={() => handleFilterChange(filter.value)}
                                    >
                                        {filter.label}
                                    </button>
                                ))}
                            </div>

                            {status === 'success' && (
                                <p className="admin-issue-tab-count" role="status">
                                    <strong>{totalElements}</strong>{' '}
                                    {query.issueStatus === 'OPEN' ? 'open' : 'resolved'}{' '}
                                    {totalElements === 1 ? 'issue' : 'issues'}
                                </p>
                            )}
                        </header>

                        {status === 'loading' && (
                            <p role="status">Loading reported issues...</p>
                        )}

                        {status === 'error' && (
                            <div className="admin-subject-card">
                                <p role="alert">{error}</p>

                                <button
                                    type="button"
                                    className="admin-subject-button"
                                    onClick={reloadIssues}
                                >
                                    Try again
                                </button>
                            </div>
                        )}

                        {status === 'success' && (
                            <>
                                {issues.length === 0 ? (
                                    <div className="admin-subject-card">
                                        <h2>
                                            {query.issueStatus === 'OPEN'
                                                ? 'No open issues'
                                                : 'No resolved issues yet'}
                                        </h2>

                                        <p>
                                            {query.issueStatus === 'OPEN'
                                                ? 'There are no reported issues waiting for review.'
                                                : 'Resolved reports will appear here.'}
                                        </p>
                                    </div>
                                ) : (
                                    <div className="admin-issues-list">
                                        {issues.map((issue) => (
                                            <AdminReportedIssueCard
                                                key={issue.id}
                                                issue={issue}
                                                issueStatus={query.issueStatus}
                                                onView={setSelectedIssueId}
                                            />
                                        ))}
                                    </div>
                                )}

                                {totalPages > 0 && (
                                    <Pagination
                                        page={issuesPage.page}
                                        totalPages={totalPages}
                                        onPageChange={handlePageChange}
                                        disabled={isLoading}
                                        label="Reported issue pages"
                                    />
                                )}
                            </>
                        )}
                    </section>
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

export default AdminReportedIssuesPage