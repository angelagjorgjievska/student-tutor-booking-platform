import { useState, useEffect } from 'react'
import BookingDialog from '../../../shared/components/BookingDialog.jsx'
import BookingCalendar from '../../availability/components/BookingCalendar.jsx'
import BookingTimeSlots from './BookingTimeSlots.jsx'
import useTutorCalendar from '../../availability/hooks/useTutorCalendar.js'
import { holdSlot, releaseSlotHold, rescheduleBooking} from "../api/bookingApi.js";
import '../pages/BookingPage.css'

function RescheduleBookingDialog({ booking, onClose, onRescheduled }){
    const [selectedDate, setSelectedDate] = useState(null)
    const [selectedSlotId, setSelectedSlotId] = useState(null)
    const [reviewSlot, setReviewSlot] = useState(null)
    const [slotHold, setSlotHold] = useState(null)
    const [isHoldingSlot, setIsHoldingSlot] = useState(false)
    const [isReleasingSlot, setIsReleasingSlot] = useState(false)
    const [rescheduleError, setRescheduleError] = useState('')
    const [holdNow, setHoldNow] = useState(() => Date.now())
    const [isRescheduling, setIsRescheduling] = useState(false)

    const isBusy = isHoldingSlot || isReleasingSlot || isRescheduling

    const [calendarMonth, setCalendarMonth] = useState(() => {
        const today = new Date()

        return new Date(
            today.getFullYear(),
            today.getMonth(),
            1
        )
    })

    useEffect(() => {
        if(!slotHold) return

        const intervalId = window.setInterval(() => {
            setHoldNow(Date.now())
        }, 1000)

        return () => {
            window.clearInterval(intervalId)
        }

    }, [slotHold]);

    const holdSecondsLeft = slotHold
        ? Math.max(0,
            Math.ceil((new Date(slotHold.heldUntil).getTime() - holdNow) / 1000)) : 0

    const isHoldExpired = slotHold !== null && holdSecondsLeft === 0

    const holdMinutes = String(Math.floor(holdSecondsLeft / 60)).padStart(2, '0')

    const holdSeconds = String(holdSecondsLeft % 60).padStart(2, '0')

    const {
        slots,
        status: calendarStatus,
        reload: reloadCalendar,
    } = useTutorCalendar(booking.tutorId, calendarMonth)

    const now = new Date()

    const calendarSlots = calendarStatus === 'success'
        ? slots.filter((slot) => {
            const start = new Date(slot.start)
            const end = new Date(slot.end)

            return (
                slot.id !== booking.slotId && start > now && (end - start) / 60000 === 60
            )
        })
        : []

    const daySlots = calendarSlots.filter(
        (slot) => slot.start.slice(0,10) === selectedDate
    )

    const selectedSlot = daySlots.find(
        (slot) => slot.id === selectedSlotId && !slot.booked
    )

    function handleMonthChange(offset) {
        setSelectedDate(null)
        setSelectedSlotId(null)

        setCalendarMonth((previous) =>
            new Date(
                previous.getFullYear(),
                previous.getMonth() + offset,
                1
            )
        )
    }

    function handleDateChange(date) {
        setSelectedDate(date)
        setSelectedSlotId(null)
    }

    async function handleReviewReschedule() {
        if (isBusy || reviewSlot || !selectedSlot) return

        setRescheduleError('')
        setIsHoldingSlot(true)

        try {
            const hold = await holdSlot(selectedSlot.id)

            if (!hold?.heldUntil || hold.slotId !== selectedSlot.id) {
                throw new Error('Unable to confirm the slot hold. Please try again.')
            }

            setHoldNow(Date.now())
            setSlotHold(hold)
            setReviewSlot(selectedSlot)

        } catch (error) {
            setRescheduleError(error.message || 'Unable to hold the selected slot.')

            if (error.status === 409 || error.status === 404) {
                setSelectedSlotId(null)
                reloadCalendar()
            }
        } finally {
            setIsHoldingSlot(false)
        }
    }

    async function handleLeaveReview(closeDialog = false) {
        if (isBusy) return

        setRescheduleError('')
        setIsReleasingSlot(true)

        try{
            if(slotHold){
                await releaseSlotHold(slotHold.slotId)
            }

            setSlotHold(null)
            setReviewSlot(null)
            setSelectedSlotId(null)

            if(closeDialog) {
                onClose()
            } else {
                reloadCalendar()
            }
        } catch (error) {
            setRescheduleError(error.message || 'Unable to release the slot hold.')
        } finally {
            setIsReleasingSlot(false)
        }
    }

    async function handleConfirmReschedule() {
        if (isBusy || !reviewSlot || !slotHold) return

        setRescheduleError('')

        if (
            slotHold.slotId !== reviewSlot.id ||
            new Date(slotHold.heldUntil).getTime() <= Date.now()
        ) {
            setHoldNow(Date.now())
            setRescheduleError(
                'Your slot hold is no longer valid. Go back and select the slot again.'
            )
            return
        }

        setIsRescheduling(true)

        try {
            const updatedBooking = await rescheduleBooking(
                booking.id,
                reviewSlot.id
            )

            setSlotHold(null)
            onRescheduled(updatedBooking)
        } catch (error) {
            setRescheduleError(
                error.message || 'Unable to reschedule your booking.'
            )
        } finally {
            setIsRescheduling(false)
        }
    }


    function formatLessonTime(start, end) {
        const dateLabel = new Intl.DateTimeFormat('en-US', {
            weekday: 'short',
            month: 'short',
            day: 'numeric',
            year: 'numeric',
        }).format(new Date(start))

        return `${dateLabel} · ${start.slice(11, 16)}–${end.slice(11, 16)}`
    }

    return (
        <BookingDialog
            title={reviewSlot ? 'Review reschedule' : 'Reschedule lesson'}
            onClose={() => handleLeaveReview(true)}
            isBusy={isBusy}
        >
            {reviewSlot && slotHold && (
                <p className="booking-hold-notice">
                    {isHoldExpired ? (
                        'Your slot hold has expired. Go back and select the slot again.'
                    ) : (
                        <>
                            Slot held for{' '}
                            <strong>{holdMinutes}:{holdSeconds}</strong>
                        </>
                    )}
                </p>
            )}

            <p className="booking-dialog-description">
                Reschedule your <strong>{booking.subjectName}</strong> lesson
                with <strong>{booking.tutorName}</strong> . Your existing payment will
                be used.
            </p>

            {!reviewSlot && (
                <fieldset
                    className="booking-reschedule-selection"
                    aria-label="Choose a new lesson time"
                    disabled={isBusy}
                >
                    <BookingCalendar
                        month={calendarMonth}
                        onMonthChange={handleMonthChange}
                        slots={calendarSlots}
                        selectedDate={selectedDate}
                        onDateChange={handleDateChange}
                    />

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
                        <p role="alert">Unable to load available dates.</p>
                    )}
                </fieldset>
            )}

            {reviewSlot && (
                <dl className="booking-review-details booking-reschedule-review">
                    <div>
                        <dt>Previous time</dt>
                        <dd>
                            {formatLessonTime(
                                booking.startTime,
                                booking.endTime
                            )}
                        </dd>
                    </div>

                    <div>
                        <dt>New time</dt>
                        <dd>
                            {formatLessonTime(
                                reviewSlot.start,
                                reviewSlot.end
                            )}
                        </dd>
                    </div>

                    <div>
                        <dt>Payment</dt>
                        <dd>Existing payment — no additional charge</dd>
                    </div>
                </dl>
            )}

            {rescheduleError && (
                <p className="booking-dialog-error" role="alert">
                    {rescheduleError}
                </p>
            )}

            <div className="booking-dialog-actions">
                <button
                    type="button"
                    className="booking-dialog-secondary"
                    disabled={isBusy}
                    onClick={() => handleLeaveReview(!reviewSlot)}
                >
                    {isReleasingSlot ? 'Releasing slot...' : 'Back'}
                </button>

                {!reviewSlot && (
                    <button
                        type="button"
                        className="booking-dialog-primary"
                        disabled={!selectedSlot || isBusy}
                        onClick={handleReviewReschedule}
                    >
                        {isHoldingSlot ? 'Checking availability...' : 'Review reschedule'}
                    </button>
                )}

                {reviewSlot && (
                    <button
                        type="button"
                        className="booking-dialog-primary"
                        disabled={isBusy || isHoldExpired || !slotHold}
                        onClick={handleConfirmReschedule}
                    >
                        {isRescheduling
                            ? 'Rescheduling...'
                            : 'Confirm'}
                    </button>
                )

                }
            </div>
        </BookingDialog>
    )
}

export default RescheduleBookingDialog