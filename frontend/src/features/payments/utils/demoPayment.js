export function getDemoPaymentToken(
    { cardholderName, cardNumber, expiry, cvc},
    now = new Date()
){
    if (!cardholderName.trim()){
        throw new Error('Enter the name on the card.')
    }

    const number = cardNumber.replace(/\s/g, '')

    if (
        number !== '1111222233334444' &&
        number !== '5555666677778888'
    ) {
        throw new Error('Use one of the demo test card numbers.')
    }

    if (!/^(0[1-9]|1[0-2])\/[0-9]{2}$/.test(expiry)) {
        throw new Error('Enter the expiry date in MM/YY format.')
    }

    const month = Number(expiry.slice(0, 2))
    const year = 2000 + Number(expiry.slice(3, 5))

    const currentMonth = now.getMonth() + 1
    const currentYear = now.getFullYear()

    if (
        year < currentYear ||
        (year === currentYear && month < currentMonth)
    ) {
        throw new Error('The card has expired.')
    }

    if (!/^[0-9]{3}$/.test(cvc)) {
        throw new Error('Enter a three-digit CVC.')
    }

    return number === '1111222233334444'
        ? 'demo-approved'
        : 'demo-declined'
}