import { useState } from 'react'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import TutorSidebar from '../../../shared/layout/TutorSidebar.jsx'
import TutorProfileForm from '../components/TutorProfileForm.jsx'
import useMyTutorProfile from '../hooks/useMyTutorProfile.js'
import '../../dashboard/pages/StudentDashboardPage.css'
import './TutorMyProfilePage.css'
import TutorSubjectsPanel from '../../subjects/components/TutorSubjectsPanel.jsx'
import { updateSessionUser } from '../../../shared/utils/session.js'
import { Link } from 'react-router-dom'
import { ArrowUpRight } from 'lucide-react'
import TutorSubjectRequestsSection from '../../subjects/components/TutorSubjectRequestsSection.jsx'


function TutorMyProfilePage() {
    const {profile, setProfile, status, error} = useMyTutorProfile()
    const [subjectRequestsVersion, setSubjectRequestsVersion] = useState(0)

    function handleSubjectAdded(addedSubject) {
        setProfile((previous) => {
            if(!previous) return previous

            return {
                ...previous,
                subjects: [
                    ...(previous.subjects ?? []),
                    addedSubject,
                ]
            }
        })
    }

    function handleSubjectUpdated(updatedSubject) {
        setProfile((previous) => {
            if (!previous) return previous

            return {
                ...previous,
                subjects: (previous.subjects ?? []).map((subject) =>
                    subject.subjectId === updatedSubject.subjectId
                        ? updatedSubject
                        : subject
                ),
            }
        })
    }

    function handleSubjectRemoved(subjectId) {
        setProfile((previous) => {
            if (!previous) return previous

            return {
                ...previous,
                subjects: (previous.subjects ?? []).filter(
                    (subject) => subject.subjectId !== subjectId
                ),
            }
        })
    }

    function handleProfileImageUploaded(imageUrl) {
        setProfile((previous) => {
            if (!previous) return previous

            return {
                ...previous,
                profileImageUrl: imageUrl,
            }
        })

        updateSessionUser({
            profileImageUrl: imageUrl,
        })
    }

    return(
        <>
            <Header />
            <main className="page-shell student-dashboard-page">
                <TutorSidebar />

                <div className="student-dashboard-content">
                    <div className="student-dashboard-heading tutor-profile-page-heading">
                        <div>
                            <h1>My profile</h1>
                            <p>
                                Your introduction and teaching offer, together in one place.
                            </p>
                        </div>

                        {profile && (
                            <Link
                                to={`/tutors/${profile.userId}`}
                                target="_blank"
                                rel="noopener noreferrer"
                                className="tutor-profile-public-link"
                                aria-label="View public profile (opens in a new tab)"
                                title="Opens your saved public profile in a new tab"
                            >
                                <ArrowUpRight size={18} aria-hidden="true" />
                                View public profile
                            </Link>
                        )}
                    </div>

                    {status === 'loading' && (
                        <p role="status">Loading your profile...</p>
                    )}

                    {status === 'error' && (
                        <p role="alert">{error}</p>
                    )}

                    {status === 'success' && (
                        <>
                            <div className="tutor-profile-grid">
                                <section
                                    className="tutor-profile-panel"
                                    aria-labelledby="tutor-profile-information-heading"
                                >
                                    <TutorProfileForm
                                        profile={profile}
                                        onSaved={setProfile}
                                        onImageUploaded={handleProfileImageUploaded}
                                    />
                                </section>

                                <TutorSubjectsPanel
                                    profile={profile}
                                    onSubjectAdded={handleSubjectAdded}
                                    onSubjectUpdated={handleSubjectUpdated}
                                    onSubjectRemoved={handleSubjectRemoved}
                                    onSubjectRequested={() => setSubjectRequestsVersion((version) => version + 1)}
                                />
                            </div>
                            <TutorSubjectRequestsSection key={subjectRequestsVersion} />
                        </>
                    )}
                </div>

            </main>

            <Footer />
        </>
    )

}

export default TutorMyProfilePage
