import assert from 'node:assert/strict'
import test from 'node:test'
import { getDemoPaymentToken } from '../src/features/payments/utils/demoPayment.js'

const today = new Date(2026, 9, 18, 12)

function cardDetails(overrides = {}) {
    return {
        cardholderName: 'Ana Student',
        cardNumber: '1111222233334444',
        expiry: '12/28',
        cvc: '123',
        ...overrides,
    }
}

test('approved test card returns the approved demo token', () => {
    assert.equal(getDemoPaymentToken(cardDetails(), today), 'demo-approved')
})

test('declined test card returns a token for the backend to decline', () => {
    const details = cardDetails({ cardNumber: '5555 6666 7777 8888' })
    assert.equal(getDemoPaymentToken(details, today), 'demo-declined')
})

test('spaces in the card number and around the holder name are accepted', () => {
    const details = cardDetails({
        cardholderName: '  Ana Student  ',
        cardNumber: '1111 2222 3333 4444',
    })
    assert.equal(getDemoPaymentToken(details, today), 'demo-approved')
})

test('a holder name must contain text', () => {
    for (const cardholderName of ['', '   ', '\t\n']) {
        assert.throws(
            () => getDemoPaymentToken(cardDetails({ cardholderName }), today),
            { message: 'Enter the name on the card.' },
        )
    }
})

test('only the two demo card numbers are accepted', () => {
    for (const cardNumber of [
        '',
        '1111222233334445',
        '111122223333444x',
        '4242424242424242',
        '4000000000000002',
    ]) {
        assert.throws(
            () => getDemoPaymentToken(cardDetails({ cardNumber }), today),
            { message: 'Use one of the demo test card numbers.' },
        )
    }
})

test('expiry requires a valid month and MM/YY format', () => {
    for (const expiry of ['', '00/28', '13/28', '1/28', '12/2028', '12/28extra']) {
        assert.throws(
            () => getDemoPaymentToken(cardDetails({ expiry }), today),
            { message: 'Enter the expiry date in MM/YY format.' },
        )
    }
})

test('a card is valid through its expiry month and expires in the next month', () => {
    const details = cardDetails({ expiry: '10/26' })
    assert.equal(
        getDemoPaymentToken(details, new Date(2026, 9, 31, 23, 59, 59)),
        'demo-approved',
    )
    assert.throws(
        () => getDemoPaymentToken(details, new Date(2026, 10, 1)),
        { message: 'The card has expired.' },
    )
})

test('expiry comparisons also handle changes of year', () => {
    assert.throws(
        () => getDemoPaymentToken(cardDetails({ expiry: '12/26' }), new Date(2027, 0, 1)),
        { message: 'The card has expired.' },
    )
    assert.equal(
        getDemoPaymentToken(cardDetails({ expiry: '01/27' }), today),
        'demo-approved',
    )
})

test('CVC must contain exactly three digits, including leading zeroes', () => {
    for (const cvc of ['', '12', '1234', 'abc', '12 ']) {
        assert.throws(
            () => getDemoPaymentToken(cardDetails({ cvc }), today),
            { message: 'Enter a three-digit CVC.' },
        )
    }
    assert.equal(
        getDemoPaymentToken(cardDetails({ cvc: '007' }), today),
        'demo-approved',
    )
})
