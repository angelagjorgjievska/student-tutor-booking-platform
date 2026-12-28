import { useState } from 'react'
import { RefreshCw } from 'lucide-react'
import Pagination from '../../../shared/components/Pagination.jsx'
import useMySubjectRequests from '../hooks/useMySubjectRequests.js'

const REQUESTS_PER_PAGE = 3

const requestStatusLabels = {
    PENDING: 'Pending review',
    APPROVED: 'Approved',
    REJECTED: 'Not approved',
}

function TutorSubjectRequestsSection() {
    const [page, setPage] = useState(0)
    const { requests, status, error, reload } = useMySubjectRequests()

    const sortedRequests = [...requests].sort((first, second) => second.id - first.id)
    const totalPages = Math.ceil(sortedRequests.length / REQUESTS_PER_PAGE)
    const currentPage = Math.min(page, Math.max(0, totalPages - 1))
    const start = currentPage * REQUESTS_PER_PAGE
    const visibleRequests = sortedRequests.slice(start, start + REQUESTS_PER_PAGE)
    const [expandedRequestId, setExpandedRequestId] = useState(null)


    return (
        <section
            className="tutor-profile-panel tutor-subject-requests-panel"
            aria-labelledby="tutor-subject-requests-heading"
        >
            <div className="tutor-profile-section-heading">
                <h2 id="tutor-subject-requests-heading">Subject requests</h2>

                <button
                    type="button"
                    className="tutor-subject-action"
                    onClick={reload}
                    disabled={status === 'loading'}
                    aria-label="Refresh subject requests"
                    title="Refresh"
                >
                    <RefreshCw size={16} aria-hidden="true" />
                </button>
            </div>

            <p className="tutor-profile-section-description">
                Track your suggestions and read the administrator’s responses.
            </p>

            {status === 'loading' && <p role="status">Loading your requests…</p>}
            {status === 'error' && <p className="booking-dialog-error" role="alert">{error}</p>}

            {status === 'success' && (
                requests.length === 0 ? (
                    <p className="tutor-subject-help">No subject requests yet.</p>
                ) : (
                    <>
                        <ul className="tutor-subject-request-list">
                            {visibleRequests.map((request) => (
                                <li key={request.id} className="tutor-subject-request-card">
                                    <div className="tutor-subject-request-card-heading">
                                        <strong>{request.name}</strong>

                                        <span
                                            className="tutor-subject-request-status"
                                            data-status={request.status}
                                        >
                                            {requestStatusLabels[request.status] ?? request.status}
                                        </span>
                                    </div>

                                    {(request.proposalReason || request.adminMessage) && (
                                        <dl className="tutor-request-messages"
                                            data-expanded={expandedRequestId === request.id}>
                                            {request.proposalReason && (
                                                <div>
                                                    <dt>Your request</dt>
                                                    <dd data-long={request.proposalReason.length > 100}>
                                                        {request.proposalReason}
                                                    </dd>
                                                </div>
                                            )}

                                            {request.adminMessage && (
                                                <div>
                                                    <dt>Admin response</dt>
                                                    <dd data-long={request.adminMessage.length > 100}>
                                                        {request.adminMessage}
                                                    </dd>
                                                </div>
                                            )}
                                        </dl>
                                    )}
                                    {(
                                        (request.proposalReason?.length ?? 0) > 100 ||
                                        (request.adminMessage?.length ?? 0) > 100
                                    ) && (
                                        <button
                                            type="button"
                                            className="tutor-request-toggle"
                                            aria-expanded={expandedRequestId === request.id}
                                            onClick={() => setExpandedRequestId(
                                                expandedRequestId === request.id ? null : request.id
                                            )}
                                        >
                                            {expandedRequestId === request.id ? 'View less' : 'View more'}
                                        </button>
                                    )}
                                </li>
                            ))}
                        </ul>

                        <Pagination
                            page={currentPage}
                            totalPages={totalPages}
                            onPageChange={setPage}
                            label="Subject request pages"
                        />
                    </>
                )
            )}
        </section>
    )
}

export default TutorSubjectRequestsSection