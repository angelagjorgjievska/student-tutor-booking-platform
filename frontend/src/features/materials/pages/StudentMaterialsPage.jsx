import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import StudentSidebar from '../../../shared/layout/StudentSidebar.jsx'
import { useEffect, useState } from 'react'
import { getStudentMaterials } from '../api/lessonMaterialApi.js'
import StudentLessonMaterialsCard from '../components/StudentLessonMaterialsCard.jsx'
import { X, BookOpen, UserRound } from 'lucide-react'
import '../../bookings/pages/MyBookingsPage.css'
import './StudentMaterialsPage.css'

function StudentMaterialsPage() {
    const [lessons, setLessons] = useState([])
    const [materialsStatus, setMaterialsStatus] = useState('loading')
    const [materialsError, setMaterialsError] = useState('')
    const [selectedSubjectId, setSelectedSubjectId] = useState('')
    const [selectedTutorId, setSelectedTutorId] = useState('')

    useEffect(() => {
        const controller = new AbortController()

        async function loadMaterials() {
            try{
                const data = await getStudentMaterials(controller.signal)

                if (controller.signal.aborted) return

                setLessons(data)
                setMaterialsStatus('success')
            }catch (error) {
                if (controller.signal.aborted) return

                setMaterialsError(error.message || 'Unable to load lesson materials.')

                setMaterialsStatus('error')
            }
        }

        loadMaterials()

        return () => controller.abort()
    }, [])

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

    )

    const tutorOptions = Array.from(
        new Map(
            lessons.map((lesson) => [
                lesson.tutorId,
                {
                    id: lesson.tutorId,
                    name: lesson.tutorName,
                },
            ])
        ).values()
    )

    const filteredLessons = lessons.filter((lesson) => {
        const matchesSubject = selectedSubjectId === '' || String(lesson.subjectId) === selectedSubjectId

        const matchesTutor = selectedTutorId === '' || String(lesson.tutorId) === selectedTutorId

        return matchesSubject && matchesTutor
    })

    const hasActiveFilters = selectedSubjectId !== '' || selectedTutorId !== ''

    function handleClearFilters(){
        setSelectedSubjectId('')
        setSelectedTutorId('')
    }

    return(
        <>
            <Header/>

            <main className="page-shell my-bookings-page student-materials-page">
                <StudentSidebar />

                <div className="my-bookings-content">
                    <h1>Materials</h1>

                    <p className="student-materials-subtitle">
                        Notes, links and files shared by your tutors.
                    </p>

                    {materialsStatus === 'success' && lessons.length > 0 && (
                        <div className="student-materials-filters">
                            <label
                                className="student-materials-filter"
                                data-active={selectedSubjectId !== ''}
                            >
                                <BookOpen size={18} aria-hidden="true" />
                                <span className="student-materials-filter-label">Subject</span>

                                <select
                                    value={selectedSubjectId}
                                    onChange={(event) => setSelectedSubjectId(event.target.value)}
                                >
                                    <option value="">All subjects</option>

                                    {subjectOptions.map((subject) => (
                                        <option key={subject.id} value={subject.id}>
                                            {subject.name}
                                        </option>
                                    ))}
                                </select>
                            </label>

                            <label
                                className="student-materials-filter"
                                data-active={selectedTutorId !== ''}
                            >
                                <UserRound size={18} aria-hidden="true" />
                                <span className="student-materials-filter-label">Tutor</span>

                                <select
                                    value={selectedTutorId}
                                    onChange={(event) =>
                                        setSelectedTutorId(event.target.value)
                                    }
                                >
                                    <option value="">All tutors</option>

                                    {tutorOptions.map((tutor) => (
                                        <option key={tutor.id} value={tutor.id}>
                                            {tutor.name}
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

                    {materialsStatus === 'loading' && (
                        <p role="status">Loading lesson materials...</p>
                    )}

                    {materialsStatus === 'error' && (
                        <p role="alert">{materialsError}</p>
                    )}

                    {materialsStatus === 'success' && (
                        lessons.length === 0 ? (
                            <p>No materials yet.</p>
                        ) : filteredLessons.length === 0 ? (
                            <p>No materials match your filters.</p>
                        ) : (
                            <div className="student-materials-list">
                                {filteredLessons.map((lesson) => (
                                    <StudentLessonMaterialsCard
                                        key={lesson.bookingId}
                                        lesson={lesson}
                                    />
                                ))}
                            </div>
                        )
                    )}
                </div>

            </main>


            <Footer />
        </>
    )
}

export default StudentMaterialsPage