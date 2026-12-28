import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ArrowUpRight, Check, RotateCcw, Wallet, X } from 'lucide-react'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import TutorSidebar from '../../../shared/layout/TutorSidebar.jsx'
import Pagination from '../../../shared/components/Pagination.jsx'
import { getTutorPayments } from '../api/paymentApi.js'
import { formatCurrency } from '../../../shared/utils/formatters.js'
import '../../bookings/pages/MyBookingsPage.css'
import './StudentPaymentsPage.css'
import './TutorPaymentsPage.css'

const PAGE_SIZE = 10

const dateFormatter = new Intl.DateTimeFormat('en-US', {
    month: 'short',
    day: 'numeric',
    year: 'numeric',
})

const paymentStatuses = {
    PAID: { label: 'Paid', Icon: Check },
    REFUNDED: { label: 'Refunded', Icon: RotateCcw },
    FAILED: { label: 'Failed', Icon: X },
}

function TutorPaymentsPage() {
    const [query, setQuery] = useState({
        subjectId: '',
        paymentStatus: 'ALL',
        page: 0,
    })
    const [overview, setOverview] = useState(null)
    const [status, setStatus] = useState('loading')
    const [error, setError] = useState('')

    useEffect(() => {
        const controller = new AbortController()

        async function loadPayments() {
            try {
                const data = await getTutorPayments({
                    ...query,
                    size: PAGE_SIZE,
                    signal: controller.signal,
                })

                if (controller.signal.aborted) return

                setOverview(data)
                setStatus('success')
            } catch (error) {
                if (controller.signal.aborted) return

                setError(error.message || 'Unable to load your payments.')
                setStatus('error')
            }
        }

        void loadPayments()

        return () => controller.abort()
    }, [query])

    function handleSubjectChange(event) {
        const subjectId = event.target.value

        setStatus('loading')
        setQuery({ ...query, subjectId, page: 0 })
    }

    function handlePaymentStatusChange(event) {
        const paymentStatus = event.target.value

        setStatus('loading')
        setQuery({ ...query, paymentStatus, page: 0 })
    }

    function handlePageChange(page) {
        if (page === query.page) return

        setStatus('loading')
        setQuery({ ...query, page })
    }

    const subjects = overview?.subjects ?? []
    const selectedSubject = subjects.find(
        (subject) => String(subject.id) === query.subjectId
    )

    const paymentsPage = overview?.payments
    const payments = paymentsPage?.content ?? []
    const firstResult = paymentsPage
        ? paymentsPage.page * paymentsPage.size + 1
        : 0
    const hasFilters = query.subjectId !== '' || query.paymentStatus !== 'ALL'

    return (
        <>
            <Header />

            <main className="page-shell my-bookings-page student-payments-page">
                <TutorSidebar />

                <div className="my-bookings-content">
                    <h1>Payments</h1>
                    <p className="student-payments-subtitle">
                        Review demo payments and refunds for your lessons.
                    </p>

                    <div className="tutor-payments-toolbar">
                        <section className="student-payment-summary student-payment-summary-spent">
                            <div className="student-payment-summary-heading">
                                <h2>
                                    {selectedSubject
                                        ? `Earned from ${selectedSubject.name}`
                                        : 'Total earned'}
                                </h2>
                                <Wallet size={20} aria-hidden="true" />
                            </div>

                            <p className="student-payment-summary-amount">
                                {status === 'success' && overview
                                    ? formatCurrency(overview.totalEarned)
                                    : '—'}
                            </p>

                            <p className="student-payment-summary-note">
                                Demo payments · refunds excluded
                            </p>
                        </section>

                        <div className="tutor-payments-controls">
                            <div className="tutor-payments-filter">
                                <label htmlFor="tutor-payment-status">Status</label>
                                <select
                                    id="tutor-payment-status"
                                    value={query.paymentStatus}
                                    onChange={handlePaymentStatusChange}
                                >
                                    <option value="ALL">All statuses</option>
                                    <option value="PAID">Paid</option>
                                    <option value="REFUNDED">Refunded</option>
                                </select>
                            </div>

                            <div className="tutor-payments-filter">
                                <label htmlFor="tutor-payment-subject">Subject</label>
                                <select
                                    id="tutor-payment-subject"
                                    disabled={!overview}
                                    value={query.subjectId}
                                    onChange={handleSubjectChange}
                                >
                                    <option value="">All subjects</option>
                                    {subjects.map((subject) => (
                                        <option key={subject.id} value={subject.id}>
                                            {subject.name}
                                        </option>
                                    ))}
                                </select>
                            </div>
                        </div>
                    </div>

                    {status === 'loading' && (
                        <p role="status">Loading your payments…</p>
                    )}

                    {status === 'error' && <p role="alert">{error}</p>}

                    {status === 'success' && overview && (
                        <section className="student-payments-history">
                            <div className="student-payments-history-heading">
                                <h2 id="tutor-payment-history-heading">Payment history</h2>
                                <span>{overview.currency}</span>
                            </div>

                            {payments.length === 0 ? (
                                <p className="student-payments-empty">
                                    {hasFilters
                                        ? 'No payments match these filters.'
                                        : 'No payments yet.'}
                                </p>
                            ) : (
                                <>
                                    <div className="student-payments-table-wrap">
                                        <table
                                            className="student-payments-table"
                                            aria-labelledby="tutor-payment-history-heading"
                                        >
                                            <thead>
                                            <tr>
                                                <th scope="col">Lesson</th>
                                                <th scope="col">Payment date</th>
                                                <th scope="col">Amount</th>
                                                <th scope="col">Status</th>
                                                <th scope="col">Booking</th>
                                            </tr>
                                            </thead>

                                            <tbody>
                                            {payments.map((payment) => {
                                                const { label, Icon } =
                                                paymentStatuses[payment.status] ?? {
                                                    label: payment.status,
                                                }

                                                return (
                                                    <tr key={payment.id}>
                                                        <td className="student-payment-lesson">
                                                            <strong>{payment.studentName || '—'}</strong>
                                                            <p>{payment.subjectName}</p>
                                                        </td>

                                                        <td className="student-payment-date">
                                                            <time dateTime={payment.createdAt}>
                                                                {dateFormatter.format(new Date(payment.createdAt))}
                                                            </time>
                                                            <small>
                                                                {payment.createdAt.slice(11, 16)}
                                                                {' · #'}{payment.id}
                                                            </small>
                                                        </td>

                                                        <td className="student-payment-amount">
                                                            {formatCurrency(payment.amount)}
                                                        </td>

                                                        <td>
                                                                <span
                                                                    className="student-payment-status"
                                                                    data-status={payment.status}
                                                                >
                                                                    {Icon && <Icon size={14} aria-hidden="true" />}
                                                                    {label}
                                                                </span>
                                                        </td>

                                                        <td className="student-payment-booking">
                                                            <Link
                                                                to={`/tutor/bookings/${payment.bookingId}`}
                                                                className="student-payment-booking-link"
                                                            >
                                                                View booking
                                                                <ArrowUpRight size={14} aria-hidden="true" />
                                                            </Link>
                                                        </td>
                                                    </tr>
                                                )
                                            })}
                                            </tbody>
                                        </table>
                                    </div>

                                    <div className="student-payments-pagination">
                                        <p>
                                            Showing {firstResult}–{firstResult + payments.length - 1}
                                            {' of '}{paymentsPage.totalElements} payments
                                        </p>

                                        <Pagination
                                            page={paymentsPage.page}
                                            totalPages={paymentsPage.totalPages}
                                            onPageChange={handlePageChange}
                                            label="Tutor payment pages"
                                        />
                                    </div>
                                </>
                            )}
                        </section>
                    )}
                </div>
            </main>

            <Footer />
        </>
    )
}

export default TutorPaymentsPage