import { useState } from 'react'
import { getDemoPaymentToken } from '../utils/demoPayment.js'
import { formatCurrency } from '../../../shared/utils/formatters.js'
import './DemoPaymentForm.css'

function DemoPaymentForm({
                             amount,
                             isBusy = false,
                             onPay,
                             onCancel,
                         }) {
    const [cardholderName, setCardholderName] = useState('')
    const [cardNumber, setCardNumber] = useState('')
    const [expiry, setExpiry] = useState('')
    const [cvc, setCvc] = useState('')
    const [formError, setFormError] = useState('')

    function handleSubmit(event) {
        event.preventDefault()

        if (isBusy) return

        setFormError('')

        try {
            const paymentToken = getDemoPaymentToken({
                cardholderName,
                cardNumber,
                expiry,
                cvc
            })

            onPay(paymentToken)
        } catch (error) {
            setFormError(error.message)
        }
    }

    return (
        <form
            className="demo-payment-form"
            autoComplete="off"
            noValidate
            onSubmit={handleSubmit}
        >
            <p className="demo-payment-notice">
                This is a demo payment. Enter test card details to continue.
            </p>

            <fieldset
                className="demo-payment-fields"
                disabled={isBusy}
            >
                <legend>Card details</legend>

                <div className="demo-payment-field">
                    <label htmlFor="demo-cardholder">
                        Name on card
                    </label>

                    <input
                        id="demo-cardholder"
                        name="cardholderName"
                        type="text"
                        maxLength={100}
                        required
                        value={cardholderName}
                        onChange={(event) => {
                            setCardholderName(event.target.value)
                        }}
                    />
                </div>

                <div className="demo-payment-field">
                    <label htmlFor="demo-card-number">
                        Card number
                    </label>

                    <input
                        id="demo-card-number"
                        name="cardNumber"
                        type="text"
                        inputMode="numeric"
                        placeholder="1111 2222 3333 4444"
                        maxLength={19}
                        required
                        value={cardNumber}
                        onChange={(event) => {
                            setCardNumber(event.target.value)
                        }}
                    />
                </div>
                <div className="demo-payment-row">
                    <div className="demo-payment-field">
                        <label htmlFor="demo-card-expiry">
                            Expiry date
                        </label>

                        <input
                            id="demo-card-expiry"
                            name="expiry"
                            type="text"
                            placeholder="MM/YY"
                            maxLength={5}
                            pattern="(0[1-9]|1[0-2])/[0-9]{2}"
                            title="Enter the expiry date in MM/YY format"
                            required
                            value={expiry}
                            onChange={(event) => {
                                setExpiry(event.target.value)
                            }}
                        />
                    </div>

                    <div className="demo-payment-field">
                        <label htmlFor="demo-card-cvc">
                            Security code (CVC)
                        </label>

                        <input
                            id="demo-card-cvc"
                            name="cvc"
                            type="password"
                            inputMode="numeric"
                            placeholder="123"
                            maxLength={3}
                            pattern="[0-9]{3}"
                            title="Enter a three-digit security code"
                            required
                            value={cvc}
                            onChange={(event) => {
                                setCvc(event.target.value)
                            }}
                        />
                    </div>
                </div>
            </fieldset>
            {formError && (
                <p className="booking-dialog-error" role="alert">
                    {formError}
                </p>
            )}

            <div className="booking-dialog-actions">
                <button
                    className="booking-dialog-secondary"
                    type="button"
                    disabled={isBusy}
                    onClick={onCancel}
                >
                    Cancel
                </button>

                <button
                    className="booking-dialog-primary"
                    type="submit"
                    disabled={isBusy}
                >
                    {isBusy
                        ? 'Processing...'
                        : `Pay and book · ${formatCurrency(amount)}`}
                </button>
            </div>
        </form>
    )
}

export default DemoPaymentForm
