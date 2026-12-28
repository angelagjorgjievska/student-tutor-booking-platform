import { Link, useParams } from 'react-router-dom'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import useTutor from '../../tutors/hooks/useTutor.js'
import BookingTutorInfo from '../components/BookingTutorInfo.jsx';
import './BookingPage.css'
import { useEffect, useState } from "react";
import BookingSubjectSelector from "../components/BookingSubjectSelector.jsx";
import { formatCurrency } from "../../../shared/utils/formatters.js";
import useTutorCalendar from '../../availability/hooks/useTutorCalendar.js'
import BookingCalendar from '../../availability/components/BookingCalendar.jsx'
import BookingTimeSlots from "../components/BookingTimeSlots.jsx";
import { getSession } from "../../../shared/utils/session.js";
import BookingDialog from "../../../shared/components/BookingDialog.jsx";
import BookingReviewSummary from "../components/BookingReviewSummary.jsx";
import { createBooking, holdSlot, releaseSlotHold, } from "../api/bookingApi.js";
import BookingSuccessSummary from '../components/BookingSuccessSummary.jsx'
import { Check } from 'lucide-react'
import DemoPaymentForm from '../../payments/components/DemoPaymentForm.jsx'



function BookingPage() {
    const { userId } = useParams()
    const { tutor, status } = useTutor(userId)
    const [selectedSubjectId, setSelectedSubjectId] = useState(null)
    const [selectedDate, setSelectedDate ] = useState(null)
    const [selectedSlotId, setSelectedSlotId] = useState(null)
    const [notes, setNotes] = useState('')
    const [isReviewOpen, setIsReviewOpen] = useState(false)
    const [isCreating, setIsCreating] = useState(false)
    const [createdBooking, setCreatedBooking] = useState(null)
    const [bookingError, setBookingError] = useState('')
    const [isPaymentStep, setIsPaymentStep] = useState(false)
    const [isHoldingSlot, setIsHoldingSlot] = useState(false)
    const [slotHold, setSlotHold] = useState(null)
    const [isReleasingSlot, setIsReleasingSlot] = useState(false)
    const [holdNow, setHoldNow] = useState(() => Date.now())

    useEffect(() => {
        if (!isReviewOpen || !slotHold || createdBooking) return

        const intervalId = window.setInterval(() => {
            setHoldNow(Date.now())
        }, 1000)

        return () => {
            window.clearInterval(intervalId)
        }
    }, [isReviewOpen, slotHold, createdBooking])

    const holdSecondsLeft = slotHold
        ? Math.max(
            0,
            Math.ceil(
                (new Date(slotHold.heldUntil).getTime() - holdNow) / 1000
            )
        )
        : 0

    const isHoldExpired = slotHold !== null && holdSecondsLeft === 0

    const dialogError = isHoldExpired && !isCreating && !createdBooking
        ? 'Your slot hold has expired. Please go back and review your booking again.'
        : bookingError

    const holdMinutes = Math.floor(holdSecondsLeft / 60)

    const holdSeconds = String(holdSecondsLeft % 60).padStart(2, '0')

    const selectedSubject = (tutor?.subjects ?? []).find(
        (subject) => subject.subjectId === selectedSubjectId
    )

    const [calendarMonth, setCalendarMonth] = useState(() => {
        const today = new Date()

        return new Date(
            today.getFullYear(),
            today.getMonth(),
            1
        )
    })

    const {
        slots,
        status: calendarStatus,
        reload: reloadCalendar,
    } = useTutorCalendar(tutor?.id, calendarMonth)

    const now = new Date()

    const hasAvailableSlots = slots.some((slot) => {
        const start = new Date(slot.start)
        const duration = (new Date(slot.end) - start) / 60000
        return !slot.booked && start > now && duration === 60
    })

    const daySlots = calendarStatus === 'success'
        ? slots.filter((slot) => {
            const start = new Date(slot.start)
            const end = new Date(slot.end)
            const duration = (end - start) / 60000

            return (
                slot.start.slice(0, 10) === selectedDate &&
                duration === 60 &&
                (slot.booked || start > now)
            )
        })
        : []

    const selectedSlot = daySlots.find(
        (slot) => slot.id === selectedSlotId && !slot.booked
    )

    function handleMonthChange(offset) {
        setSelectedDate(null)
        setSelectedSlotId(null)
        setCalendarMonth((previous) => {
            return new Date(
                previous.getFullYear(),
                previous.getMonth() + offset,
                1
            )
        })
    }

    function handleDateChange(date) {
        setSelectedDate(date)
        setSelectedSlotId(null)
    }

    const session = getSession()

    const canBook = session?.user?.role === 'STUDENT'

    async function handleReviewBooking(event) {
        event.preventDefault()

        if (isHoldingSlot || isReleasingSlot || isCreating || isReviewOpen) return

        const currentSession = getSession()

        if (currentSession?.user?.role !== 'STUDENT') return
        if (!selectedSubject || !selectedSlot) return
        if (!notes.trim() || notes.length > 250) return

        setIsHoldingSlot(true)
        setBookingError('')
        setCreatedBooking(null)
        setIsPaymentStep(false)

        try {
            const hold = await holdSlot(selectedSlot.id)

            if (!hold?.heldUntil || hold.slotId !== selectedSlot.id) {
                throw new Error('Unable to confirm the slot hold. Please try again.')
            }

            setHoldNow(new Date().getTime())
            setSlotHold(hold)
            setIsReviewOpen(true)
        } catch (error) {
            setBookingError(
                error.code === 'ERR_NETWORK'
                    ? 'Unable to hold the slot. Please check your connection.'
                    : error.message
            )

            if (error.status === 409 || error.status === 404) {
                setSelectedSlotId(null)
                reloadCalendar()
            }
        } finally {
            setIsHoldingSlot(false)
        }
    }

    async function handleCloseReview() {
        if (isCreating || isReleasingSlot) return

        setIsReviewOpen(false)
        setIsPaymentStep(false)
        setBookingError('')

        if (!slotHold || createdBooking) {
            setSlotHold(null)
            return
        }

        setIsReleasingSlot(true)

        try {
            await releaseSlotHold(slotHold.slotId)
        } catch (error) {
            setBookingError(
                error.code === 'ERR_NETWORK'
                    ? 'Unable to release the slot hold. Please check your connection.'
                    : error.message
            )
        } finally {
            setSlotHold(null)
            setIsReleasingSlot(false)
            reloadCalendar()
        }
    }

    async function handleCreateBooking(paymentToken) {
        if (isCreating || createdBooking) return

        if (
            !slotHold ||
            new Date(slotHold.heldUntil).getTime() <= new Date().getTime()
        ) {
            setBookingError(
                'Your slot hold has expired. Please go back and review your booking again.'
            )
            return
        }

        if (
            !selectedSubject ||
            !selectedSlot ||
            !notes.trim() ||
            slotHold?.slotId !== selectedSlot.id
        ) {
            setBookingError('Please check your lesson details.')
            return
        }

        setIsCreating(true)
        setBookingError('')

        try {
            const data = await createBooking({
                slotId: selectedSlot.id,
                subjectId: selectedSubject.subjectId,
                topic: notes,
                paymentToken
            })

            setCreatedBooking({
                ...data,
                slot: selectedSlot,
                tutorName: `${tutor.name} ${tutor.surname}`
            })

            setSelectedSlotId(null)
            reloadCalendar()
        } catch (error) {
            setBookingError(
                error.code === 'ERR_NETWORK'
                    ? 'Unable to confirm the booking. Please check your connection.'
                    : error.message
            )

            if (error.status === 409) {
                setSelectedSlotId(null)
                reloadCalendar()
            }
        } finally {
            setIsCreating(false)
        }
    }

    return (
        <>
            <Header />

            <main className="page-shell booking-page">
                <Link
                    className="booking-back-link"
                    to={`/tutors/${userId}`}>
                    <span aria-hidden="true">← </span>
                    Back to profile
                </Link>
                {status === 'loading' && <p role="status">Loading tutor...</p>}
                {status === 'error' && <p role="alert">Unable to load tutor.</p>}
                {status === 'success' && (
                    <>
                        <div className="booking-heading">
                            <h1>
                                Book a session with {tutor.name} {tutor.surname}
                            </h1>
                            <p>
                                Choose a subject, pick a time, and confirm your session.
                            </p>
                        </div>

                        <form
                            className="booking-layout"
                            onSubmit={handleReviewBooking}
                        >
                            <fieldset
                                className="booking-main-card"
                                aria-label="Lesson selection"
                                disabled={isHoldingSlot || isReleasingSlot}
                            >
                                <BookingTutorInfo tutor={tutor} />

                                <BookingSubjectSelector
                                    subjects={tutor.subjects}
                                    selectedSubjectId={selectedSubjectId}
                                    onSubjectChange={setSelectedSubjectId}
                                />

                                <BookingCalendar
                                    month={calendarMonth}
                                    onMonthChange={handleMonthChange}
                                    slots={calendarStatus === 'success' ? slots : []}
                                    selectedDate={selectedDate}
                                    onDateChange={handleDateChange}
                                />

                                {calendarStatus === 'success' && !hasAvailableSlots && (
                                    <p className="booking-calendar-empty" role="status">
                                        No available slots this month.
                                    </p>
                                )}

                                {selectedDate && calendarStatus === 'success' && (
                                    <BookingTimeSlots
                                        selectedDate={selectedDate}
                                        slots={daySlots}
                                        selectedSlotId={selectedSlotId}
                                        onSlotChange={setSelectedSlotId}
                                    />
                                )}

                                {calendarStatus === 'loading' && (
                                    <p role="status">Loading available dates...</p>
                                )}

                                {calendarStatus === 'error' && (
                                    <div role="alert">
                                        <p>Unable to load available dates.</p>
                                        <button type="button" onClick={reloadCalendar}>
                                            Try again
                                        </button>
                                    </div>
                                )}


                            <div className="booking-notes">
                                <label htmlFor="booking-notes">
                                    Lesson topic (required)
                                </label>
                                <div className="booking-notes-input">
                                    <textarea
                                        id="booking-notes"
                                        name="topic"
                                        placeholder="What would you like to work on? E.g. Newton’s laws."
                                        rows={3}
                                        maxLength={250}
                                        required
                                        value={notes}
                                        onChange={(event) => {
                                            const value = event.target.value

                                            setNotes(value)

                                            event.target.setCustomValidity(
                                                value.trim() === ''
                                                    ? 'Please enter a lesson topic.'
                                                    : ''
                                            )
                                        }}
                                        aria-describedby="booking-notes-count"
                                    />

                                    <span
                                        id="booking-notes-count"
                                        className="booking-notes-count"
                                    >
                                        {notes.length} / 250
                                    </span>
                                </div>
                            </div>

                            </fieldset>


                            <aside
                                className="booking-summary"
                                aria-labelledby="booking-summary-title"
                            >
                                <h2 id="booking-summary-title">
                                    Booking summary
                                </h2>

                                <BookingTutorInfo tutor={tutor} />

                                <dl className="booking-summary-details">
                                    <div>
                                        <dt>Subject</dt>
                                        <dd>
                                            {selectedSubject?.subjectName ?? 'Choose a subject'}
                                        </dd>
                                    </div>
                                    <div>
                                        <dt>Date</dt>
                                        <dd>
                                            {selectedDate
                                                ? new Intl.DateTimeFormat('en-US', {
                                                    weekday: 'short',
                                                    month: 'short',
                                                    day: 'numeric',
                                                    year: 'numeric',
                                                }).format(new Date(`${selectedDate}T00:00:00`))
                                                : 'Choose a date'}
                                        </dd>
                                    </div>

                                    <div>
                                        <dt>Time</dt>
                                        <dd>
                                            {selectedSlot
                                                ? selectedSlot.start.slice(11, 16)
                                                : 'Choose a time'}
                                        </dd>
                                    </div>

                                    <div>
                                        <dt>Duration</dt>
                                        <dd>60 min</dd>
                                    </div>
                                </dl>

                                <div className="booking-summary-total">
                                    <span>Total</span>

                                    <strong>
                                        {selectedSubject?.price != null
                                            ? formatCurrency(selectedSubject.price)
                                            : '—'}
                                    </strong>
                                </div>

                                <button
                                    className="booking-confirm-button"
                                    type="submit"
                                    disabled={
                                        !canBook ||
                                        !selectedSubject ||
                                        !selectedSlot ||
                                        isHoldingSlot ||
                                        isReleasingSlot
                                    }
                                >
                                    {isHoldingSlot
                                        ? 'Checking availability...'
                                        : isReleasingSlot
                                            ? 'Releasing slot...'
                                            : 'Review booking'}
                                </button>

                                {bookingError && !isReviewOpen && (
                                    <p className="booking-dialog-error" role="alert">
                                        {bookingError}
                                    </p>
                                )}

                                {!session && (
                                    <p className="booking-summary-note">
                                        <Link
                                            to="/login"
                                            state={{ from: `/tutors/${userId}/book`}}
                                        >
                                            Sign in
                                        </Link>
                                        {' '}to book a lesson.
                                    </p>
                                )}

                                {session && !canBook && (
                                    <p className="booking-summary-note" role="alert">
                                        Only student accounts can book lessons.
                                    </p>
                                )}

                                <p className="booking-summary-note">
                                    Select a subject and an available time to continue.
                                </p>

                            </aside>
                        </form>
                    </>


                )}
            </main>

            {isReviewOpen && (
                <BookingDialog
                    title={
                        createdBooking ? (
                            <span className="booking-success-title">
                                <span
                                    className="booking-success-icon"
                                    aria-hidden="true"
                                >
                                    <Check size={20} />
                                </span>

                                <span>Booking reserved</span>
                            </span>
                        ) : dialogError ? (
                            'Unable to confirm booking'
                        ) : isPaymentStep ? (
                            'Demo payment'
                        ) : (
                            'Confirm your booking'
                        )
                    }
                    isBusy={isCreating}
                    onClose={handleCloseReview}
                >
                    {!createdBooking && slotHold && !isCreating && !dialogError && (
                        <p className="booking-hold-notice">
                            This slot is held for you for{' '}
                            <strong>
                                {holdMinutes}:{holdSeconds}
                            </strong>
                        </p>
                    )}

                    {!createdBooking && !dialogError && !isPaymentStep && (
                        <>
                            <BookingReviewSummary
                                tutor={tutor}
                                subject={selectedSubject}
                                slot={selectedSlot}
                                topic={notes.trim()}
                            />

                            {isCreating && (
                                <p role="status">
                                    Creating your booking...
                                </p>
                            )}

                            <div className="booking-dialog-actions">
                                <button
                                    className="booking-dialog-secondary"
                                    type="button"
                                    disabled={isCreating}
                                    onClick={handleCloseReview}
                                >
                                    Cancel
                                </button>

                                <button
                                    className="booking-dialog-primary"
                                    type="button"
                                    disabled={isCreating}
                                    onClick={() => setIsPaymentStep(true)}
                                >
                                    {isCreating ? 'Creating...' : 'Create booking'}
                                </button>
                            </div>
                        </>
                    )}

                    {isPaymentStep && !createdBooking && !dialogError && (
                        <DemoPaymentForm
                            amount={selectedSubject.price}
                            isBusy={isCreating}
                            onPay={handleCreateBooking}
                            onCancel={handleCloseReview}
                        />
                    )}

                    {createdBooking && (
                        <BookingSuccessSummary
                            booking={createdBooking}
                            tutorUserId={userId}
                        />
                    )}

                    {dialogError && (
                        <>
                            <p className="booking-dialog-error" role="alert">
                                {dialogError}
                            </p>

                            <div className="booking-dialog-actions">
                                <button
                                    className="booking-dialog-secondary"
                                    type="button"
                                    onClick={handleCloseReview}
                                >
                                    Back to selection
                                </button>
                                {isPaymentStep && selectedSubject && selectedSlot && !isHoldExpired && (
                                    <button
                                        className="booking-dialog-primary"
                                        type="button"
                                        disabled={isCreating}
                                        onClick={() => setBookingError('')}
                                    >
                                        Try again
                                    </button>
                                )}
                            </div>
                        </>
                    )}
                </BookingDialog>
            )}

            <Footer />
        </>
    )
}

export default BookingPage
