import { useEffect, useState } from 'react'
import { Link, useParams, useLocation } from 'react-router-dom'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import TutorSidebar from '../../../shared/layout/TutorSidebar.jsx'
import { cancelBooking, getBookingById } from '../api/bookingApi.js'
import RecordLessonOutcomeDialog from '../components/RecordLessonOutcomeDialog.jsx'
import { bookingIssueStatusLabels, getBookingStatusLabel } from '../utils/bookingStatus.js'
import BookingLessonInfo from '../components/BookingLessonInfo.jsx'
import BookingSavedReview from '../components/BookingSavedReview.jsx'
import BookingFacts from '../components/BookingFacts.jsx'
import BookingMeetingCard from '../components/BookingMeetingCard.jsx'
import BookingDialog from '../../../shared/components/BookingDialog.jsx'
import { getBookingPayment } from '../../payments/api/paymentApi.js'
import { Check, Clock3, Mail, ArrowUpRight, Download, FileText, Link2, Type, Trash2} from "lucide-react";
import { getBookingMaterials, deleteLessonMaterial } from '../../materials/api/lessonMaterialApi.js'
import useMaterialDownload from '../../materials/hooks/useMaterialDownload.js'
import ShareLessonMaterialDialog from '../../materials/components/ShareLessonMaterialDialog.jsx'
import { getBookingReview } from '../../reviews/api/reviewApi.js'
import BookingIssueSummary from '../../issues/components/BookingIssueSummary.jsx'
import './MyBookingsPage.css'
import './BookingDetailsPage.css'


