import Header from '../../../shared/layout/Header.jsx'
import Footer from  '../../../shared/layout/Footer.jsx'
import { ArrowLeft } from 'lucide-react'
import { Link, useParams } from 'react-router-dom'
import TutorProfileHeader from '../components/TutorProfileHeader.jsx'
import './TutorProfilePage.css'
import TutorProfileAbout from '../components/TutorProfileAbout.jsx'
import TutorBookingSummary from '../../bookings/components/TutorBookingSummary.jsx'
import TutorProfileStats from "../components/TutorProfileStats.jsx";
import TutorProfileReviews from '../components/TutorProfileReviews.jsx'
import useTutor from "../hooks/useTutor.js";

function TutorProfilePage() {
    const { userId } = useParams()
    const { tutor, status } = useTutor(userId)

    return (
        <>
            <Header />

            <main className="page-shell">
                <Link className="tutor-profile-back" to="/find-tutors">
                    <ArrowLeft size={16} aria-hidden="true" />
                    Back
                </Link>

                {status === 'loading' && <p role="status">Loading tutor profile...</p>}
                {status === 'error' && <p role="alert">Unable to load tutor profile.</p>}
                {status === 'success' && (
                    <div className="tutor-profile-layout">
                        <div className="tutor-profile-content">
                            <TutorProfileHeader tutor={tutor} />
                            <TutorProfileAbout
                                bio={tutor.bio}
                                name={tutor.name}
                                subjects={tutor.subjects}
                            />

                            <TutorProfileStats tutor={tutor} />
                            <TutorProfileReviews
                                tutorId={tutor.id}
                                tutorName={`${tutor.name ?? ''} ${tutor.surname ?? ''}`.trim()}
                            />
                        </div>

                        <TutorBookingSummary tutor={tutor} />
                    </div>
                )}
            </main>

            <Footer />
        </>

    )
}

export default TutorProfilePage
