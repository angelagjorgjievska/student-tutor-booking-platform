import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import TutorSidebar from '../../../shared/layout/TutorSidebar.jsx'
import { useEffect, useState } from 'react'
import { getSession } from '../../../shared/utils/session.js'
import { getGoogleMeetConnectionStatus } from '../../google-meet/api/googleMeetApi.js'
import useMyTutorProfile from '../../tutors/hooks/useMyTutorProfile.js'
import useTutorCalendar from '../hooks/useTutorCalendar.js'
import '../../dashboard/pages/StudentDashboardPage.css'
import BookingCalendar from '../components/BookingCalendar.jsx'
import TutorAvailabilityDay from '../components/TutorAvailabilityDay.jsx'
import { formatLocalDate } from '../utils/availability.js'
import '../../bookings/pages/BookingPage.css'
import './TutorAvailabilityPage.css'
import { createAvailabilitySlot, withdrawAvailabilitySlot } from '../api/availabilityApi.js'
import AddAvailabilitySlotDialog from '../components/AddAvailabilitySlotDialog.jsx'
import RemoveAvailabilitySlotDialog from '../components/RemoveAvailabilitySlotDialog.jsx'
import { Link } from 'react-router-dom'
import TutorSlotHistoryDialog from '../components/TutorSlotHistoryDialog.jsx'

