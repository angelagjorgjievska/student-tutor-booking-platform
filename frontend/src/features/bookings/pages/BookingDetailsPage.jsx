import { useEffect, useState } from 'react'
import { Link, useParams, useLocation } from 'react-router-dom'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import StudentSidebar from '../../../shared/layout/StudentSidebar.jsx'
import { getBookingById, cancelBooking, reportBookingIssue, } from '../api/bookingApi.js'
import { Star } from 'lucide-react'
import BookingLessonInfo from '../components/BookingLessonInfo.jsx'
import BookingSavedReview from '../components/BookingSavedReview.jsx'
import BookingFacts from '../components/BookingFacts.jsx'
import BookingMeetingCard from '../components/BookingMeetingCard.jsx'
import { createReview, getBookingReview } from '../../reviews/api/reviewApi.js'
import { getBookingPayment, refundBookingPayment } from '../../payments/api/paymentApi.js'
import BookingDialog from '../../../shared/components/BookingDialog.jsx'
import RescheduleBookingDialog from '../components/RescheduleBookingDialog.jsx'
import { getBookingMaterials } from '../../materials/api/lessonMaterialApi.js'
import useMaterialDownload from '../../materials/hooks/useMaterialDownload.js'
import './MyBookingsPage.css'
import './BookingDetailsPage.css'
import BookingIssueSummary from "../../issues/components/BookingIssueSummary.jsx";


