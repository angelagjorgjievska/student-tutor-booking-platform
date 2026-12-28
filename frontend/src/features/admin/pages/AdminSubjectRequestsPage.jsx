import { useEffect, useState } from 'react'
import { Navigate } from 'react-router-dom'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import AdminSidebar from '../../../shared/layout/AdminSidebar.jsx'
import BookingDialog from '../../../shared/components/BookingDialog.jsx'
import Pagination from '../../../shared/components/Pagination.jsx'
import {getSubjectRequests, approveSubjectRequest, rejectSubjectRequest,} from '../../subjects/api/subjectApi.js'
import '../../dashboard/pages/StudentDashboardPage.css'
import './AdminSubjectRequestsPage.css'
import {Search} from "lucide-react";

const PAGE_SIZE = 10

const REQUEST_FILTERS = [
    { value: 'PENDING', label: 'Pending' },
    { value: 'APPROVED', label: 'Approved' },
    { value: 'REJECTED', label: 'Rejected' },
    { value: 'ALL', label: 'All requests' },
]

const REQUEST_STATUS_LABELS = {
    PENDING: 'Pending review',
    APPROVED: 'Approved',
    REJECTED: 'Rejected',
}

function AdminSubjectRequestsPage() {
    const [requests, setRequests] = useState([])
    const [status, setStatus] = useState('loading')
    const [error, setError] = useState('')
    const [reloadKey, setReloadKey] = useState(0)
    const [page, setPage] = useState(0)
    const [searchInput, setSearchInput] = useState('')
    const [activeFilter, setActiveFilter] = useState('ALL')
    const [isSessionExpired, setIsSessionExpired] = useState(false)

    const [decision, setDecision] = useState(null)
    const [adminMessage, setAdminMessage] = useState('')
    const [isSubmitting, setIsSubmitting] = useState(false)
    const [decisionError, setDecisionError] = useState('')
    const [feedback, setFeedback] = useState('')
    const [detailsSubject, setDetailsSubject] = useState(null)

    const search = searchInput.trim().toLowerCase()

    const filteredRequests = requests.filter((subject) => {
        const matchesStatus =
            activeFilter === 'ALL' || subject.status === activeFilter

        const matchesSearch = [subject.name, subject.proposedByEmail]
            .some((value) => (value ?? '').toLowerCase().includes(search))

        return matchesStatus && matchesSearch
    })

    const requestCounts = { ALL: requests.length }

    for (const subject of requests) {
        requestCounts[subject.status] =
            (requestCounts[subject.status] ?? 0) + 1
    }

    const totalPages = Math.ceil(filteredRequests.length / PAGE_SIZE)

    const currentPage = Math.min(page, Math.max(0, totalPages - 1))

    const visibleRequests = filteredRequests.slice(currentPage * PAGE_SIZE, (currentPage + 1) * PAGE_SIZE)

    const isApproving = decision?.action === 'APPROVE'

    useEffect(() => {
        const controller = new AbortController()

        getSubjectRequests(controller.signal)
            .then((data) => {
                if (controller.signal.aborted) return

                setRequests(
                    [...data].sort((first, second) =>
                        second.id - first.id
                    )
                )
                setStatus('success')
            })
            .catch((error) => {
                if (controller.signal.aborted) return

                if (error.status === 401) {
                    setIsSessionExpired(true)
                    return
                }

                setError(error.message || 'Unable to load subject requests.')
                setStatus('error')
            })

        return () => controller.abort()
    }, [reloadKey])

    function reloadRequests() {
        setError('')
        setStatus('loading')
        setReloadKey((previous) => previous + 1)
    }

    function handleOpenDecision(subject, action) {
        if (isSubmitting) return

        setDecision({ subject, action })
        setAdminMessage('')
        setDecisionError('')
        setFeedback('')
    }

    function handleCloseDecision() {
        if (isSubmitting) return

        setDecision(null)
        setAdminMessage('')
        setDecisionError('')
    }

    async function handleSubmitDecision(event) {
        event.preventDefault()

        if (isSubmitting || !decision) return

        setDecisionError('')
        setIsSubmitting(true)

        try {
            const updatedSubject = isApproving
                ? await approveSubjectRequest(decision.subject.id, adminMessage)
                : await rejectSubjectRequest(decision.subject.id, adminMessage)

            setRequests((previous) =>
                previous.map((subject) =>
                    subject.id === updatedSubject.id
                        ? updatedSubject
                        : subject
                )
            )

            setFeedback(
                `${updatedSubject.name} has been ${
                    isApproving ? 'approved' : 'rejected'
                }.`
            )

            setDecision(null)
            setAdminMessage('')
        } catch (error) {
            if (error.status === 401) {
                setIsSessionExpired(true)
            } else if (error.status === 409) {
                setDecision(null)
                setFeedback('This request has already been reviewed. The list is being refreshed.')
                reloadRequests()
            } else {
                setDecisionError(error.message || 'Unable to review this request.')
            }
        } finally {
            setIsSubmitting(false)
        }
    }

    if (isSessionExpired) {
        return (
            <Navigate
                to="/login"
                replace
                state={{ from: '/admin/subject-requests' }}
            />
        )
    }

    return (
        <>
            <Header />

            <main className="page-shell student-dashboard-page">
                <AdminSidebar />

                <div className="student-dashboard-content">
                    <div className="admin-subject-page-heading">
                        <div className="student-dashboard-heading">
                            <h1>Subject requests</h1>
                            <p>
                                Review tutor requests and view previous decisions.
                            </p>
                        </div>
                        <div className="admin-subject-requests-summary">
                            <p className="admin-subject-requests-total" role="status">
                                <strong>{filteredRequests.length}</strong>
                                <span>
                                        {activeFilter === 'ALL' && !search
                                            ? 'total requests'
                                            : 'matching requests'}
                                    </span>
                            </p>
                        </div>
                    </div>

                    {feedback && (
                        <p
                            className="admin-subject-feedback"
                            role="status"
                        >
                            {feedback}
                        </p>
                    )}

                    {status === 'loading' && (
                        <p role="status">Loading subject requests...</p>
                    )}

                    {status === 'error' && (
                        <div className="admin-subject-card">
                            <p role="alert">{error}</p>

                            <button
                                type="button"
                                className="admin-subject-button"
                                onClick={reloadRequests}
                            >
                                Try again
                            </button>
                        </div>
                    )}

                    {status === 'success' && (
                        <>


                                <section className="admin-subject-requests-panel" aria-label="User directory">
                                    <div className="admin-subject-requests-controls">
                                        <div className="admin-subject-filters" role="group" aria-label="Filter subject requests">

                                            <form
                                                className="admin-subject-requests-search"
                                                role="search"
                                                aria-label="Search subject requests"
                                                onSubmit={(event) => event.preventDefault()}
                                            >
                                                <div className="admin-subject-requests-field">
                                                    <Search size={17} aria-hidden="true" />
                                                    <input
                                                        type="search"
                                                        aria-label="Search by subject or tutor email"
                                                        placeholder="Search subject or tutor email"
                                                        value={searchInput}
                                                        onChange={(event) => {
                                                            setSearchInput(event.target.value)
                                                            setPage(0)
                                                        }}
                                                        maxLength={100}
                                                    />
                                                </div>
                                            </form>
                                            {REQUEST_FILTERS.map((filter) => (
                                                <button
                                                    key={filter.value}
                                                    type="button"
                                                    className={`admin-subject-filter ${
                                                        activeFilter === filter.value
                                                            ? 'is-active'
                                                            : ''
                                                    }`}
                                                    aria-pressed={activeFilter === filter.value}
                                                    onClick={() => {
                                                        setActiveFilter(filter.value)
                                                        setPage(0)
                                                    }}
                                                >
                                                    {filter.label}

                                                    {filter.value === 'PENDING' && (
                                                        <span className="admin-subject-filter-count">
                                                            {requestCounts.PENDING ?? 0}
                                                        </span>
                                                    )}

                                                </button>
                                            ))}
                                        </div>
                                    </div>

                                    {filteredRequests.length === 0 ? (
                                        <p className="admin-subject-count" role="status">
                                            {search ? 'No matching requests.' : 'No requests in this category.'}
                                        </p>
                                    ) : (
                                        <div className="admin-request-table-wrap">
                                            <table className="admin-request-table" aria-label="Subject requests">
                                                <thead>
                                                <tr>
                                                    <th scope="col">Subject</th>
                                                    <th scope="col">Requested by</th>
                                                    <th scope="col">Status</th>
                                                    <th scope="col">Actions</th>
                                                </tr>
                                                </thead>

                                                <tbody>
                                                {visibleRequests.map((subject) => (
                                                    <tr key={subject.id}>
                                                        <th scope="row">
                                                            <button
                                                                type="button"
                                                                className="admin-request-name"
                                                                onClick={() => setDetailsSubject(subject)}
                                                            >
                                                                {subject.name}
                                                            </button>
                                                        </th>

                                                        <td>{subject.proposedByEmail || 'Unknown tutor'}</td>

                                                        <td>
                                                        <span className={`admin-subject-badge admin-subject-badge-${subject.status.toLowerCase()}`}>
                                                            {REQUEST_STATUS_LABELS[subject.status] || subject.status}
                                                        </span>
                                                        </td>

                                                        <td>
                                                            <div className="admin-request-actions">
                                                                {subject.status === 'PENDING' ? (
                                                                    <>
                                                                        <button
                                                                            type="button"
                                                                            className="admin-subject-button"
                                                                            disabled={isSubmitting}
                                                                            onClick={() => handleOpenDecision(subject, 'REJECT')}
                                                                        >
                                                                            Reject
                                                                        </button>
                                                                        <button
                                                                            type="button"
                                                                            className="admin-subject-button admin-subject-primary"
                                                                            disabled={isSubmitting}
                                                                            onClick={() => handleOpenDecision(subject, 'APPROVE')}
                                                                        >
                                                                            Approve
                                                                        </button>
                                                                        <button
                                                                            type="button"
                                                                            className="admin-subject-button admin-request-details"
                                                                            onClick={() => setDetailsSubject(subject)}
                                                                        >
                                                                            View details
                                                                        </button>
                                                                    </>
                                                                ) : (
                                                                    <button
                                                                        type="button"
                                                                        className="admin-subject-button admin-request-details"
                                                                        onClick={() => setDetailsSubject(subject)}
                                                                    >
                                                                        View details
                                                                    </button>
                                                                )}
                                                            </div>
                                                        </td>
                                                    </tr>
                                                ))}
                                                </tbody>
                                            </table>
                                        </div>
                                    )}
                                    </section>

                            {totalPages > 0 && (
                                <Pagination
                                    page={currentPage}
                                    totalPages={totalPages}
                                    onPageChange={setPage}
                                    disabled={isSubmitting}
                                    label="Subject request pages"
                                />
                            )}
                        </>
                    )}
                </div>
            </main>

            {detailsSubject && (
                <BookingDialog
                    title={detailsSubject.name}
                    onClose={() => setDetailsSubject(null)}
                >
                    <p className="booking-dialog-description">
                        Requested by {detailsSubject.proposedByEmail || 'Unknown tutor'}
                        {' · '}
                        {REQUEST_STATUS_LABELS[detailsSubject.status]}
                    </p>

                    <div className="admin-subject-reason">
                        <h3>Reason for request</h3>
                        <p>{detailsSubject.proposalReason || 'No reason provided.'}</p>
                    </div>

                    {detailsSubject.status !== 'PENDING' && (
                        <div className="admin-subject-decision">
                            <h3>Administrator’s decision</h3>
                            <p>{detailsSubject.adminMessage || 'No additional explanation provided.'}</p>

                            {detailsSubject.reviewedAt && (
                                <time dateTime={detailsSubject.reviewedAt}>
                                    Reviewed on{' '}
                                    {new Date(detailsSubject.reviewedAt).toLocaleDateString(
                                        'en-GB',
                                        { day: 'numeric', month: 'short', year: 'numeric' }
                                    )}
                                </time>
                            )}
                        </div>
                    )}
                </BookingDialog>
            )}

            {decision && (
                <BookingDialog
                    title={
                        isApproving
                            ? 'Approve subject?'
                            : 'Reject subject request?'
                    }
                    isBusy={isSubmitting}
                    onClose={handleCloseDecision}
                >
                    <form
                        className="admin-subject-review-form"
                        onSubmit={handleSubmitDecision}
                        aria-busy={isSubmitting}
                    >
                        <p className="booking-dialog-description">
                            {isApproving ? (
                                <>
                                    <strong>{decision.subject.name}</strong>
                                    {' '}will become available for tutors
                                    to add to their teaching subjects.
                                </>
                            ) : (
                                <>
                                    The request for{' '}
                                    <strong>{decision.subject.name}</strong>
                                    {' '}will be rejected.
                                </>
                            )}
                        </p>

                        <label className="admin-subject-message">
                            <span>Message to tutor (optional)</span>

                            <textarea
                                value={adminMessage}
                                onChange={(event) =>
                                    setAdminMessage(event.target.value)
                                }
                                placeholder="Explain your decision..."
                                maxLength={1000}
                                rows={4}
                                disabled={isSubmitting}
                            />
                        </label>

                        <p className="admin-subject-message-hint">
                            The tutor can view this message in their
                            subject request history.
                        </p>

                        {decisionError && (
                            <p
                                className="booking-dialog-error"
                                role="alert"
                            >
                                {decisionError}
                            </p>
                        )}

                        <div className="booking-dialog-actions">
                            <button
                                type="button"
                                className="booking-dialog-secondary"
                                disabled={isSubmitting}
                                onClick={handleCloseDecision}
                            >
                                Back
                            </button>

                            <button
                                type="submit"
                                className="booking-dialog-primary"
                                disabled={isSubmitting}
                            >
                                {isSubmitting
                                    ? 'Saving...'
                                    : isApproving
                                        ? 'Confirm approval'
                                        : 'Confirm rejection'}
                            </button>
                        </div>
                    </form>
                </BookingDialog>
            )}

            <Footer />
        </>
    )
}

export default AdminSubjectRequestsPage