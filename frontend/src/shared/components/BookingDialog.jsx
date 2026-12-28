import { useEffect, useRef } from "react";
import './BookingDialog.css'

function BookingDialog({ title, titlePrefix, children, onClose, isBusy = false }){
    const dialogRef = useRef(null)

    useEffect(() => {
        const dialog = dialogRef.current

        if (!dialog.open) {
            dialog.showModal()
        }

        return () => dialog.close()
    }, [])

    function handleClose() {
        if (isBusy) return

        onClose()
    }

    return(
        <dialog
            ref={dialogRef}
            className="booking-dialog"
            aria-labelledby="booking-dialog-title"
            onCancel={(event) => {
                event.preventDefault()
                handleClose()
            }}
        >
            <button
                className="booking-dialog-close"
                type="button"
                aria-label="Close booking dialog"
                onClick={handleClose}
                disabled={isBusy}
            >
                ×
            </button>

            {titlePrefix}

            <h2 id="booking-dialog-title">
                {title}
            </h2>

            {children}

        </dialog>
    )
}

export default BookingDialog