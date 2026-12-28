import BookingDialog from '../../../shared/components/BookingDialog.jsx'

function RemoveAvailabilitySlotDialog({
    slotToRemove, selectedDateLabel, removeError, isRemovingSlot, onClose, onRemove,
}) {
    return (
        <BookingDialog
            title="Remove this time slot?"
            onClose={onClose}
            isBusy={isRemovingSlot}
        >
            <p className="booking-dialog-description">
                {selectedDateLabel}
                {' · '}
                {slotToRemove.start.slice(11, 16)}
                {' – '}
                {slotToRemove.end.slice(11, 16)}
            </p>

            <p className="booking-dialog-description">
                This time will no longer be offered to students.
            </p>

            {removeError && (
                <p className="tutor-availability-error" role="alert">
                    {removeError}
                </p>
            )}

            <div className="booking-dialog-actions">
                <button
                    type="button"
                    className="booking-dialog-secondary"
                    onClick={onClose}
                    disabled={isRemovingSlot}
                    autoFocus
                >
                    Back
                </button>

                <button
                    type="button"
                    className="booking-dialog-primary"
                    onClick={onRemove}
                    disabled={isRemovingSlot}
                >
                    {isRemovingSlot ? 'Removing...' : 'Remove time slot'}
                </button>
            </div>
        </BookingDialog>
    )
}

export default RemoveAvailabilitySlotDialog
