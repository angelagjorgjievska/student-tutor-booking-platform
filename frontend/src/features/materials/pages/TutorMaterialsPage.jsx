import { useState } from 'react'
import { Navigate } from 'react-router-dom'
import { BookOpen, UserRound, X } from 'lucide-react'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import TutorSidebar from '../../../shared/layout/TutorSidebar.jsx'
import StudentLessonMaterialsCard from '../components/StudentLessonMaterialsCard.jsx'
import useTutorMaterials from '../hooks/useTutorMaterials.js'
import BookingDialog from '../../../shared/components/BookingDialog.jsx'
import { deleteLessonMaterial } from '../api/lessonMaterialApi.js'
import ChooseMaterialLessonDialog from '../components/ChooseMaterialLessonDialog.jsx'
import ShareLessonMaterialDialog from '../components/ShareLessonMaterialDialog.jsx'
import '../../bookings/pages/MyBookingsPage.css'
import './StudentMaterialsPage.css'

function TutorMaterialsPage() {
    const { lessons, status, error, reloadMaterials } = useTutorMaterials()

    const [selectedSubjectId, setSelectedSubjectId] = useState('')
    const [selectedStudentId, setSelectedStudentId] = useState('')

    const [materialToDelete, setMaterialToDelete] = useState(null)
    const [isDeletingMaterial, setIsDeletingMaterial] = useState(false)
    const [deleteMaterialError, setDeleteMaterialError] = useState('')

    const [isLessonPickerOpen, setIsLessonPickerOpen] = useState(false)
    const [selectedBooking, setSelectedBooking] = useState(null)

    const subjectOptions = Array.from(
        new Map(
            lessons.map((lesson) => [
                lesson.subjectId,
                {
                    id: lesson.subjectId,
                    name: lesson.subjectName,
                },
            ])
        ).values()
    ).sort((first, second) => first.name.localeCompare(second.name))

    const studentOptions = Array.from(
        new Map(
            lessons.map((lesson) => [
                lesson.studentId,
                {
                    id: lesson.studentId,
                    name: lesson.studentName,
                },
            ])
        ).values()
    ).sort((first, second) => first.name.localeCompare(second.name))

    const filteredLessons = lessons.filter((lesson) => {
        const matchesSubject =
            selectedSubjectId === '' ||
            String(lesson.subjectId) === selectedSubjectId

        const matchesStudent =
            selectedStudentId === '' ||
            String(lesson.studentId) === selectedStudentId

        return matchesSubject && matchesStudent
    })

    const hasActiveFilters =
        selectedSubjectId !== '' || selectedStudentId !== ''

    function handleClearFilters() {
        setSelectedSubjectId('')
        setSelectedStudentId('')
    }

    function handleSelectMaterialLesson(booking) {
        setIsLessonPickerOpen(false)
        setSelectedBooking(booking)
    }

    function handleMaterialCreated() {
        setSelectedBooking(null)
        setSelectedSubjectId('')
        setSelectedStudentId('')
        reloadMaterials()
    }

    if (error?.status === 401) {
        return (
            <Navigate
                to="/login"
                replace
                state={{ from: '/tutor/materials' }}
            />
        )
    }

    function handleOpenDeleteMaterial(material) {
        if (isDeletingMaterial) return

        setDeleteMaterialError('')
        setMaterialToDelete(material)
    }

    function handleCloseDeleteMaterial() {
        if (isDeletingMaterial) return

        setMaterialToDelete(null)
        setDeleteMaterialError('')
    }

    async function handleConfirmDeleteMaterial() {
        if (isDeletingMaterial || !materialToDelete) return

        setDeleteMaterialError('')
        setIsDeletingMaterial(true)

        try {
            await deleteLessonMaterial(materialToDelete.id)

            setMaterialToDelete(null)
            reloadMaterials()
        } catch (error) {
            setDeleteMaterialError(
                error.message || 'Unable to delete this material.'
            )
        } finally {
            setIsDeletingMaterial(false)
        }
    }

    return (
        <>
            <Header />

            <main className="page-shell my-bookings-page student-materials-page">
                <TutorSidebar />

                <div className="my-bookings-content">
                    <div className="tutor-materials-page-heading">
                        <h1>Materials</h1>

                        <button
                            type="button"
                            className="student-material-action"
                            disabled={status === 'loading' || isDeletingMaterial}
                            onClick={() => setIsLessonPickerOpen(true)}
                        >
                            + Add material
                        </button>
                    </div>

                    <p className="student-materials-subtitle">
                        Notes, links and files you have shared with students.
                    </p>

                    {status === 'success' && lessons.length > 0 && (
                        <div className="student-materials-filters">
                            <label
                                className="student-materials-filter"
                                data-active={selectedSubjectId !== ''}
                            >
                                <BookOpen size={18} aria-hidden="true" />

                                <span className="student-materials-filter-label">
                                    Subject
                                </span>

                                <select
                                    value={selectedSubjectId}
                                    onChange={(event) =>
                                        setSelectedSubjectId(event.target.value)
                                    }
                                >
                                    <option value="">All subjects</option>

                                    {subjectOptions.map((subject) => (
                                        <option
                                            key={subject.id}
                                            value={subject.id}
                                        >
                                            {subject.name}
                                        </option>
                                    ))}
                                </select>
                            </label>

                            <label
                                className="student-materials-filter"
                                data-active={selectedStudentId !== ''}
                            >
                                <UserRound size={18} aria-hidden="true" />

                                <span className="student-materials-filter-label">
                                    Student
                                </span>

                                <select
                                    value={selectedStudentId}
                                    onChange={(event) =>
                                        setSelectedStudentId(event.target.value)
                                    }
                                >
                                    <option value="">All students</option>

                                    {studentOptions.map((student) => (
                                        <option
                                            key={student.id}
                                            value={student.id}
                                        >
                                            {student.name}
                                        </option>
                                    ))}
                                </select>
                            </label>

                            <button
                                type="button"
                                className="student-materials-clear"
                                disabled={!hasActiveFilters}
                                onClick={handleClearFilters}
                            >
                                <X size={14} aria-hidden="true" />
                                Clear filters
                            </button>
                        </div>
                    )}

                    {status === 'loading' && (
                        <p role="status">Loading your shared materials...</p>
                    )}

                    {status === 'error' && (
                        <div>
                            <p role="alert">{error?.message}</p>

                            <button
                                type="button"
                                className="student-material-action"
                                onClick={reloadMaterials}
                            >
                                Try again
                            </button>
                        </div>
                    )}

                    {status === 'success' && (
                        lessons.length === 0 ? (
                            <p>
                                You have not shared any lesson materials yet.
                            </p>
                        ) : filteredLessons.length === 0 ? (
                            <p>No materials match your filters.</p>
                        ) : (
                            <div className="student-materials-list">
                                {filteredLessons.map((lesson) => (
                                    <StudentLessonMaterialsCard
                                        key={lesson.bookingId}
                                        lesson={lesson}
                                        participantName={lesson.studentName}
                                        detailsBasePath="/tutor/bookings"
                                        onDeleteMaterial={handleOpenDeleteMaterial}
                                        isDeletingMaterial={isDeletingMaterial}
                                    />
                                ))}
                            </div>
                        )
                    )}
                </div>
            </main>

            {isLessonPickerOpen && (
                <ChooseMaterialLessonDialog
                    onClose={() => setIsLessonPickerOpen(false)}
                    onSelect={handleSelectMaterialLesson}
                />
            )}

            {selectedBooking && (
                <ShareLessonMaterialDialog
                    key={selectedBooking.id}
                    booking={selectedBooking}
                    onClose={() => setSelectedBooking(null)}
                    onCreated={handleMaterialCreated}
                />
            )}

            {materialToDelete && (
                <BookingDialog
                    title="Delete material?"
                    isBusy={isDeletingMaterial}
                    onClose={handleCloseDeleteMaterial}
                >
                    <p className="booking-dialog-description">
                        Delete <strong>{materialToDelete.title}</strong>?
                        {' '}It will no longer be available to the student.
                        This cannot be undone.
                    </p>

                    {deleteMaterialError && (
                        <p className="booking-dialog-error" role="alert">
                            {deleteMaterialError}
                        </p>
                    )}

                    <div className="booking-dialog-actions">
                        <button
                            type="button"
                            className="booking-dialog-secondary"
                            disabled={isDeletingMaterial}
                            onClick={handleCloseDeleteMaterial}
                            autoFocus
                        >
                            Back
                        </button>

                        <button
                            type="button"
                            className="booking-dialog-primary"
                            disabled={isDeletingMaterial}
                            onClick={handleConfirmDeleteMaterial}
                        >
                            {isDeletingMaterial ? 'Deleting...' : 'Delete material'}
                        </button>
                    </div>
                </BookingDialog>
            )}

            <Footer />
        </>
    )
}

export default TutorMaterialsPage