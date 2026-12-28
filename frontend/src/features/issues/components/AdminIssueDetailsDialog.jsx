import { useEffect, useState } from 'react'
import { CalendarDays, ClipboardCheck, CreditCard, Info, Users } from 'lucide-react'
import { Navigate } from 'react-router-dom'
import BookingDialog from '../../../shared/components/BookingDialog.jsx'
import {getReportedIssue, resolveReportedIssue,} from '../api/adminBookingIssueApi.js'
import {bookingIssueTypeLabels, bookingStatusLabels, notHeldReasonLabels,} from '../../bookings/utils/bookingStatus.js'
import TutorIssueResponse from './TutorIssueResponse.jsx'
import { getBookingPayment } from '../../payments/api/paymentApi.js'
import { formatCurrency } from '../../../shared/utils/formatters.js'

function AdminIssueDetailsDialog({issueId, onClose, onResolved,}) {
    const [issue, setIssue] = useState(null)
    const [status, setStatus] = useState('loading')
    const [error, setError] = useState('')
    const [reloadKey, setReloadKey] = useState(0)

    const [resolution, setResolution] = useState('')
    const [isResolving, setIsResolving] = useState(false)
    const [resolutionError, setResolutionError] = useState('')
    const [isSessionExpired, setIsSessionExpired] = useState(false)

    const [correctedStatus, setCorrectedStatus] = useState('KEEP')
    const [notHeldReason, setNotHeldReason] = useState('')

    const [payment, setPayment] = useState(null)
    const [paymentStatus, setPaymentStatus] = useState('loading')
    const [paymentError, setPaymentError] = useState('')
    const [paymentReloadKey, setPaymentReloadKey] = useState(0)

    const bookingId = issue?.bookingId

    useEffect(() => {
        const controller = new AbortController()

        async function loadIssue() {
            setStatus('loading')
            setError('')

            try {
                const data = await getReportedIssue(issueId, controller.signal)

                if (controller.signal.aborted) return

                setIssue(data)
                setCorrectedStatus('KEEP')
                setNotHeldReason('')
                setStatus('success')
            } catch (error) {
                if (controller.signal.aborted) return

                if (error.status === 401) {
                    setIsSessionExpired(true)
                    return
                }

                setError(error.message || 'Unable to load this issue.')
                setStatus('error')
            }
        }

        loadIssue()

        return () => controller.abort()
    }, [issueId, reloadKey])

    useEffect(() => {
        if (!bookingId) return

        const controller = new AbortController()

        async function loadPayment() {
            setPaymentStatus('loading')
            setPaymentError('')
            setPayment(null)

            try {
                const data = await getBookingPayment(
                    bookingId,
                    controller.signal
                )

                if (controller.signal.aborted) return

                setPayment(data)
                setPaymentStatus('success')
            } catch (error) {
                if (controller.signal.aborted) return

                if (error.status === 401) {
                    setIsSessionExpired(true)
                    return
                }

                if (error.status === 404) {
                    setPaymentStatus('empty')
                    return
                }

                setPaymentError(error.message || 'Unable to load the payment.')
                setPaymentStatus('error')
            }
        }

        loadPayment()

        return () => controller.abort()
    }, [bookingId, paymentReloadKey])

    async function handleResolve(event) {
        event.preventDefault()

        if (isResolving || status !== 'success' || issue?.issueStatus !== 'OPEN') {
            return
        }

        setResolutionError('')

        if (!resolution.trim()) {
            setResolutionError('Please explain how this issue was resolved.')
            return
        }

        if (correctedStatus !== 'KEEP' && !issue.canCorrectOutcome) {
            setResolutionError('This report does not allow correction of the current lesson outcome.')
            return
        }

        if (correctedStatus === 'NOT_HELD' && !notHeldReason) {
            setResolutionError('Choose why the lesson was not held.')
            return
        }

        setIsResolving(true)

        try {
            const updatedIssue = await resolveReportedIssue(
                issue.id,
                resolution,
                {
                    correctedStatus:
                        correctedStatus === 'KEEP'
                            ? null
                            : correctedStatus,
                    notHeldReason,
                }
            )

            onResolved(updatedIssue)
        } catch (error) {
            if (error.status === 401) {
                setIsSessionExpired(true)
            } else {
                setResolutionError(error.message || 'Unable to resolve this issue.')

                if (error.status === 409) {
                    setReloadKey((previous) => previous + 1)
                }
            }
        } finally {
            setIsResolving(false)
        }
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

    return (
        <BookingDialog
            title={`Issue #${issueId}`}
            titlePrefix={status === 'success' && issue && (
                <div className="admin-issue-details-heading">
                    <span className="admin-issue-type">
                        {bookingIssueTypeLabels[issue.issueType] || 'Reported problem'}
                    </span>
                    <span className="admin-issue-status" data-status={issue.issueStatus}>
                        {issue.issueStatus === 'OPEN' ? 'Issue open' : 'Issue resolved'}
                    </span>
                </div>
            )}
            isBusy={isResolving}
            onClose={onClose}
        >
            <div className="admin-issue-details">
                {status === 'loading' && (
                    <p role="status">Loading issue details...</p>
                )}

                {status === 'error' && (
                    <div>
                        <p className="booking-dialog-error" role="alert">
                            {error}
                        </p>

                        <button
                            type="button"
                            className="booking-dialog-secondary"
                            onClick={() =>
                                setReloadKey((previous) => previous + 1)
                            }
                        >
                            Try again
                        </button>
                    </div>
                )}

                {status === 'success' && issue && (
                    <>
                        {issue.reportedAt && (
                            <p className="admin-issue-reported">
                                Reported by the student on{' '}
                                <time dateTime={issue.reportedAt}>
                                    {new Intl.DateTimeFormat('en-GB', {
                                        day: 'numeric',
                                        month: 'short',
                                        year: 'numeric',
                                    }).format(new Date(issue.reportedAt))}
                                </time>
                            </p>
                        )}

                        <section className="admin-issue-section">
                            <h3><Info size={16} aria-hidden="true" /> Description</h3>
                            <p className="admin-issue-copy">
                                {issue.issueDescription || 'No description available.'}
                            </p>

                            {issue.tutorResponse?.trim() ? (
                                <TutorIssueResponse issue={issue} />
                            ) : (
                                <p className="admin-subject-message-hint">
                                    The tutor has not submitted a response yet.
                                </p>
                            )}
                        </section>

                        <section className="admin-issue-section">
                            <h3><Users size={16} aria-hidden="true" /> People</h3>
                            <dl className="admin-issue-facts">
                                <div>
                                    <dt>Student</dt>
                                    <dd>
                                        {issue.studentName}
                                        {issue.studentEmail && (
                                            <span className="admin-issue-person-email">{issue.studentEmail}</span>
                                        )}
                                    </dd>
                                </div>
                                <div>
                                    <dt>Tutor</dt>
                                    <dd>
                                        {issue.tutorName}
                                        {issue.tutorEmail && (
                                            <span className="admin-issue-person-email">{issue.tutorEmail}</span>
                                        )}
                                    </dd>
                                </div>
                            </dl>
                        </section>

                        <section className="admin-issue-section">
                            <h3><CalendarDays size={16} aria-hidden="true" /> Lesson and booking outcome</h3>
                            <dl className="admin-issue-facts">
                                <div><dt>Booking</dt><dd>#{issue.bookingId}</dd></div>
                                <div><dt>Subject</dt><dd>{issue.subjectName}</dd></div>
                                <div>
                                    <dt>{issue.currentSlot ? 'Lesson time' : 'Reported lesson time'}</dt>
                                    <dd>
                                        {new Intl.DateTimeFormat('en-GB', {
                                            day: 'numeric',
                                            month: 'short',
                                            year: 'numeric',
                                        }).format(new Date(issue.startTime))}
                                        {' · '}
                                        {issue.startTime.slice(11, 16)}–{issue.endTime.slice(11, 16)}
                                    </dd>
                                </div>
                                <div>
                                    <dt>Current booking status</dt>
                                    <dd>
                                        {bookingStatusLabels[issue.currentBookingStatus]
                                            ?? issue.currentBookingStatus}
                                    </dd>
                                </div>
                            </dl>
                            {!issue.currentSlot && (
                                <p className="admin-subject-message-hint">
                                    This booking has since been rescheduled. The lesson
                                    date and time shown here belong to the original
                                    reported slot.
                                </p>
                            )}

                            {issue.notHeldReason && (
                                <div className="admin-issue-description">
                                    <h3>Outcome recorded by tutor</h3>
                                    <p>
                                        {notHeldReasonLabels[issue.notHeldReason] || issue.notHeldReason}
                                    </p>

                                    {issue.notHeldDescription &&
                                        (<p>{issue.notHeldDescription}</p>)}
                                </div>
                            )}

                            {issue.cancellationReason && (
                                <div className="admin-issue-description">
                                    <h3>Cancellation reason</h3>
                                    <p>{issue.cancellationReason}</p>
                                </div>
                            )}

                        </section>

                        <section
                            className="admin-issue-section"
                            aria-busy={paymentStatus === 'loading'}
                        >
                            <h3><CreditCard size={16} aria-hidden="true" /> Payment (demo)</h3>

                            {paymentStatus === 'loading' && (
                                <p role="status">Loading payment...</p>
                            )}

                            {paymentStatus === 'empty' && (
                                <p>No payment recorded for this booking.</p>
                            )}

                            {paymentStatus === 'error' && (
                                <>
                                    <p className="booking-dialog-error" role="alert">
                                        {paymentError}
                                    </p>

                                    <button
                                        type="button"
                                        className="booking-dialog-secondary"
                                        onClick={() =>
                                            setPaymentReloadKey((previous) => previous + 1)
                                        }
                                    >
                                        Try again
                                    </button>
                                </>
                            )}

                            {paymentStatus === 'success' && payment && (
                                <>
                                    <dl className="admin-issue-facts">
                                        <div>
                                            <dt>Amount</dt>
                                            <dd>{formatCurrency(payment.amount)}</dd>
                                        </div>
                                        <div>
                                            <dt>Status</dt>
                                            <dd>{{
                                                PAID: 'Paid',
                                                REFUNDED: 'Refunded',
                                                FAILED: 'Failed',
                                                PENDING: 'Pending',
                                            }[payment.status] ?? payment.status}</dd>
                                        </div>
                                    </dl>

                                    {!issue.currentSlot && (
                                        <p>
                                            This is the booking’s current payment,
                                            retained through rescheduling.
                                        </p>
                                    )}
                                </>
                            )}
                        </section>

                        <section className="admin-issue-section">
                            <h3><ClipboardCheck size={16} aria-hidden="true" /> Resolution</h3>
                            {issue.issueStatus === 'OPEN' ? (
                                <form
                                    className="admin-issue-resolution-form"
                                    onSubmit={handleResolve}
                                    aria-busy={isResolving}
                                >
                                    <p className="admin-issue-resolution-note">
                                        Your explanation will be visible to the student and tutor.
                                        No refund is issued by this action. If you correct the
                                        outcome, the existing refund and rescheduling rules apply.
                                    </p>

                                    <label className="admin-subject-message">
                                        <span>Lesson outcome</span>

                                        <select
                                            value={correctedStatus}
                                            disabled={isResolving || !issue.canCorrectOutcome}
                                            onChange={(event) => {
                                                setCorrectedStatus(event.target.value)
                                                setNotHeldReason('')
                                                setResolutionError('')
                                            }}
                                        >
                                            <option value="KEEP">Keep current outcome</option>
                                            <option value="COMPLETED">Correct to completed</option>
                                            <option value="NOT_HELD">Correct to not held</option>
                                        </select>
                                    </label>

                                    {!issue.canCorrectOutcome && (
                                        <p className="admin-subject-message-hint">
                                            {!issue.currentSlot
                                                ? 'This report concerns a previous slot. You can resolve the report, but cannot change the current lesson through it.'
                                                : 'Outcome correction is available only for an ended, non-cancelled lesson.'}
                                        </p>
                                    )}

                                    {correctedStatus === 'NOT_HELD' && (
                                        <>
                                            <label className="admin-subject-message">
                                                <span>Reason for not holding the lesson</span>

                                                <select
                                                    value={notHeldReason}
                                                    onChange={(event) =>
                                                        setNotHeldReason(event.target.value)
                                                    }
                                                    required
                                                    disabled={isResolving}
                                                >
                                                    <option value="">Choose a reason</option>

                                                    {Object.entries(notHeldReasonLabels).map(
                                                        ([value, label]) => (
                                                            <option key={value} value={value}>
                                                                {label}
                                                            </option>
                                                        )
                                                    )}
                                                </select>
                                            </label>

                                            {notHeldReason && (
                                                <p className="admin-subject-message-hint" role="status">
                                                    {notHeldReason === 'STUDENT_DID_NOT_ATTEND'
                                                        ? 'Student absence does not qualify for a refund or free rescheduling.'
                                                        : 'For paid lessons, this outcome allows the student to request a refund or reschedule without paying again.'}
                                                </p>
                                            )}
                                        </>
                                    )}
                                    <label className="admin-subject-message">
                                        <span>Explanation (required)</span>

                                        <textarea
                                            value={resolution}
                                            onChange={(event) =>
                                                setResolution(event.target.value)
                                            }
                                            placeholder="Explain your findings and the outcome..."
                                            rows={5}
                                            maxLength={1000}
                                            required
                                            disabled={isResolving}
                                        />
                                    </label>

                                    <span className="admin-issue-resolution-count">{resolution.length}/1000</span>

                                    {resolutionError && (
                                        <p
                                            className="booking-dialog-error"
                                            role="alert"
                                        >
                                            {resolutionError}
                                        </p>
                                    )}

                                    <div className="booking-dialog-actions">
                                        <button
                                            type="button"
                                            className="booking-dialog-secondary"
                                            disabled={isResolving}
                                            onClick={onClose}
                                        >
                                            Back
                                        </button>

                                        <button
                                            type="submit"
                                            className="booking-dialog-primary"
                                            disabled={isResolving}
                                        >
                                            {isResolving
                                                ? 'Saving...'
                                                : correctedStatus === 'KEEP'
                                                    ? 'Mark as resolved'
                                                    : 'Correct outcome and resolve'}
                                        </button>
                                    </div>
                                </form>
                            ) : (
                                <>
                                    <div className="admin-issue-description">
                                        <h3>Administrator’s resolution</h3>

                                        <p>
                                            {issue.issueResolution || 'No resolution text recorded.'}
                                        </p>

                                        {issue.issueResolvedByName && (
                                            <p>
                                                Resolved by{' '}
                                                {issue.issueResolvedByName}
                                            </p>
                                        )}

                                        {issue.issueResolvedAt && (
                                            <p>
                                                {new Intl.DateTimeFormat('en-GB', {
                                                    day: 'numeric',
                                                    month: 'short',
                                                    year: 'numeric',
                                                    hour: '2-digit',
                                                    minute: '2-digit',
                                                    hour12: false,
                                                }).format(
                                                    new Date(issue.issueResolvedAt)
                                                )}
                                            </p>
                                        )}
                                    </div>

                                    <div className="booking-dialog-actions">
                                        <button
                                            type="button"
                                            className="booking-dialog-secondary"
                                            onClick={onClose}
                                        >
                                            Close
                                        </button>
                                    </div>
                                </>
                            )}
                        </section>
                    </>
                )}
            </div>
        </BookingDialog>
    )
}

export default AdminIssueDetailsDialog
