const usdFormatter = new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency: 'USD',
})

export function formatCurrency(value) {
    return usdFormatter.format(value ?? 0)
}

export function formatNumber(value) {
    return new Intl.NumberFormat('en-US').format(value ?? 0)
}

export function formatInitials(name) {
    return (name ?? '').trim().split(/\s+/).slice(0, 2)
        .map((part) => part.charAt(0)).join('').toUpperCase() || '?'
}

export function formatRating(value) {
    if (value == null) {
        return '0.0'
    }

    return Number(value).toFixed(1)
}
