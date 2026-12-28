import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import StudentSidebar from '../../../shared/layout/StudentSidebar.jsx'
import useStudentPayments from '../hooks/useStudentPayments.js'
import { Wallet, RotateCcw, ArrowUpRight, Check, X } from 'lucide-react'
import { formatCurrency } from '../../../shared/utils/formatters.js'
import { Link } from 'react-router-dom'
import { useState } from 'react'
import '../../bookings/pages/MyBookingsPage.css'
import './StudentPaymentsPage.css'
import Pagination from "../../../shared/components/Pagination.jsx";

const PAYMENTS_PER_PAGE = 10

const paymentDateFormatter = new Intl.DateTimeFormat('en-US', {
    month: 'short',
    day: 'numeric',
    year: 'numeric',
})

const paymentStatusLabels = {
    PAID: 'Paid',
    REFUNDED: 'Refunded',
    FAILED: 'Failed',
}

function StudentPaymentsPage() {
    const [currentPage, setCurrentPage] = useState(1)
    const { paymentsOverview, paymentsStatus, paymentsError, } = useStudentPayments()
    const payments = paymentsOverview?.payments ?? []

    const totalPages = Math.ceil(payments.length / PAYMENTS_PER_PAGE)

    const startIndex = (currentPage - 1) * PAYMENTS_PER_PAGE

    const visiblePayments = payments.slice(
        startIndex,
        startIndex + PAYMENTS_PER_PAGE
    )

    const paidPaymentsCount = payments.filter(
        (payment) => payment.status === 'PAID'
    ).length

    const refundedPaymentsCount = payments.filter(
        (payment) => payment.status === 'REFUNDED'
    ).length



    return (
        <>
            <Header />
            <main className="page-shell my-bookings-page student-payments-page">
                <StudentSidebar />

                <div className="my-bookings-content">
                    <h1>Payments</h1>

                    <p className="student-payments-subtitle">
                        Your lesson payments and refunds, all in one place.
                    </p>

                    {paymentsStatus === 'loading' && (
                        <p role="status">Loading your payments...</p>
                    )}

                    {paymentsStatus === 'error' && (
                        <p role="alert">{paymentsError}</p>
                    )}

                    {paymentsStatus === 'success' && paymentsOverview && (
                        <>
                            <div className="student-payments-summary">
                                <section className="student-payment-summary student-payment-summary-spent">
                                    <div className="student-payment-summary-heading">
                                        <h2>Total spent</h2>
                                        <Wallet size={20} aria-hidden="true" />
                                    </div>

                                    <p className="student-payment-summary-amount">
                                        {formatCurrency(paymentsOverview.totalSpent)}
                                    </p>

                                    <p className="student-payment-summary-note">
                                        {paidPaymentsCount}{' '}
                                        {paidPaymentsCount === 1
                                            ? 'paid payment'
                                            : 'paid payments'}
                                        {' · refunds excluded'}
                                    </p>
                                </section>

                                <section className="student-payment-summary">
                                    <div className="student-payment-summary-heading">
                                        <h2>Total refunded</h2>
                                        <RotateCcw size={20} aria-hidden="true" />
                                    </div>

                                    <p className="student-payment-summary-amount">
                                        {formatCurrency(paymentsOverview.totalRefunded)}
                                    </p>

                                    <p className="student-payment-summary-note">
                                        {refundedPaymentsCount}{' '}
                                        {refundedPaymentsCount === 1
                                            ? 'refunded payment'
                                            : 'refunded payments'}
                                    </p>
                                </section>
                            </div>

                            <section className="student-payments-history">
                                <div className="student-payments-history-heading">
                                    <h2 id="student-payment-history-heading">
                                        Payment history
                                    </h2>

                                    <span>
                                        {payments.length}{' '}
                                        {payments.length === 1 ? 'payment' : 'payments'}
                                        {' · '}
                                        {paymentsOverview.currency}
                                    </span>
                                </div>

                                {payments.length === 0 ? (
                                    <p className="student-payments-empty">
                                        No payments yet.
                                    </p>
                                ) : (
                                    <div className="student-payments-table-wrap">
                                        <table
                                            className="student-payments-table"
                                            aria-labelledby="student-payment-history-heading"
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
                                                {visiblePayments.map((payment) => (
                                                    <tr key={payment.id}>
                                                        <td className="student-payment-lesson">
                                                            <strong>{payment.subjectName}</strong>
                                                            <p>{payment.tutorName}</p>
                                                        </td>

                                                        <td className="student-payment-date">
                                                            <time dateTime={payment.createdAt}>
                                                                {paymentDateFormatter.format(
                                                                    new Date(payment.createdAt)
                                                                )}
                                                            </time>

                                                            <small>
                                                                {payment.createdAt.slice(11, 16)}
                                                                {' · #'}
                                                                {payment.id}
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
                                                                {payment.status === 'PAID' && (
                                                                    <Check size={14} aria-hidden="true" />
                                                                )}

                                                                {payment.status === 'REFUNDED' && (
                                                                    <RotateCcw size={14} aria-hidden="true" />
                                                                )}

                                                                {payment.status === 'FAILED' && (
                                                                    <X size={14} aria-hidden="true" />
                                                                )}

                                                                {paymentStatusLabels[payment.status] ?? payment.status}
                                                            </span>
                                                        </td>

                                                        <td className="student-payment-booking">
                                                            <Link
                                                                to={`/student/bookings/${payment.bookingId}`}
                                                                className="student-payment-booking-link"
                                                            >
                                                                View booking
                                                                <ArrowUpRight
                                                                    size={14}
                                                                    aria-hidden="true"
                                                                />
                                                            </Link>
                                                        </td>
                                                    </tr>
                                                ))}
                                            </tbody>
                                        </table>
                                    </div>
                                )}

                                {payments.length > 0 && (
                                    <div className="student-payments-pagination">
                                        <p>
                                            Showing {startIndex + 1}–
                                            {startIndex + visiblePayments.length}
                                            {' of '}
                                            {payments.length} payments
                                        </p>

                                        <Pagination
                                            page={currentPage - 1}
                                            totalPages={totalPages}
                                            onPageChange={(page) => setCurrentPage(page + 1)}
                                            label="Payment pages"
                                        />

                                    </div>
                                )}
                            </section>
                        </>
                    )}
                </div>
            </main>

            <Footer />
        </>
    )
}

export default StudentPaymentsPage