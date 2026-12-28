import BookingDialog from '../../../shared/components/BookingDialog.jsx'
import { formatLocalDate } from '../utils/availability.js'

function AddAvailabilitySlotDialog({
    onClose, onSubmit, isAddingSlot, slotDate, startTime, endTime,
    previewEndDate, slotError, onDateChange, onStartTimeChange,
}) {
    return (
        <BookingDialog
            title="Add an available time"
            onClose={onClose}
            isBusy={isAddingSlot}
        >
            <form
                className="tutor-availability-slot-form"
                onSubmit={onSubmit}
                aria-busy={isAddingSlot}
            >
                <p className="booking-dialog-description">
                    Students can book this slot instantly.
                </p>

                <label htmlFor="availability-slot-date">
                    Date
                </label>

                <input
                    id="availability-slot-date"
                    type="date"
                    min={formatLocalDate(new Date())}
                    value={slotDate}
                    onChange={(event) => onDateChange(event.target.value)}
                    disabled={isAddingSlot}
                    required
                />

                <div className="tutor-availability-time-fields">
                    <div>
                        <label htmlFor="availability-start-time">
                            Start time
                        </label>

                        <input
                            id="availability-start-time"
                            type="time"
                            step={60}
                            value={startTime}
                            onChange={(event) => onStartTimeChange(event.target.value)}
                            disabled={isAddingSlot}
                            required
                        />
                    </div>

                    <div>
                        <label htmlFor="availability-end-time">
                            End time
                        </label>

                        <input
                            id="availability-end-time"
                            type="time"
                            value={endTime}
                            readOnly
                        />
                    </div>
                </div>

                <p className="booking-dialog-description">
                    Every session lasts one hour.
                </p>

                {previewEndDate &&
                    formatLocalDate(previewEndDate) !== slotDate && (
                        <p className="booking-dialog-description">
                            Ends the following day.
                        </p>
                    )}

                {slotError && (
                    <p className="tutor-availability-error" role="alert">
                        {slotError}
                    </p>
                )}

                <div className="booking-dialog-actions">
                    <button
                        type="button"
                        className="booking-dialog-secondary"
                        onClick={onClose}
                        disabled={isAddingSlot}
                    >
                        Back
                    </button>

                    <button
                        type="submit"
                        className="booking-dialog-primary"
                        disabled={isAddingSlot}
                    >
                        {isAddingSlot ? 'Adding...' : 'Add time slot'}
                    </button>
                </div>
            </form>
        </BookingDialog>
    )
}

export default AddAvailabilitySlotDialog
