import { useEffect, useState } from 'react'
import { Navigate } from 'react-router-dom'
import { Plus } from 'lucide-react'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import AdminSidebar from '../../../shared/layout/AdminSidebar.jsx'
import BookingDialog from '../../../shared/components/BookingDialog.jsx'
import Pagination from '../../../shared/components/Pagination.jsx'
import {getApprovedSubjects, createSubject,} from '../../subjects/api/subjectApi.js'
import '../../dashboard/pages/StudentDashboardPage.css'
import './AdminSubjectRequestsPage.css'
import './AdminSubjectsPage.css'

const PAGE_SIZE = 12

function AdminSubjectsPage() {
    const [subjects, setSubjects] = useState([])
    const [status, setStatus] = useState('loading')
    const [error, setError] = useState('')
    const [reloadKey, setReloadKey] = useState(0)
    const [search, setSearch] = useState('')
    const [page, setPage] = useState(0)

    const [isAddOpen, setIsAddOpen] = useState(false)
    const [subjectName, setSubjectName] = useState('')
    const [isSubmitting, setIsSubmitting] = useState(false)
    const [submitError, setSubmitError] = useState('')
    const [feedback, setFeedback] = useState('')
    const [isSessionExpired, setIsSessionExpired] = useState(false)

    const filteredSubjects = subjects
        .filter((subject) =>
            subject.name.toLowerCase().includes(search.trim().toLowerCase())
        )
        .sort((first, second) => first.name.localeCompare(second.name))

    const totalPages = Math.ceil(filteredSubjects.length / PAGE_SIZE)

    const currentPage = Math.min(page, Math.max(0, totalPages - 1))

    const visibleSubjects = filteredSubjects.slice(currentPage * PAGE_SIZE, (currentPage + 1) * PAGE_SIZE)

    useEffect(() => {
        const controller = new AbortController()

        async function loadSubjects() {
            setStatus('loading')
            setError('')

            try {
                const data = await getApprovedSubjects(
                    controller.signal
                )

                if (controller.signal.aborted) return

                setSubjects(data)
                setStatus('success')
            } catch (error) {
                if (controller.signal.aborted) return

                setError(error.message || 'Unable to load subjects.')
                setStatus('error')
            }
        }

        loadSubjects()

        return () => controller.abort()
    }, [reloadKey])

    function handleOpenAdd() {
        setSubjectName('')
        setSubmitError('')
        setFeedback('')
        setIsAddOpen(true)
    }

    function handleCloseAdd() {
        if (isSubmitting) return

        setIsAddOpen(false)
    }

    async function handleCreateSubject(event) {
        event.preventDefault()

        if (isSubmitting) return

        setSubmitError('')

        const name = subjectName.trim()

        if (!name) {
            setSubmitError('Please enter a subject name.')
            return
        }

        setIsSubmitting(true)

        try {
            const createdSubject = await createSubject(name)

            setSubjects((previous) => [
                ...previous,
                createdSubject,
            ])

            setSearch('')
            setPage(0)
            setFeedback(`${createdSubject.name} has been added.`)
            setIsAddOpen(false)
            setSubjectName('')
        } catch (error) {
            if (error.status === 401) {
                setIsSessionExpired(true)
            } else {
                setSubmitError(error.message || 'Unable to create this subject.')
            }
        } finally {
            setIsSubmitting(false)
        }
    }

    if (isSessionExpired) {
        return (
            <Navigate
                to="/login"
                replace
                state={{ from: '/admin/subjects' }}
            />
        )
    }

    return (
        <>
            <Header />

            <main className="page-shell student-dashboard-page">
                <AdminSidebar />

                <div className="student-dashboard-content admin-subject-content">
                    <div className="admin-subject-page-heading">
                        <div className="student-dashboard-heading">
                            <h1>Subjects</h1>
                            <p>
                                Manage the subjects available for tutors to teach.
                            </p>
                        </div>

                        <button
                            type="button"
                            className="admin-subject-button admin-subject-primary admin-subject-add"
                            disabled={status !== 'success'}
                            onClick={handleOpenAdd}
                        >
                            <Plus size={18} aria-hidden="true" />
                            Add subject
                        </button>
                    </div>

                    {feedback && (
                        <p
                            className="admin-subject-feedback"
                            role="status"
                        >
                            {feedback}
                        </p>
                    )}

                    {status === 'loading' && (
                        <p role="status">Loading subjects...</p>
                    )}

                    {status === 'error' && (
                        <div className="admin-subject-card">
                            <p role="alert">{error}</p>

                            <button
                                type="button"
                                className="admin-subject-button"
                                onClick={() =>
                                    setReloadKey((previous) =>
                                        previous + 1
                                    )
                                }
                            >
                                Try again
                            </button>
                        </div>
                    )}

                    {status === 'success' && (
                        <section className="admin-subjects-panel" aria-label="Available subjects">
                            <header className="admin-subjects-directory-header">
                                <div>
                                    <h2>Subject directory</h2>
                                    <p role="status">
                                        {filteredSubjects.length} of {subjects.length} subjects
                                    </p>
                                </div>

                                <input
                                    className="admin-subjects-directory-search"
                                    type="search"
                                    aria-label="Search subjects"
                                    placeholder="Search subjects"
                                    value={search}
                                    onChange={(event) => {
                                        setSearch(event.target.value)
                                        setPage(0)
                                    }}
                                    maxLength={100}
                                />
                            </header>

                            {visibleSubjects.length === 0 ? (
                                <div className="admin-subjects-empty">
                                    <p role="status">
                                        {search.trim() ? 'No matching subjects.' : 'No subjects yet.'}
                                    </p>
                                    {search && (
                                        <button
                                            type="button"
                                            className="admin-subject-button"
                                            onClick={() => { setSearch(''); setPage(0) }}
                                        >
                                            Clear search
                                        </button>
                                    )}
                                </div>
                            ) : (
                                <ul className="admin-subject-catalog" aria-label="Subject catalog">
                                    {visibleSubjects.map((subject) => (
                                        <li key={subject.id} className="admin-subject-entry">
                                            <div className="admin-subject-entry-heading">
                                                <span className="admin-subject-entry-name">{subject.name}</span>

                                                {subject.proposedByUserId != null && (
                                                    <span className="admin-subject-entry-tag">From request</span>
                                                )}
                                            </div>

                                            <span className="admin-subject-entry-meta">
                                                {subject.tutorCount} {subject.tutorCount === 1 ? 'tutor' : 'tutors'}
                                            </span>
                                        </li>
                                    ))}
                                </ul>
                            )}

                            {totalPages > 0 && (
                                <div className="admin-subjects-panel-footer">

                                    <Pagination
                                        page={currentPage}
                                        totalPages={totalPages}
                                        onPageChange={setPage}
                                        label="Subject pages"
                                    />
                                </div>
                            )}
                        </section>
                    )}
                </div>
            </main>

            {isAddOpen && (
                <BookingDialog
                    title="Add subject"
                    isBusy={isSubmitting}
                    onClose={handleCloseAdd}
                >
                    <form
                        className="admin-subject-review-form"
                        onSubmit={handleCreateSubject}
                        aria-busy={isSubmitting}
                    >
                        <p className="booking-dialog-description">
                            The subject will become available for tutors to add to their profiles.
                        </p>

                        <label className="admin-subject-name-field">
                            <span>Subject name</span>

                            <input
                                type="text"
                                value={subjectName}
                                onChange={(event) =>
                                    setSubjectName(event.target.value)
                                }
                                placeholder="e.g. Statistics"
                                maxLength={100}
                                required
                                disabled={isSubmitting}
                            />
                        </label>

                        {submitError && (
                            <p
                                className="booking-dialog-error"
                                role="alert"
                            >
                                {submitError}
                            </p>
                        )}

                        <div className="booking-dialog-actions">
                            <button
                                type="button"
                                className="booking-dialog-secondary"
                                disabled={isSubmitting}
                                onClick={handleCloseAdd}
                            >
                                Back
                            </button>

                            <button
                                type="submit"
                                className="booking-dialog-primary"
                                disabled={isSubmitting}
                            >
                                {isSubmitting
                                    ? 'Adding...'
                                    : 'Add subject'}
                            </button>
                        </div>
                    </form>
                </BookingDialog>
            )}

            <Footer />
        </>
    )
}

export default AdminSubjectsPage
