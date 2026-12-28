import { useEffect, useState } from 'react'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import AdminSidebar from '../../../shared/layout/AdminSidebar.jsx'
import {getAdminPayments, getAdminPaymentSummary,} from '../api/adminPaymentApi.js'
import { Search } from 'lucide-react'
import '../../dashboard/pages/StudentDashboardPage.css'
import './AdminPaymentsPage.css'
import Pagination from "../../../shared/components/Pagination.jsx";

const PAYMENT_FILTERS = [
    { value: 'ALL', label: 'All' },
    { value: 'PAID', label: 'Paid' },
    { value: 'REFUNDED', label: 'Refunded' },
]

const PAYMENT_STATUS_LABELS = {
    PAID: 'Paid',
    REFUNDED: 'Refunded',
    FAILED: 'Failed',
}

function formatAmount(amount, currency) {
    return new Intl.NumberFormat('en-US', {
        style: 'currency',
        currency,
    }).format(amount)
}

function AdminPaymentsPage() {
    const [searchInput, setSearchInput] = useState('')
    const [query, setQuery] = useState({
        search: '',
        status: 'ALL',
        page: 0,
    })

    const [summary, setSummary] = useState(null)
    const [summaryError, setSummaryError] = useState('')
    const [paymentsPage, setPaymentsPage] = useState(null)
    const [paymentsError, setPaymentsError] = useState('')
    const [isLoadingPayments, setIsLoadingPayments] = useState(true)

    useEffect(() => {
        const controller = new AbortController()

        async function loadSummary() {
            try {
                const data = await getAdminPaymentSummary(controller.signal)
                if (!controller.signal.aborted) setSummary(data)
            } catch (error) {
                if (!controller.signal.aborted) setSummaryError(error.message)
            }
        }

        loadSummary()

        return () => controller.abort()
    }, [])

    useEffect(() => {
        const controller = new AbortController()

        async function loadPayments() {
            setIsLoadingPayments(true)
            setPaymentsError('')

            try {
                const data = await getAdminPayments({
                    ...query,
                    signal: controller.signal,
                })

                if (!controller.signal.aborted) setPaymentsPage(data)
            } catch (error) {
                if (!controller.signal.aborted) setPaymentsError(error.message)
            } finally {
                if (!controller.signal.aborted) setIsLoadingPayments(false)
            }
        }

        loadPayments()

        return () => controller.abort()
    }, [query])

    function handleSearch(event) {
        event.preventDefault()

        setQuery((previous) => ({
            ...previous,
            search: searchInput.trim(),
            page: 0,
        }))
    }

    function handleStatusChange(status) {
        if (status === query.status) return

        setQuery((previous) => ({ ...previous, status, page: 0 }))
    }

    function handlePageChange(page) {
        setQuery((previous) => ({ ...previous, page }))
    }

    const payments = paymentsPage?.content ?? []

    return (
        <>
            <Header />

            <main className="page-shell student-dashboard-page">
                <AdminSidebar />

                <div className="student-dashboard-content">
                    <div className="student-dashboard-heading">
                        <h1>Payments</h1>
                        <p>Browse demo payments and refunds for tutoring sessions.</p>
                    </div>

                    <section className="admin-payments-summary" aria-label="Payment summary">
                        {summaryError && <p role="alert">{summaryError}</p>}
                        {!summary && !summaryError && <p role="status">Loading summary…</p>}

                        {summary && (
                            <>
                                <div className="admin-payments-stat">
                                    <span>Transaction total</span>
                                    <strong>
                                        {formatAmount(summary.transactionTotal, summary.currency)}
                                    </strong>
                                </div>

                                <div className="admin-payments-stat">
                                    <span>Paid transactions</span>
                                    <strong>{summary.paidCount}</strong>
                                </div>

                                <div className="admin-payments-stat">
                                    <span>Refunded</span>
                                    <strong>{summary.refundedCount}</strong>
                                </div>
                            </>
                        )}
                    </section>

                    <section className="admin-payments-panel" aria-label="Payment transactions">
                        <div className="admin-payments-controls">
                            <form
                                className="admin-payments-search"
                                role="search"
                                aria-label="Search transactions"
                                onSubmit={handleSearch}
                            >
                                <input
                                    type="search"
                                    aria-label="Search transactions"
                                    placeholder="Search transactions"
                                    value={searchInput}
                                    onChange={(event) => setSearchInput(event.target.value)}
                                />
                                <button
                                    className="admin-payments-search-submit"
                                    type="submit"
                                    aria-label="Search transactions"
                                >
                                    <Search size={18} aria-hidden="true" />
                                </button>
                            </form>

                            <div className="admin-payments-filters" role="group" aria-label="Payment status">
                                {PAYMENT_FILTERS.map(({ value, label }) => (
                                    <button
                                        key={value}
                                        type="button"
                                        aria-pressed={query.status === value}
                                        onClick={() => handleStatusChange(value)}
                                    >
                                        {label}
                                    </button>
                                ))}
                            </div>
                        </div>

                        <div className="admin-payments-results" aria-busy={isLoadingPayments}>
                            {isLoadingPayments && <p role="status">Loading payments…</p>}
                            {paymentsError && <p role="alert">{paymentsError}</p>}

                            {!isLoadingPayments && !paymentsError && (
                                payments.length === 0 ? (
                                    <p>No transactions match your filters.</p>
                                ) : (
                                    <>
                                        <div className="admin-payments-table-wrap">
                                            <table className="admin-payments-table">
                                                <thead>
                                                <tr>
                                                    <th scope="col">Transaction</th>
                                                    <th scope="col">Student</th>
                                                    <th scope="col">Tutor</th>
                                                    <th scope="col">Subject</th>
                                                    <th scope="col">Amount</th>
                                                    <th scope="col">Status</th>
                                                </tr>
                                                </thead>

                                                <tbody>
                                                {payments.map((payment) => (
                                                    <tr key={payment.id}>
                                                        <th scope="row">{payment.id}</th>
                                                        <td>
                                                            <span>{payment.studentName || '—'}</span>
                                                            <span className="admin-payments-email">{payment.studentEmail}</span>
                                                        </td>
                                                        <td>
                                                            <span>{payment.tutorName || '—'}</span>
                                                            <span className="admin-payments-email">{payment.tutorEmail}</span>
                                                        </td>
                                                        <td>{payment.subjectName}</td>
                                                        <td>{formatAmount(payment.amount, payment.currency)}</td>
                                                        <td>
                                                                <span
                                                                    className="admin-payments-status"
                                                                    data-status={payment.status}
                                                                >
                                                                    {PAYMENT_STATUS_LABELS[payment.status] ?? payment.status}
                                                                </span>
                                                        </td>
                                                    </tr>
                                                ))}
                                                </tbody>
                                            </table>
                                        </div>

                                        <div className="admin-payments-pagination">
                                            <span>
                                                Showing {paymentsPage.page * paymentsPage.size + 1}
                                                {'–'}
                                                {paymentsPage.page * paymentsPage.size + payments.length}
                                                {' of '}{paymentsPage.totalElements} transactions
                                            </span>

                                            <Pagination
                                                page={paymentsPage.page}
                                                totalPages={paymentsPage.totalPages}
                                                onPageChange={handlePageChange}
                                                disabled={isLoadingPayments}
                                                label="Transaction pages"
                                            />
                                        </div>
                                    </>
                                )
                            )}
                        </div>
                    </section>
                </div>
            </main>

            <Footer />
        </>
    )
}

export default AdminPaymentsPage