function TutorBookingDetailsPage() {
    const { bookingId } = useParams()
    const { state } = useLocation()
    const returnTo = state?.bookingsReturnTo
    const bookingsPath = typeof returnTo === 'string' && returnTo.split('?')[0] === '/tutor/bookings'
        ? returnTo : '/tutor/bookings'

    const [booking, setBooking] = useState(null)
    const [status, setStatus] = useState('loading')
    const [error, setError] = useState('')

    const[payment,setPayment] = useState(null)
    const[paymentStatus, setPaymentStatus] = useState('loading')
    const[paymentError, setPaymentError] = useState('')

    const [isCancelConfirmationOpen, setIsCancelConfirmationOpen] = useState(false)
    const [cancellationReason, setCancellationReason] = useState('')
    const [cancellationError, setCancellationError] = useState('')
    const [isCancelling, setIsCancelling] = useState(false)
    const [reloadKey, setReloadKey] = useState(0)

    const [materials, setMaterials] = useState([])
    const [materialsStatus, setMaterialsStatus] = useState('loading')
    const [materialsError, setMaterialsError] = useState('')

    const [isShareMaterialOpen, setIsShareMaterialOpen] = useState(false)
    const [materialsReloadKey, setMaterialsReloadKey] = useState(0)

    const [isOutcomeOpen, setIsOutcomeOpen] = useState(false)

    const [materialToDelete, setMaterialToDelete] = useState(null)
    const [isDeletingMaterial, setIsDeletingMaterial] = useState(false)
    const [deleteMaterialError, setDeleteMaterialError] = useState('')

    const [studentReview, setStudentReview] = useState(null)
    const [reviewStatus, setReviewStatus] = useState('loading')
    const [reviewError, setReviewError] = useState('')

    const {
        downloadingMaterialId,
        downloadError: materialDownloadError,
        handleDownloadMaterial
    } = useMaterialDownload()

    const bookingReviewed = booking?.reviewed === true

    useEffect(() => {
        const controller = new AbortController()

        // eslint-disable-next-line react-hooks/set-state-in-effect -- Reset the page when the booking ID changes.
        setStatus('loading')
        setBooking(null)
        setError('')

        getBookingById(bookingId, controller.signal)
            .then((data) => {
                if (controller.signal.aborted) return

                setBooking(data)
                setStatus('success')
            })
            .catch((error) => {
                if (controller.signal.aborted) return

                setError(error.message || 'Unable to load booking details.')
                setStatus('error')
            })

        return () => controller.abort()
    }, [bookingId, reloadKey])


    useEffect(() => {
        if (status !== 'success') return

        const controller = new AbortController()

        // eslint-disable-next-line react-hooks/set-state-in-effect -- Reset payment for the loaded booking.
        setPaymentStatus('loading')
        setPayment(null)
        setPaymentError('')

        getBookingPayment(bookingId, controller.signal)
            .then((data) => {
                if (controller.signal.aborted) return

                setPayment(data)
                setPaymentStatus('success')
            })
            .catch((error) => {
                if (controller.signal.aborted) return

                setPaymentError(
                    error.status === 404
                        ? 'No payment information found for this booking.'
                        : error.message || 'Unable to load payment.'
                )
                setPaymentStatus('error')
            })

        return () => controller.abort()

    }, [bookingId, status]);

    useEffect(() => {
        if (status !== 'success') return

        const controller = new AbortController()

        // eslint-disable-next-line react-hooks/set-state-in-effect -- Reset materials for the loaded booking.
        setMaterialsStatus('loading')
        setMaterials([])
        setMaterialsError('')

        getBookingMaterials(bookingId, controller.signal)
            .then((data) => {
                if (controller.signal.aborted) return

                setMaterials(data)
                setMaterialsStatus('success')
            })
            .catch((error) => {
                if (controller.signal.aborted) return

                setMaterialsError(error.message || 'Unable to load lesson materials.')
                setMaterialsStatus('error')
            })

        return () => controller.abort()
    }, [bookingId, status, materialsReloadKey]);

    useEffect(() => {
        if (status !== 'success' || !bookingReviewed) return

        const controller = new AbortController()

        // eslint-disable-next-line react-hooks/set-state-in-effect -- Reset review when the loaded booking changes.
        setReviewStatus('loading')
        setStudentReview(null)
        setReviewError('')

        getBookingReview(bookingId, controller.signal)
            .then((data) => {
                if (controller.signal.aborted) return

                setStudentReview(data)
                setReviewStatus('success')
            })
            .catch((error) => {
                if (controller.signal.aborted) return

                if (error.status === 404) {
                    setReviewStatus('empty')
                    return
                }

                setReviewError(
                    error.message || 'Unable to load the student review.'
                )
                setReviewStatus('error')
            })

        return () => controller.abort()
    }, [bookingId, status, bookingReviewed])

    const dateLabel = booking
        ? new Intl.DateTimeFormat('en-US', {
            weekday: 'short',
            month: 'short',
            day: 'numeric',
            year: 'numeric',
        }).format(new Date(booking.startTime))
        : ''

    const paymentAmountLabel = payment
        ? new Intl.NumberFormat('en-US', {
            style: 'currency',
            currency: payment.currency,
        }).format(payment.amount)
        : ''

    const paymentStatusLabel = {
        PAID: 'Paid',
        REFUNDED: 'Refunded',
        FAILED: 'Failed',
    }[payment?.status] ?? 'Unknown'

    const startTime = booking?.startTime?.slice(11, 16) ?? ''
    const endTime = booking?.endTime?.slice(11, 16) ?? ''

    const studentInitials = (booking?.studentName ?? '')
        .trim()
        .split(/\s+/)
        .filter(Boolean)
        .slice(0, 2)
        .map((part) => part[0])
        .join('')
        .toUpperCase()

    const canCancel = booking?.status === 'BOOKED' && new Date(booking.startTime) > new Date()

    function handleOpenCancellation() {
        if (isCancelling || !canCancel) return

        setCancellationReason('')
        setCancellationError('')
        setIsCancelConfirmationOpen(true)
    }

    function handleCloseCancellation() {
        if (isCancelling) return

        setIsCancelConfirmationOpen(false)
    }

    async function handleConfirmCancellation() {
        if (isCancelling || !canCancel) return

        setCancellationError('')
        setIsCancelling(true)

        try {
            await cancelBooking(bookingId, cancellationReason)

            setIsCancelConfirmationOpen(false)
            setReloadKey((previous) => previous + 1)
        } catch (error) {
            setCancellationError(error.message || 'Unable to cancel this booking.')
        } finally {
            setIsCancelling(false)
        }

    }

    const canShowMeeting = booking?.status === 'BOOKED' && new Date(booking.endTime) > new Date()

    const canAddMaterials = [
        'BOOKED',
        'COMPLETED',
    ].includes(booking?.status)

    function handleMaterialCreated() {
        setIsShareMaterialOpen(false)
        setMaterialsReloadKey((previous) => previous + 1)
    }

    const canRecordOutcome = booking?.awaitingTutorUpdate === true

    function handleOutcomeSaved() {
        setIsOutcomeOpen(false)
        setReloadKey((previous) => previous + 1)
    }

    function handleOpenDeleteMaterial(material) {
        if (isDeletingMaterial) return

        setDeleteMaterialError('')
        setMaterialToDelete(material)
    }

    function handleCloseDeleteMaterial() {
        if (isDeletingMaterial) return

        setMaterialToDelete(null)
        setDeleteMaterialError('')
    }

    async function handleConfirmDeleteMaterial() {
        if (isDeletingMaterial || !materialToDelete) return

        setDeleteMaterialError('')
        setIsDeletingMaterial(true)

        try {
            await deleteLessonMaterial(materialToDelete.id)

            setMaterialToDelete(null)
            setMaterialsReloadKey((previous) => previous + 1)
        } catch (error) {
            setDeleteMaterialError(
                error.message || 'Unable to delete this material.'
            )
        } finally {
            setIsDeletingMaterial(false)
        }
    }

    const studentReviewDate = studentReview?.createdAt
        ? new Intl.DateTimeFormat('en-US', {
            month: 'short',
            day: 'numeric',
            year: 'numeric',
        }).format(new Date(studentReview.createdAt))
        : ''

    return(
        <>
            <Header />
            <main className="page-shell my-bookings-page">
                <TutorSidebar />

                <div className="my-bookings-content">
                    <Link
                        to={bookingsPath}
                        className="booking-details-back"
                    >
                        ← Back to bookings
                    </Link>

                    {status === 'loading' && <p>Loading booking details...</p>}

                    {status === 'error' && <p>{error}</p>}

                    {status === 'success' && booking && (
                        <>
                            <section
                                className="booking-details-overview tutor-booking-overview"
                                aria-labelledby="tutor-booking-details-heading">
                                <div className="booking-details-heading">
                                    <div className="booking-details-title">
                                        <p className="tutor-booking-reference">
                                            Booking #{booking.id}
                                        </p>

                                        <h1 id="tutor-booking-details-heading">
                                            {booking.subjectName}
                                        </h1>

                                        <p>Session with {booking.studentName}</p>
                                    </div>
                                    <div className="booking-details-statuses">
                                        <span
                                            className="tutor-booking-status"
                                            data-status={booking.status}
                                            data-awaiting-update={canRecordOutcome}
                                        >
                                            {booking.status === 'COMPLETED' && (
                                                <Check size={16} aria-hidden="true" />
                                            )}

                                            {canRecordOutcome && (
                                                <Clock3 size={16} aria-hidden="true" />
                                            )}

                                            {getBookingStatusLabel(booking)}
                                        </span>

                                        {bookingIssueStatusLabels[booking.issueStatus] && (
                                            <span
                                                className="booking-details-issue-status"
                                                data-issue-status={booking.issueStatus}
                                            >
                                                {bookingIssueStatusLabels[booking.issueStatus]}
                                            </span>
                                        )}
                                    </div>
                                </div>

                                <div className="tutor-booking-student">
                                <span
                                    className="tutor-booking-student-avatar"
                                    aria-hidden="true"
                                >
                                    {studentInitials || '?'}
                                </span>

                                    <div className="tutor-booking-student-info">
                                        <p>{booking.studentName}</p>

                                        {booking.studentEmail && (
                                            <a href={`mailto:${booking.studentEmail}`}>
                                                <Mail size={17} aria-hidden="true" />
                                                Contact student
                                            </a>
                                        )}
                                    </div>
                                </div>

                                <BookingFacts
                                    tutorView
                                    booking={booking}
                                    dateLabel={dateLabel}
                                    startTime={startTime}
                                    endTime={endTime}
                                    paymentLabel="Payment"
                                    paymentContent={paymentStatus === 'loading' ? (
                                        'Loading payment...'
                                    ) : paymentStatus === 'error' ? (
                                        <span role="alert">{paymentError}</span>
                                    ) : (
                                        <>{paymentAmountLabel}{' · '}{paymentStatusLabel}</>
                                    )}
                                />

                                <BookingLessonInfo booking={booking} />

                                <BookingIssueSummary
                                    key={booking.issueId ?? 'no-issue'}
                                    booking={booking}
                                    canRespond
                                    onIssueChanged={() =>
                                        setReloadKey((previous) => previous + 1)
                                    }
                                />

                                {canShowMeeting && (
                                    <BookingMeetingCard
                                        meetLink={booking.meetLink}
                                        hostEmail={booking.meetHostEmail}
                                        showHost
                                    />
                                )}

                                {(canCancel || canRecordOutcome) && (
                                    <div className="booking-dialog-actions">
                                        {canCancel && (
                                            <button
                                                type="button"
                                                className="booking-details-cancel"
                                                onClick={handleOpenCancellation}
                                                disabled={isCancelling}
                                            >
                                                Cancel booking
                                            </button>
                                        )}

                                        {canRecordOutcome && (
                                            <button
                                                type="button"
                                                className="booking-dialog-primary"
                                                disabled={isCancelling}
                                                onClick={() => {
                                                    if (isCancelling || !canRecordOutcome) return

                                                    setIsOutcomeOpen(true)
                                                }}
                                            >
                                                Record outcome
                                            </button>
                                        )}
                                    </div>
                                )}
                            </section>

                            <section
                                className="booking-details-materials tutor-booking-materials"
                                aria-labelledby="tutor-booking-materials-heading"
                            >
                                <div className="tutor-materials-heading">
                                    <div>
                                        <h2 id="tutor-booking-materials-heading">
                                            Notes &amp; materials
                                        </h2>

                                        <p>
                                            Shared only with {booking.studentName} for this lesson.
                                        </p>
                                    </div>

                                    {canAddMaterials && (
                                        <button
                                            type="button"
                                            className="booking-details-cancel"
                                            disabled={isCancelling}
                                            onClick={() => {
                                                if (isCancelling || !canAddMaterials) return

                                                setIsShareMaterialOpen(true)
                                            }}
                                        >
                                            + Add material
                                        </button>
                                    )}
                                </div>

                                {materialsStatus === 'loading' && (
                                    <p role="status">Loading lesson materials...</p>
                                )}

                                {materialsStatus === 'error' && (
                                    <p className="booking-materials-error" role="alert">
                                        {materialsError}
                                    </p>
                                )}

                                {materialDownloadError && (
                                    <p className="booking-materials-error" role="alert">
                                        {materialDownloadError}
                                    </p>
                                )}

                                {materialsStatus === 'success' && materials.length === 0 && (
                                    <p>No materials have been shared for this lesson yet.</p>
                                )}

                                {materialsStatus === 'success' && materials.length > 0 && (
                                    <ul className="tutor-lesson-materials">
                                        {materials.map((material) => {
                                            const MaterialIcon = {
                                                TEXT: Type,
                                                LINK: Link2,
                                                FILE: FileText,
                                            }[material.type] ?? FileText

                                            const linkUrl =
                                                material.type === 'LINK' &&
                                                /^https?:\/\//i.test(material.content?.trim() ?? '')
                                                    ? material.content.trim()
                                                    : null

                                            return (
                                                <li
                                                    key={material.id}
                                                    className="tutor-lesson-material"
                                                >
                                                    <span
                                                        className="tutor-material-icon"
                                                        aria-hidden="true"
                                                    >
                                                        <MaterialIcon size={21} />
                                                    </span>

                                                    <div className="tutor-material-info">
                                                        <h3>{material.title}</h3>

                                                        <p>
                                                            {material.type === 'FILE'
                                                                ? material.originalFileName || 'Lesson file'
                                                                : material.content}
                                                        </p>
                                                    </div>

                                                    <div className="tutor-material-actions">
                                                        {linkUrl && (
                                                            <a
                                                                href={linkUrl}
                                                                target="_blank"
                                                                rel="noopener noreferrer"
                                                                className="tutor-material-action"
                                                                aria-label={`Open ${material.title}`}
                                                            >
                                                                <ArrowUpRight size={19} aria-hidden="true" />
                                                            </a>
                                                        )}

                                                        {material.type === 'FILE' && (
                                                            <button
                                                                type="button"
                                                                className="tutor-material-action"
                                                                onClick={() => handleDownloadMaterial(material)}
                                                                disabled={
                                                                    downloadingMaterialId !== null ||
                                                                    isDeletingMaterial
                                                                }
                                                                aria-busy={downloadingMaterialId === material.id}
                                                                aria-label={
                                                                    downloadingMaterialId === material.id
                                                                        ? `Downloading ${material.title}`
                                                                        : `Download ${material.title}`
                                                                }
                                                            >
                                                                <Download size={19} aria-hidden="true" />
                                                            </button>
                                                        )}

                                                        <button
                                                            type="button"
                                                            className="tutor-material-action"
                                                            disabled={
                                                                isDeletingMaterial ||
                                                                downloadingMaterialId === material.id
                                                            }
                                                            onClick={() => handleOpenDeleteMaterial(material)}
                                                            aria-label={`Delete ${material.title}`}
                                                        >
                                                            <Trash2 size={19} aria-hidden="true" />
                                                        </button>
                                                    </div>
                                                </li>
                                            )
                                        })}
                                    </ul>
                                )}
                            </section>

                            <section
                                className="booking-details-review"
                                aria-labelledby="tutor-student-review-heading"
                            >
                                <h2 id="tutor-student-review-heading">
                                    Student review
                                </h2>

                                {!bookingReviewed || reviewStatus === 'empty' ? (
                                    <p>No review has been submitted for this lesson yet.</p>
                                ) : reviewStatus === 'error' ? (
                                    <p className="booking-review-error" role="alert">
                                        {reviewError}
                                    </p>
                                ) : reviewStatus === 'success' && studentReview ? (
                                    <div className="booking-saved-review">
                                        <BookingSavedReview
                                            review={studentReview}
                                            dateLabel={studentReviewDate}
                                            showComment={Boolean(studentReview.comment?.trim())}
                                        />
                                    </div>
                                ) : (
                                    <p role="status">Loading student review...</p>
                                )}
                            </section>
                        </>
                    )}
                </div>
            </main>

            {materialToDelete && (
                <BookingDialog
                    title="Delete material?"
                    isBusy={isDeletingMaterial}
                    onClose={handleCloseDeleteMaterial}
                >
                    <p className="booking-dialog-description">
                        Delete <strong>{materialToDelete.title}</strong>?
                        {' '}It will be removed from this lesson and will
                        no longer be available to the student.
                        This cannot be undone.
                    </p>

                    {deleteMaterialError && (
                        <p className="booking-dialog-error" role="alert">
                            {deleteMaterialError}
                        </p>
                    )}

                    <div className="booking-dialog-actions">
                        <button
                            type="button"
                            className="booking-dialog-secondary"
                            disabled={isDeletingMaterial}
                            onClick={handleCloseDeleteMaterial}
                            autoFocus
                        >
                            Back
                        </button>

                        <button
                            type="button"
                            className="booking-dialog-primary"
                            disabled={isDeletingMaterial}
                            onClick={handleConfirmDeleteMaterial}
                        >
                            {isDeletingMaterial ? 'Deleting...' : 'Delete material'}
                        </button>
                    </div>
                </BookingDialog>
            )}

            {isShareMaterialOpen && booking && canAddMaterials && (
                <ShareLessonMaterialDialog
                    key={booking.id}
                    booking={booking}
                    onClose={() => setIsShareMaterialOpen(false)}
                    onCreated={handleMaterialCreated}
                />
            )}

            {isCancelConfirmationOpen && (
                <BookingDialog
                    title="Cancel booking?"
                    onClose={handleCloseCancellation}
                    isBusy={isCancelling}
                >
                    <div className="booking-cancellation">
                        <p className="booking-dialog-description">
                            This lesson will be cancelled and the time slot
                            will be withdrawn from your availability.
                            For a paid lesson, the student can choose a refund
                            or another available time with you using the same payment.
                        </p>

                        <label htmlFor="tutor-cancellation-reason">
                            Reason for cancellation (optional)
                        </label>

                        <textarea
                            id="tutor-cancellation-reason"
                            rows={3}
                            maxLength={1000}
                            placeholder="Tell the student why you are cancelling..."
                            value={cancellationReason}
                            onChange={(event) =>
                                setCancellationReason(event.target.value)
                            }
                            disabled={isCancelling}
                        />
                    </div>

                    {cancellationError && (
                        <p className="booking-dialog-error" role="alert">
                            {cancellationError}
                        </p>
                    )}

                    <div className="booking-dialog-actions">
                        <button
                            type="button"
                            className="booking-dialog-secondary"
                            onClick={handleCloseCancellation}
                            disabled={isCancelling}
                            autoFocus
                        >
                            Back
                        </button>

                        <button
                            type="button"
                            className="booking-dialog-primary"
                            onClick={handleConfirmCancellation}
                            disabled={isCancelling || !canCancel}
                        >
                            {isCancelling
                                ? 'Cancelling...'
                                : 'Confirm cancellation'}
                        </button>
                    </div>
                </BookingDialog>
            )}

            {isOutcomeOpen && booking && canRecordOutcome && (
                <RecordLessonOutcomeDialog
                    key={booking.id}
                    booking={booking}
                    onClose={() => setIsOutcomeOpen(false)}
                    onSaved={handleOutcomeSaved}
                />
            )}

            <Footer />
        </>
    )
}

export default TutorBookingDetailsPage