function BookingDetailsPage() {
    const { bookingId } = useParams()

    const { hash, state } = useLocation()
    const returnTo = state?.bookingsReturnTo
    const bookingsPath = typeof returnTo === 'string' && returnTo.split('?')[0] === '/student/bookings'
        ? returnTo : '/student/bookings'

    const [booking, setBooking] = useState(null)
    const [status, setStatus] = useState('loading')
    const [error, setError] = useState(null)
    const [reviewRating, setReviewRating] = useState(0)
    const [reviewComment, setReviewComment] = useState('')
    const [isSubmittingReview, setIsSubmittingReview] = useState(false)
    const [reviewError, setReviewError] = useState('')
    const [savedReview, setSavedReview] = useState(null)
    const [isCancelConfirmationOpen, setIsCancelConfirmationOpen] = useState(false)
    const [cancellationReason, setCancellationReason] = useState('')
    const [isCancelling, setIsCancelling] = useState(false)
    const [cancellationError, setCancellationError] = useState('')

    const [payment, setPayment] = useState(null)
    const [isPaymentLoading, setIsPaymentLoading] = useState(true)
    const [paymentError, setPaymentError] = useState('')

    const [isRefundConfirmationOpen, setIsRefundConfirmationOpen] = useState(false)
    const [isRefunding, setIsRefunding] = useState(false)
    const [refundError, setRefundError] = useState('')

    const [isRescheduleOpen, setIsRescheduleOpen] = useState(false)

    const [materials, setMaterials] = useState([])
    const [materialsStatus, setMaterialsStatus] = useState('loading')
    const [materialsError, setMaterialsError] = useState('')

    const [isReportOpen, setIsReportOpen] = useState(false)
    const [issueType, setIssueType] = useState('OTHER')
    const [issueDescription, setIssueDescription] = useState('')
    const [isReporting, setIsReporting] = useState(false)
    const [reportError, setReportError] = useState('')

    const {
        downloadingMaterialId,
        downloadError: materialDownloadError,
        handleDownloadMaterial,
    } = useMaterialDownload()

    const bookingStatus = booking?.status

    const bookingSlotId = booking?.slotId

    useEffect(() => {
        const controller = new AbortController()

        // eslint-disable-next-line react-hooks/set-state-in-effect -- Reset loading when the booking ID changes.
        setStatus('loading')
        setError(null)
        setSavedReview(null)
        setReviewError('')

        getBookingById(bookingId, controller.signal)
            .then(async (data) => {
                if (controller.signal.aborted) return

                setBooking(data)
                setStatus('success')

                if (data.reviewed) {
                    try {
                        const review = await getBookingReview(
                            data.id,
                            controller.signal
                        )

                        if (controller.signal.aborted) return

                        setSavedReview(review)
                    } catch (error) {
                        if (controller.signal.aborted) return

                        setReviewError(
                            error.message || 'Unable to load your review.'
                        )
                    }
                }
            }).catch((error) => {
                if (controller.signal.aborted) return

                setError(error)
                setStatus('error')
            })

        return () => controller.abort()
    }, [bookingId])

    useEffect(() => {
        if (!bookingStatus) return

        const controller = new AbortController()

        // eslint-disable-next-line react-hooks/set-state-in-effect -- Reload payment when the booking or its status changes.
        setIsPaymentLoading(true)
        setPayment(null)
        setPaymentError('')

        getBookingPayment(bookingId, controller.signal)
            .then((data) => {
                if (controller.signal.aborted) return

                setPayment(data)
            })
            .catch((error) => {
                if (controller.signal.aborted) return

                setPaymentError(
                    error.status === 404
                        ? 'No payment recorded for this booking.'
                        : error.message || 'Unable to load your payment.'
                )
            })
            .finally(() => {
                if (controller.signal.aborted) return

                setIsPaymentLoading(false)
            })

        return () => controller.abort()

    }, [bookingId, bookingStatus, bookingSlotId]);

    useEffect(() => {
        const controller = new AbortController()


        // eslint-disable-next-line react-hooks/set-state-in-effect -- Reset materials when the booking ID changes.
        setMaterialsStatus('loading')
        setMaterials([])
        setMaterialsError('')

        async function loadMaterials() {
            try {
                const data = await getBookingMaterials(
                    bookingId,
                    controller.signal
                )

                if (controller.signal.aborted) return

                setMaterials(data)
                setMaterialsStatus('success')
            } catch (error) {
                if (controller.signal.aborted) return

                setMaterialsError(error.message || 'Unable to load lesson materials.')
                setMaterialsStatus('error')
            }
        }

        loadMaterials()

        return () => controller.abort()
    }, [bookingId])

    useEffect(() => {
        if (status !== 'success' || hash !== '#booking-review'){
            return
        }

        document.getElementById('booking-review')?.scrollIntoView({
            block: 'start'
        })

    }, [hash, status]);

    const dateLabel = booking
        ? new Intl.DateTimeFormat('en-US', {
            weekday: 'short',
            month: 'short',
            day: 'numeric',
            year: 'numeric',
        }).format(new Date(booking.startTime))
        : ''

    const startTime = booking?.startTime?.slice(11, 16) ?? ''
    const endTime = booking?.endTime?.slice(11, 16) ?? ''

    const canCancel = booking?.status === 'BOOKED' && new Date(booking.startTime) > new Date()

    const canReschedule = !isPaymentLoading && payment?.canReschedule === true

    const canReportIssue = Boolean(
        booking &&
        !booking.issueStatus &&
        !booking.issueType)

    const canShowMeeting = (
        booking?.status === 'BOOKED'
    ) && new Date(booking.endTime) > new Date()

    const savedReviewDate = savedReview?.createdAt
        ? new Intl.DateTimeFormat('en-US', {
            month: 'short',
            day: 'numeric',
            year: 'numeric',
        }).format(new Date(savedReview.createdAt))
        : ''

    async function handleSubmitReview(event) {
        event.preventDefault()

        // pri prv klik isSubmittingReview e false, prodolzuvame so isprakjanje i dodeka chekame go postavuvame na true, ako f-ja povtorno se povika vo toj period, return go sprechuva novoto isprakjanje i kopcheto se onevozmozhuva
        if(isSubmittingReview) return

        setReviewError('')

        if (reviewRating < 1 || reviewRating > 5) {
            setReviewError('Please select a rating from 1 to 5.')
            return
        }

        setIsSubmittingReview(true)

        try {
            const createdReview = await createReview({
                bookingId: booking.id,
                rating: reviewRating,
                comment: reviewComment,
            })

            setSavedReview(createdReview)

            setBooking((previous) => ({
                ...previous,
                reviewed: true,
            }))
        } catch (error) {
            setReviewError( error.message || 'Unable to submit your review.' )
        } finally {
            setIsSubmittingReview(false)
        }
    }

    async function handleConfirmCancellation() {
        if (isCancelling) return

        setCancellationError('')
        setIsCancelling(true)

        try {
            await cancelBooking(booking.id, cancellationReason)

            setBooking((previous) => ({
                ...previous,
                status: 'CANCELLED',
            }))

            setIsCancelConfirmationOpen(false)
            setCancellationReason('')
        } catch (error) {
            setCancellationError(
                error.message || 'Unable to cancel the booking.'
            )
        } finally {
            setIsCancelling(false)
        }
    }

    async function handleConfirmRefund() {
        if (isRefunding || !payment?.canRefund) return

        setRefundError('')
        setIsRefunding(true)

        try{
            const updatedPayment = await refundBookingPayment(booking.id)

            setPayment(updatedPayment)
            setIsRefundConfirmationOpen(false)
        } catch (error) {
            setRefundError(
                error.message || 'Unable to refund your payment.'
            )
        } finally {
            setIsRefunding(false)
        }
    }

    const paymentStatusLabel = {
        PAID: 'Paid',
        FAILED: 'Failed',
        REFUNDED: 'Refunded',
    }[payment?.status] ?? 'Not available'

    const paymentAmountLabel = payment
        ? new Intl.NumberFormat('en-US', {
            style: 'currency',
            currency: payment.currency,
        }).format(payment.amount)
        : ''

    function handleBookingRescheduled(updatedBooking) {
        setBooking(updatedBooking)
        setIsRescheduleOpen(false)
    }

    async function handleReportIssue(event) {
        event.preventDefault()

        if (isReporting || !canReportIssue) return

        setReportError('')

        if (!issueDescription.trim()) {
            setReportError('Please describe what happened.')
            return
        }

        setIsReporting(true)

        try {
            const updatedBooking = await reportBookingIssue(booking.id, {
                issueType,
                description: issueDescription,
            })

            setBooking(updatedBooking)
            setIsReportOpen(false)
            setIssueType('OTHER')
            setIssueDescription('')
        } catch (error) {
            setReportError(error.message || 'Unable to report this problem.')
        } finally {
            setIsReporting(false)
        }
    }

    return (
        <>
            <Header />

            <main className="page-shell my-bookings-page">
                <StudentSidebar />

                <div className="my-bookings-content">
                    <Link
                        to={bookingsPath}
                        className="booking-details-back"
                    >
                        ← Back to my bookings
                    </Link>

                    {status === 'loading' && (
                        <p role="status">Loading booking details...</p>
                    )}

                    {status === 'error' && (
                        <p role="alert">{error?.message}</p>
                    )}

                    {status === 'success' && booking && (
                        <>
                            <section
                                className="booking-details-overview"
                                aria-labelledby="booking-details-heading"
                            >
                                <div className="booking-details-heading">
                                    <div className="booking-details-title">
                                        <h1 id="booking-details-heading">
                                            {booking.subjectName}
                                        </h1>

                                        <p>Session with {booking.tutorName}</p>
                                    </div>


                                        <div className="booking-details-heading-actions">
                                            <button
                                                type="button"
                                                className="booking-details-reschedule"
                                                disabled={!canReschedule || isCancelling || isRefunding}
                                                onClick={() => setIsRescheduleOpen(true)}
                                            >
                                                Reschedule
                                            </button>

                                            {canCancel && (
                                                <button
                                                    type="button"
                                                    className="booking-details-cancel"
                                                    disabled={isCancelling}
                                                    onClick={() => {
                                                        if (isCancelling || !canCancel) return

                                                        setCancellationReason('')
                                                        setCancellationError('')
                                                        setIsCancelConfirmationOpen(true)
                                                    }}
                                                >
                                                    Cancel booking
                                                </button>
                                            )}

                                            {canReportIssue && (
                                                <button
                                                    type="button"
                                                    className="booking-details-report"
                                                    disabled={isReporting}
                                                    onClick={() => {
                                                        if (isReporting || !canReportIssue) return

                                                        setReportError('')
                                                        setIssueType('OTHER')
                                                        setIssueDescription('')
                                                        setIsReportOpen(true)
                                                    }}
                                                >
                                                    Report a problem
                                                </button>
                                            )}
                                        </div>

                                </div>

                                <BookingFacts
                                    booking={booking}
                                    dateLabel={dateLabel}
                                    startTime={startTime}
                                    endTime={endTime}
                                    showBookingStatus
                                    paymentLabel="Payment status"
                                    paymentContent={isPaymentLoading ? (
                                        'Loading payment...'
                                    ) : paymentError ? (
                                        <span role="alert">{paymentError}</span>
                                    ) : paymentStatusLabel}
                                />

                                <BookingLessonInfo booking={booking} />

                                <BookingIssueSummary booking={booking} />

                                {canShowMeeting && <BookingMeetingCard meetLink={booking.meetLink} />}

                                {!isPaymentLoading && payment?.canRefund && (
                                    <div className="booking-dialog-actions">
                                        <button
                                            type="button"
                                            className="booking-dialog-secondary"
                                            disabled={isRefunding}
                                            onClick={() => {
                                                if (isPaymentLoading || isRefunding || !payment?.canRefund) {
                                                    return
                                                }

                                                setRefundError('')
                                                setIsRefundConfirmationOpen(true)
                                            }}
                                        >
                                            Refund
                                        </button>
                                    </div>
                                )}
                            </section>

                            <section className="booking-details-materials">
                                <h2>Notes &amp; Materials</h2>

                                {materialDownloadError && (
                                    <p className="booking-materials-error" role="alert">
                                        {materialDownloadError}
                                    </p>
                                )}

                                {materialsStatus === 'loading' && (
                                    <p role="status">Loading lesson materials...</p>
                                )}

                                {materialsStatus === 'error' && (
                                    <p className="booking-materials-error" role="alert">
                                        {materialsError}
                                    </p>
                                )}

                                {materialsStatus === 'success' && materials.length === 0 && (
                                    <p>Your tutor hasn’t added any materials for this lesson yet.</p>
                                )}

                                {materialsStatus === 'success' && materials.length > 0 && (
                                    <ul className="booking-materials-list">
                                        {materials.map((material) => (
                                            <li
                                                key={material.id}
                                                className="booking-material-item"
                                            >
                                                <h3>{material.title}</h3>

                                                {material.type === 'TEXT' && (
                                                    <p className="booking-material-text">
                                                        {material.content}
                                                    </p>
                                                )}

                                                {material.type === 'LINK' && (
                                                    <a
                                                        href={material.content}
                                                        target="_blank"
                                                        rel="noopener noreferrer"
                                                        className="booking-material-link"
                                                    >
                                                        {material.content}
                                                    </a>
                                                )}

                                                {material.type === 'FILE' && (
                                                    <div className="booking-material-file">
                                                        <p className="booking-material-filename">
                                                            {material.originalFileName || 'Lesson file'}
                                                        </p>

                                                        <button
                                                            type="button"
                                                            className="booking-material-download"
                                                            disabled={downloadingMaterialId !== null}
                                                            onClick={() => handleDownloadMaterial(material)}
                                                        >
                                                            {downloadingMaterialId === material.id
                                                                ? 'Downloading...'
                                                                : 'Download file'}

                                                        </button>
                                                    </div>
                                                )}
                                            </li>
                                        ))}
                                    </ul>
                                )}
                            </section>

                            <section
                                id="booking-review"
                                className="booking-details-review"
                            >
                                <h2>Review</h2>

                                {booking.status !== 'COMPLETED' ? (
                                    <p>
                                        You can leave a review after your lesson
                                        is confirmed as completed.
                                    </p>
                                ) : booking.reviewed ? (
                                    <div className="booking-saved-review">
                                        <h3>Your review</h3>

                                        {reviewError ? (
                                            <p className="booking-review-error" role="alert">
                                                {reviewError}
                                            </p>
                                        ) : savedReview ? (
                                            <BookingSavedReview review={savedReview} dateLabel={savedReviewDate} />
                                        ) : (
                                            <p role="status">Loading your review...</p>
                                        )}
                                    </div>
                                ) : (
                                    <form
                                        className="booking-review-form"
                                        onSubmit={handleSubmitReview}
                                        aria-busy={isSubmittingReview}
                                    >
                                        <fieldset
                                            className="booking-review-rating"
                                            disabled={isSubmittingReview}
                                        >
                                            <div className="booking-review-stars">
                                                {[1, 2, 3, 4, 5].map((value) => (
                                                    <label
                                                        key={value}
                                                        className="booking-review-star"
                                                        data-active={value <= reviewRating}
                                                    >
                                                        <input
                                                            type="radio"
                                                            name="review-rating"
                                                            value={value}
                                                            checked={reviewRating === value}
                                                            onChange={() => setReviewRating(value)}
                                                            aria-label={`${value} out of 5 stars`}
                                                        />

                                                        <Star
                                                            size={28}
                                                            aria-hidden="true"
                                                            fill={
                                                                value <= reviewRating
                                                                    ? 'currentColor'
                                                                    : 'none'
                                                            }
                                                        />
                                                    </label>
                                                ))}
                                            </div>
                                        </fieldset>
                                        <div className="booking-review-comment">
                                            <label htmlFor="review-comment">
                                                Your review (optional)
                                            </label>

                                            <textarea
                                                id="review-comment"
                                                name="review-comment"
                                                rows={5}
                                                maxLength={1000}
                                                placeholder="Share your experience with this tutor..."
                                                value={reviewComment}
                                                disabled={isSubmittingReview}
                                                onChange={(event) =>
                                                    setReviewComment(event.target.value)
                                                }
                                                aria-describedby="review-comment-count"
                                            />

                                            <p
                                                id="review-comment-count"
                                                className="booking-review-counter"
                                            >
                                                {reviewComment.length} / 1000
                                            </p>
                                        </div>

                                        {reviewError && (
                                            <p className="booking-review-error" role="alert">
                                                {reviewError}
                                            </p>
                                        )}

                                        <div className="booking-review-actions">
                                            <button
                                                type="submit"
                                                className="booking-review-submit"
                                                disabled={isSubmittingReview || reviewRating === 0}
                                            >
                                                {isSubmittingReview ? 'Submitting...' : 'Submit review'}
                                            </button>
                                        </div>
                                    </form>
                                )}
                            </section>
                        </>
                    )}
                </div>
            </main>

            {isReportOpen && booking && (
                <BookingDialog
                    title="Report a problem"
                    isBusy={isReporting}
                    onClose={() => setIsReportOpen(false)}
                >
                    <form
                        className="booking-issue-form"
                        onSubmit={handleReportIssue}
                        aria-busy={isReporting}
                    >
                        <p className="booking-dialog-description">
                            Tell us what happened with your lesson.
                            Reporting a problem does not automatically cancel
                            the booking or issue a refund.
                        </p>

                        <div className="booking-issue-field">
                            <label htmlFor="booking-issue-type">
                                Reason
                            </label>

                            <select
                                id="booking-issue-type"
                                value={issueType}
                                disabled={isReporting}
                                onChange={(event) => setIssueType(event.target.value)}
                            >
                                <option value="TUTOR_DID_NOT_ATTEND">
                                    Tutor did not attend
                                </option>

                                <option value="TECHNICAL_PROBLEM">
                                    Technical problem
                                </option>

                                <option value="OTHER">
                                    Other problem
                                </option>
                            </select>
                        </div>

                        <div className="booking-issue-field">
                            <label htmlFor="booking-issue-description">
                                Description (required)
                            </label>

                            <textarea
                                id="booking-issue-description"
                                rows={5}
                                maxLength={1000}
                                placeholder="Describe what happened..."
                                value={issueDescription}
                                required
                                disabled={isReporting}
                                onChange={(event) =>
                                    setIssueDescription(event.target.value)
                                }
                            />
                        </div>

                        {reportError && (
                            <p className="booking-dialog-error" role="alert">
                                {reportError}
                            </p>
                        )}

                        <div className="booking-dialog-actions">
                            <button
                                type="button"
                                className="booking-dialog-secondary"
                                disabled={isReporting}
                                onClick={() => setIsReportOpen(false)}
                            >
                                Back
                            </button>

                            <button
                                type="submit"
                                className="booking-dialog-primary"
                                disabled={isReporting || !canReportIssue}
                            >
                                {isReporting ? 'Sending...' : 'Submit report'}
                            </button>
                        </div>
                    </form>
                </BookingDialog>
            )}

            {isCancelConfirmationOpen && (
                <BookingDialog
                    title="Cancel booking?"
                    isBusy={isCancelling}
                    onClose={() => setIsCancelConfirmationOpen(false)}
                >
                    <div className="booking-cancellation">
                        <p className="booking-dialog-description">
                            Are you sure you want to cancel this lesson?
                        </p>

                        <label htmlFor="cancellation-reason">
                            Reason for cancellation (optional)
                        </label>

                        <textarea
                            id="cancellation-reason"
                            rows={3}
                            maxLength={1000}
                            placeholder="Tell us why you are cancelling..."
                            value={cancellationReason}
                            disabled={isCancelling}
                            onChange={(event) =>
                                setCancellationReason(event.target.value)
                            }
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
                            disabled={isCancelling}
                            onClick={() => setIsCancelConfirmationOpen(false)}
                        >
                            Back
                        </button>

                        <button
                            type="button"
                            className="booking-dialog-primary"
                            disabled={isCancelling || !canCancel}
                            onClick={handleConfirmCancellation}
                        >
                            {isCancelling ? 'Cancelling...' : 'Confirm cancellation'}
                        </button>
                    </div>
                </BookingDialog>
            )}

            {isRefundConfirmationOpen && payment && (
                <BookingDialog
                    title="Confirm refund"
                    isBusy={isRefunding}
                    onClose={() => setIsRefundConfirmationOpen(false)}
                >
                    <p className="booking-dialog-description">
                        This is a demo refund. No real money will be transferred.
                        After confirmation, this payment cannot be used to
                        reschedule the lesson.
                    </p>

                    <div className="booking-review-total">
                        <span>Refund amount</span>
                        <strong>{paymentAmountLabel}</strong>
                    </div>

                    {refundError && (
                        <p className="booking-dialog-error" role="alert">
                            {refundError}
                        </p>
                    )}

                    <div className="booking-dialog-actions">
                        <button
                            type="button"
                            className="booking-dialog-secondary"
                            disabled={isRefunding}
                            onClick={() => setIsRefundConfirmationOpen(false)}
                        >
                            Back
                        </button>

                        <button
                            type="button"
                            className="booking-dialog-primary"
                            disabled={isRefunding || !payment.canRefund}
                            onClick={handleConfirmRefund}
                        >
                            {isRefunding ? 'Refunding...' : 'Confirm refund'}
                        </button>
                    </div>
                </BookingDialog>
            )}

            {isRescheduleOpen && booking && (
                <RescheduleBookingDialog
                    booking={booking}
                    onClose={() => setIsRescheduleOpen(false)}
                    onRescheduled={handleBookingRescheduled}
                />
            )}

            <Footer />
        </>
    )
}

export default BookingDetailsPage
