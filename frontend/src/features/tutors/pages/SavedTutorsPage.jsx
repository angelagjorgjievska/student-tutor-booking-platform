import { Link } from 'react-router-dom'
import { Heart } from 'lucide-react'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import StudentSidebar from '../../../shared/layout/StudentSidebar.jsx'
import TutorCard from '../components/TutorCard.jsx'
import useSavedTutors from '../hooks/useSavedTutors.js'
import '../../bookings/pages/MyBookingsPage.css'
import './SavedTutorsPage.css'

function SavedTutorsPage() {
    const {
        savedTutors,
        savedStatus,
        savedError,
        updatingTutorIds,
        handleToggleSavedTutor,
    } = useSavedTutors()


    return(
        <>
            <Header />

            <main className="page-shell my-bookings-page">
                <StudentSidebar />

                <div className="my-bookings-content">
                    <h1>Saved tutors</h1>

                    {savedStatus === 'loading' && (
                        <p role="status">Loading saved tutors...</p>
                    )}

                    {savedError && (
                        <p className="saved-tutor-error" role="alert">
                            {savedError}
                        </p>
                    )}

                    {savedStatus === 'success' && (
                        savedTutors.length === 0 ? (
                            <div className="saved-tutors-empty">
                                <Heart size={28} aria-hidden="true" />

                                <p>You haven’t saved any tutors yet.</p>

                                <Link
                                    to="/find-tutors"
                                    className="profile-button"
                                >
                                    Find tutors
                                </Link>
                            </div>
                        ) : (
                            <div className="saved-tutors-grid">
                                {savedTutors.map((tutor) => (
                                    <TutorCard
                                        key={tutor.id}
                                        tutor={tutor}
                                        isSaved={true}
                                        isSaving={
                                            updatingTutorIds.includes(tutor.id)
                                        }
                                        saveDisabled={
                                            updatingTutorIds.includes(tutor.id)
                                        }
                                        onToggleSave={() =>
                                            handleToggleSavedTutor(tutor)
                                        }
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

export default SavedTutorsPage