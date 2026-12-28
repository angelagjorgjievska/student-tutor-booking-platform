import { Link } from 'react-router-dom'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import TutorSidebar from '../../../shared/layout/TutorSidebar.jsx'
import TutorProfileReviews from '../../tutors/components/TutorProfileReviews.jsx'
import useMyTutorProfile from '../../tutors/hooks/useMyTutorProfile.js'
import '../../dashboard/pages/StudentDashboardPage.css'
import '../../tutors/pages/TutorProfilePage.css'
import './TutorReviewsPage.css'

function TutorReviewsPage() {
    const { profile, status, error } = useMyTutorProfile()

    return (
        <>
            <Header />

            <main className="page-shell student-dashboard-page tutor-reviews-page">
                <TutorSidebar />

                <div className="student-dashboard-content">
                    <div className="student-dashboard-heading">
                        <h1>Student reviews</h1>
                        <p>
                            See what students say about learning with you.
                        </p>
                    </div>

                    {status === 'loading' && (
                        <p role="status">Loading your profile...</p>
                    )}

                    {status === 'error' && (
                        <p role="alert">{error}</p>
                    )}

                    {status === 'success' && (
                        profile ? (
                            <TutorProfileReviews
                                tutorId={profile.id}
                                variant="workspace"
                            />
                        ) : (
                            <div>
                                <p>
                                    Create your tutor profile to start
                                    receiving student reviews.
                                </p>

                                <Link to="/tutor/profile">
                                    Go to My profile
                                </Link>
                            </div>
                        )
                    )}
                </div>
            </main>

            <Footer />
        </>
    )
}

export default TutorReviewsPage
