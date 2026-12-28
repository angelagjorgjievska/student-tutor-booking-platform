import { useState } from 'react'
import BookingDialog from '../../../shared/components/BookingDialog.jsx'
import Pagination from '../../../shared/components/Pagination.jsx'
import useMyBookings from '../../bookings/hooks/useMyBookings.js'
import './ChooseMaterialLessonDialog.css'

const lessonCategories = [
    {
        value: 'UPCOMING',
        label: 'Upcoming',
        filter: 'UPCOMING',
        outcome: 'ALL',
    },
    {
        value: 'AWAITING_UPDATE',
        label: 'Awaiting outcome',
        filter: 'PAST',
        outcome: 'AWAITING_UPDATE',
    },
    {
        value: 'COMPLETED',
        label: 'Completed',
        filter: 'COMPLETED',
        outcome: 'ALL',
    },
]

function ChooseMaterialLessonDialog({ onClose, onSelect }) {
    const [category, setCategory] = useState('UPCOMING')
    const [page, setPage] = useState(0)

    const selectedCategory = lessonCategories.find(
        (option) => option.value === category
    )

    const { bookingsPage, status, error, reloadBookings } = useMyBookings(
        page,
        selectedCategory.filter,
        selectedCategory.outcome
    )

    const bookings = bookingsPage?.content ?? []
    const totalPages = bookingsPage?.totalPages ?? 0

    function handleCategoryChange(nextCategory) {
        if (nextCategory === category) return

        setCategory(nextCategory)
        setPage(0)
    }

    return (
        <BookingDialog
            title="Choose a lesson"
            onClose={onClose}
        >
            <div className="material-lesson-picker">
                <p className="booking-dialog-description">
                    Choose the lesson you want to share a note, link or file for.
                </p>

                <div
                    className="material-lesson-categories"
                    role="group"
                    aria-label="Lesson category"
                >
                    {lessonCategories.map((option) => (
                        <button
                            key={option.value}
                            type="button"
                            aria-pressed={category === option.value}
                            onClick={() => handleCategoryChange(option.value)}
                        >
                            {option.label}
                        </button>
                    ))}
                </div>

                {status === 'loading' && (
                    <p role="status">Loading lessons...</p>
                )}

                {status === 'error' && (
                    <div>
                        <p className="booking-dialog-error" role="alert">
                            {error?.message}
                        </p>

                        <button
                            type="button"
                            className="booking-dialog-secondary"
                            onClick={reloadBookings}
                        >
                            Try again
                        </button>
                    </div>
                )}

                {status === 'success' && (
                    bookings.length === 0 ? (
                        <p className="material-lesson-picker-empty">
                            No lessons in this category.
                            Try another category.
                        </p>
                    ) : (
                        <ul className="material-lesson-options">
                            {bookings.map((booking) => {
                                const dateLabel = new Intl.DateTimeFormat(
                                    'en-US',
                                    {
                                        weekday: 'short',
                                        month: 'short',
                                        day: 'numeric',
                                        year: 'numeric',
                                    }
                                ).format(new Date(booking.startTime))

                                return (
                                    <li key={booking.id}>
                                        <button
                                            type="button"
                                            className="material-lesson-option"
                                            onClick={() => onSelect(booking)}
                                        >
                                            <span className="material-lesson-option-info">
                                                <strong>
                                                    {booking.studentName}
                                                </strong>

                                                <span>{booking.subjectName}</span>

                                                <span>
                                                    {dateLabel}
                                                    {' · '}
                                                    {booking.startTime.slice(11, 16)}
                                                    –
                                                    {booking.endTime.slice(11, 16)}
                                                </span>
                                            </span>

                                            <span className="material-lesson-option-select">
                                                Select
                                            </span>
                                        </button>
                                    </li>
                                )
                            })}
                        </ul>
                    )
                )}

                {totalPages > 1 && (
                    <Pagination
                        page={page}
                        totalPages={totalPages}
                        onPageChange={setPage}
                        disabled={status !== 'success'}
                        label="Lesson selection pages"
                    />
                )}

                <div className="booking-dialog-actions">
                    <button
                        type="button"
                        className="booking-dialog-secondary"
                        onClick={onClose}
                    >
                        Back
                    </button>
                </div>
            </div>
        </BookingDialog>
    )
}

export default ChooseMaterialLessonDialog