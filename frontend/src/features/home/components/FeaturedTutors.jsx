import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import TutorCard from '../../tutors/components/TutorCard.jsx'
import useSavedTutors from '../../tutors/hooks/useSavedTutors.js'
import { requestPublic } from '../../../shared/services/apiClient.js'

function FeaturedTutors() {
    const {
        savedTutors,
        savedStatus,
        savedError,
        updatingTutorIds,
        handleToggleSavedTutor,
    } = useSavedTutors()

    const [tutors, setTutors] = useState([])
    const [tutorStatus, setTutorStatus] = useState('loading')

    useEffect(() => {
        const controller = new AbortController()

        async function loadFeaturedTutors() {
            try {
                const data = await requestPublic({
                    url: '/tutors/featured',
                    signal: controller.signal,
                }, {
                    failed: 'Failed to load featured tutors.',
                })

                if (controller.signal.aborted) return

                if (!Array.isArray(data)) {
                    throw new Error('The server returned an invalid tutor list.')
                }

                setTutors(data)
                setTutorStatus('success')
            } catch {
                if (controller.signal.aborted) return

                setTutorStatus('error')
            }
        }

        void loadFeaturedTutors()

        return () => controller.abort()
    }, [])

    return (
        <section className="featured-section">
            <div className="section-heading">
                <div>
                    <h2>Featured tutors</h2>
                    <p>Top-rated tutors available this week</p>
                </div>

                <Link to="/find-tutors">View all →</Link>
            </div>

            {savedError && (
                <p className="saved-tutor-error" role="alert">
                    {savedError}
                </p>
            )}

            <div className="tutor-grid">
                {tutorStatus === 'loading' && (
                    <p className="tutors-message" role="status">
                        Loading featured tutors...
                    </p>
                )}

                {tutorStatus === 'error' && (
                    <p className="tutors-message" role="alert">
                        Featured tutors are unavailable right now.
                    </p>
                )}

                {tutorStatus === 'success' && tutors.length === 0 && (
                    <p className="tutors-message" role="status">
                        No featured tutors are available this week.
                    </p>
                )}

                {tutorStatus === 'success' && tutors.map((tutor) => (
                    <TutorCard
                        key={tutor.id}
                        tutor={tutor}
                        isSaved={savedTutors.some(
                            (saved) => saved.id === tutor.id
                        )}
                        isSaving={updatingTutorIds.includes(tutor.id)}
                        saveDisabled={
                            savedStatus !== 'success' ||
                            updatingTutorIds.includes(tutor.id)
                        }
                        onToggleSave={() => handleToggleSavedTutor(tutor)}
                    />
                ))}
            </div>
        </section>
    )
}

export default FeaturedTutors