function TutorAvailabilityPage() {
    const token = getSession()?.token
    const [googleStatus, setGoogleStatus] = useState('loading')

    useEffect(() => {
        if (!token) return

        const controller = new AbortController()

        getGoogleMeetConnectionStatus(token, controller.signal)
            .then(({ connected }) => {
                if (controller.signal.aborted) return

                setGoogleStatus(connected ? 'connected' : 'disconnected')
            })
            .catch(() => {
                if (controller.signal.aborted) return

                setGoogleStatus('error')
            })

        return () => controller.abort()
    }, [token])

    const [month, setMonth] = useState(() => {
        const today = new Date()

        return new Date(today.getFullYear(), today.getMonth(), 1)
    })

    const [selectedDate, setSelectedDate] = useState(() =>
        formatLocalDate(new Date())
    )

    const [startTime, setStartTime] = useState('')
    const [isAddingSlot, setIsAddingSlot] = useState(false)
    const [slotError, setSlotError] = useState('')
    const [slotMessage, setSlotMessage] = useState('')
    const [isAddSlotOpen, setIsAddSlotOpen] = useState(false)
    const [slotDate, setSlotDate] = useState('')
    const [slotToRemove, setSlotToRemove] = useState(null)
    const [isRemovingSlot, setIsRemovingSlot] = useState(false)
    const [removeError, setRemoveError] = useState('')
    const [historySlot, setHistorySlot] = useState(null)

    const isBusy = isAddingSlot || isRemovingSlot

    const {
        profile,
        status: profileStatus,
        error: profileError,
    } = useMyTutorProfile()

    const {
        slots,
        status: calendarStatus,
        reload: reloadCalendar,
    } = useTutorCalendar(profile?.id, month, true)

    const daySlots = slots.filter(
        (slot) => slot.start.slice(0, 10) === selectedDate
    )

    const selectedDateLabel = new Intl.DateTimeFormat('en-US', {
        dateStyle: 'full',
    }).format(new Date(`${selectedDate}T12:00:00`))

    const now = new Date()

    const availableCount = daySlots.filter(
        (slot) => !slot.booked && new Date(slot.start) > now
    ).length

    const bookedCount = daySlots.filter(
        (slot) =>
            slot.bookingId != null &&
            slot.bookingStatus === 'BOOKED'
    ).length

    const previewEndDate = slotDate && startTime
        ? new Date(`${slotDate}T${startTime}:00`)
        : null

    if (previewEndDate) {
        previewEndDate.setHours(previewEndDate.getHours() + 1)
    }

    const endTime = previewEndDate
        ? previewEndDate.toTimeString().slice(0, 5)
        : ''

    function handleDateChange(date) {
        if (isBusy) return

        setSelectedDate(date)
        setStartTime('')
        setSlotError('')
        setSlotMessage('')
    }

    async function handleAddSlot(event) {
        event.preventDefault()

        if (isBusy) return

        setSlotError('')
        setSlotMessage('')

        const startDate = new Date(`${slotDate}T${startTime}:00`)

        if (
            Number.isNaN(startDate.getTime()) ||
            startDate <= new Date()
        ) {
            setSlotError('Choose a start time in the future.')
            return
        }

        const endDate = new Date(startDate)
        endDate.setHours(endDate.getHours() + 1)

        const start = `${slotDate}T${startTime}:00`

        const end =
            `${formatLocalDate(endDate)}T` +
            endDate.toTimeString().slice(0, 8)

        setIsAddingSlot(true)

        try {
            await createAvailabilitySlot({ start, end })

            setSelectedDate(slotDate)
            setMonth(
                new Date(startDate.getFullYear(), startDate.getMonth(), 1)
            )
            setIsAddSlotOpen(false)
            setStartTime('')
            setSlotMessage('Time slot added successfully.')
            reloadCalendar()
        } catch (error) {
            setSlotError(error.message || 'Unable to add this time slot.')
        } finally {
            setIsAddingSlot(false)
        }
    }

    function handleMonthChange(direction) {
        if (isBusy) return

        const nextMonth = new Date(
            month.getFullYear(),
            month.getMonth() + direction,
            1
        )

        setMonth(nextMonth)
        handleDateChange(formatLocalDate(nextMonth))
    }

    function handleOpenAddSlot() {
        const today = formatLocalDate(new Date())

        setSlotDate(selectedDate < today ? today : selectedDate)
        setStartTime('')
        setSlotError('')
        setSlotMessage('')
        setIsAddSlotOpen(true)
    }

    function handleCloseAddSlot() {
        if (isAddingSlot) return

        setIsAddSlotOpen(false)
    }

    function handleOpenRemoveSlot(slot) {
        if (isBusy) return

        setRemoveError('')
        setSlotMessage('')
        setSlotToRemove(slot)
    }

    function handleCloseRemoveSlot() {
        if (isRemovingSlot) return

        setSlotToRemove(null)
    }

    async function handleRemoveSlot() {
        if (isBusy || !slotToRemove) return

        setRemoveError('')
        setIsRemovingSlot(true)

        try {
            await withdrawAvailabilitySlot(slotToRemove.id)

            setSlotToRemove(null)
            setSlotMessage('Time slot removed successfully.')
            reloadCalendar()
        } catch (error) {
            setRemoveError(
                error.message || 'Unable to remove this time slot.'
            )
        } finally {
            setIsRemovingSlot(false)
        }
    }

    return (
        <>
            <Header />

            <main className="page-shell student-dashboard-page">
                <TutorSidebar />

                <div className="student-dashboard-content">
                    <div className="student-dashboard-heading tutor-availability-heading">
                        <div>
                            <h1>Availability</h1>
                            <p>Manage the times students can book with you.</p>
                        </div>

                        {profile && googleStatus === 'connected' && (
                            <button
                                type="button"
                                className="tutor-availability-add-button is-primary"
                                onClick={handleOpenAddSlot}
                            >
                                + Add time slot
                            </button>
                        )}

                        {profile && googleStatus === 'disconnected' && (
                            <Link
                                to="/tutor/settings"
                                className="tutor-availability-add-button is-primary"
                            >
                                Connect Google account
                            </Link>
                        )}

                        {profile && googleStatus === 'error' && (
                            <p role="alert">Unable to check your Google account connection.</p>
                        )}
                    </div>

                    {slotMessage && (
                        <p role="status">{slotMessage}</p>
                    )}

                    {profileStatus === 'loading' && (
                        <p role="status">Loading your profile...</p>
                    )}

                    {profileStatus === 'error' && (
                        <p role="alert">{profileError}</p>
                    )}

                    {profileStatus === 'success' && !profile && (
                        <p>Create your tutor profile to manage your availability.</p>
                    )}

                    {profileStatus === 'success' && profile && (
                        <>
                            {calendarStatus === 'loading' && (
                                <p role="status">Loading your availability...</p>
                            )}

                            {calendarStatus === 'error' && (
                                <p role="alert">
                                    Unable to load your availability. Please try again.
                                </p>
                            )}

                            {calendarStatus === 'success' && (
                                <div className="tutor-availability-layout">
                                    <BookingCalendar
                                        month={month}
                                        onMonthChange={handleMonthChange}
                                        slots={slots}
                                        selectedDate={selectedDate}
                                        onDateChange={handleDateChange}
                                        mode="availability"
                                    />

                                    <TutorAvailabilityDay
                                        daySlots={daySlots}
                                        selectedDateLabel={selectedDateLabel}
                                        now={now}
                                        availableCount={availableCount}
                                        bookedCount={bookedCount}
                                        isBusy={isBusy}
                                        onHistory={setHistorySlot}
                                        onRemove={handleOpenRemoveSlot}
                                    />
                                </div>
                            )}
                        </>
                    )}
                </div>
            </main>

            {isAddSlotOpen && (
                <AddAvailabilitySlotDialog
                    onClose={handleCloseAddSlot}
                    onSubmit={handleAddSlot}
                    isAddingSlot={isAddingSlot}
                    slotDate={slotDate}
                    startTime={startTime}
                    endTime={endTime}
                    previewEndDate={previewEndDate}
                    slotError={slotError}
                    onDateChange={(date) => { setSlotDate(date); setSlotError('') }}
                    onStartTimeChange={(time) => { setStartTime(time); setSlotError('') }}
                />
            )}

            {slotToRemove && (
                <RemoveAvailabilitySlotDialog
                    slotToRemove={slotToRemove}
                    selectedDateLabel={selectedDateLabel}
                    removeError={removeError}
                    isRemovingSlot={isRemovingSlot}
                    onClose={handleCloseRemoveSlot}
                    onRemove={handleRemoveSlot}
                />
            )}

            {historySlot && (
                <TutorSlotHistoryDialog
                    key={historySlot.id}
                    slot={historySlot}
                    onClose={() => setHistorySlot(null)}
                />
            )}

            <Footer />
        </>
    )
}



export default TutorAvailabilityPage
