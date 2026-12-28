import { Clock, Star, ArrowRight, Heart } from 'lucide-react'
import { formatCurrency, formatNumber, formatRating } from '../../../shared/utils/formatters.js'
import { Link } from 'react-router-dom'
import {getSession} from "../../../shared/utils/session.js";
import {useEffect, useState} from "react";
import {getSavedTutorStatus, updateSavedTutor} from "../../tutors/api/savedTutorApi.js";

function TutorBookingSummary({ tutor }) {
    const session = getSession()
    const isStudent = session?.user?.role === 'STUDENT'

    const [isSaved, setIsSaved] = useState(false)
    const [savedStatus, setSavedStatus] = useState('loading')
    const [savedError, setSavedError] = useState('')
    const [isUpdatingSaved, setIsUpdatingSaved] = useState(false)

    useEffect(() => {
        if(!isStudent) return

        const controller = new AbortController()

        // eslint-disable-next-line react-hooks/set-state-in-effect -- Reload saved status when the tutor or student access changes.
        setSavedStatus('loading')
        setSavedError('')

        getSavedTutorStatus(tutor.id, controller.signal)
            .then((data) => {
                if(controller.signal.aborted) return

                setIsSaved(data)
                setSavedStatus('success')
            })
            .catch((error) => {
                if (controller.signal.aborted) return

                setSavedError(error.message || 'Unable to check saved tutor status.')
                setSavedStatus('error')
            })

        return () => controller.abort()
    }, [tutor.id, isStudent]);

    async function handleToggleSavedTutor() {
        if(!isStudent || savedStatus !== 'success' || isUpdatingSaved) return

        const shouldSave = !isSaved

        setSavedError('')
        setIsUpdatingSaved(true)

        try {
            await updateSavedTutor(tutor.id, shouldSave)

            setIsSaved(shouldSave)
        } catch (error) {
            setSavedError(error.message || 'Unable to update saved tutor.')
        } finally {
            setIsUpdatingSaved(false)
        }
    }

    const prices = (tutor.subjects ?? [])
        .filter((subject) => subject.price != null)
        .map((subject) => Number(subject.price))
        .filter((price) => Number.isFinite(price))

    const minPrice = prices.length > 0 ? Math.min(...prices) : null

    const rating = Math.max(0, Math.min(5, Number(tutor.averageRating) || 0))
    const reviewCount = tutor.reviewCount ?? 0

    const nextSlot = tutor.nextAvailableSlot
        ? new Date(tutor.nextAvailableSlot)
        : null

    const nextAvailableText =
        nextSlot && Number.isFinite(nextSlot.getTime())
            ? new Intl.DateTimeFormat('en-GB', {
                day: 'numeric',
                month: 'short',
                hour: '2-digit',
                minute: '2-digit',
                hour12: false,
            }).format(nextSlot)
            : 'No slots yet'

    let saveButtonLabel = isSaved ? 'Saved' : 'Save tutor'

    if(savedStatus === 'loading'){
        saveButtonLabel = 'Checking...'
    }

    if(isUpdatingSaved){
        saveButtonLabel = 'Updating...'
    }

    return (
        <aside className="tutor-booking-summary" aria-label="Booking information">
            <div className="tutor-booking-price">
                {minPrice !== null ? (
                    <>
                        <span>From</span>
                        <div>
                            <strong>{formatCurrency(minPrice)}</strong>
                            <small>/ lesson</small>
                        </div>
                    </>
                ) : (
                    <p>Price unavailable</p>
                )}
            </div>
            <div className="tutor-booking-rating">
                <span className="rating-stars" aria-hidden="true">
                    {[1, 2, 3, 4, 5].map((star) => {
                        const fillPercentage = Math.max(0, Math.min(1, rating - (star - 1))) * 100
                        return (
                            <span className="rating-star-slot" key={star}>
                                <Star size={14} className="rating-star-base" />
                                <span
                                    className="rating-star-fill"
                                    style={{ width: `${fillPercentage}%` }}
                                >
                                    <Star size={14} fill="currentColor" />
                                </span>
                            </span>
                        )
                    })}
                </span>
                <strong>{formatRating(rating)}</strong>
                <small>
                    ({formatNumber(reviewCount)})
                </small>
            </div>
            <div className="tutor-booking-availability">
                <span>
                    <Clock size={16} aria-hidden="true" />
                    Next available
                </span>
                <strong>{nextAvailableText}</strong>
            </div>

            <div className="tutor-booking-actions">
                <Link
                    className="book-button"
                    to={`/tutors/${tutor.userId}/book`}
                >
                    Book a session
                    <ArrowRight size={16} aria-hidden="true" />
                </Link>


                {isStudent && (
                    <button
                        className="profile-button save-tutor-button"
                        type="button"
                        disabled={savedStatus !== 'success' || isUpdatingSaved}
                        aria-pressed={isSaved}
                        onClick={handleToggleSavedTutor}
                    >
                        <Heart
                            size={16}
                            aria-hidden="true"
                            fill={isSaved ? 'currentColor' : 'none'}
                        />
                        {saveButtonLabel}
                    </button>
                )}

                {!session && (
                    <Link
                        className="profile-button save-tutor-button"
                        to="/login"
                        state={{ from: `/tutors/${tutor.userId}` }}
                    >
                        <Heart size={16} aria-hidden="true" />
                        Sign in to save
                    </Link>
                )}

                {savedError && (
                    <p className="saved-tutor-error" role="alert">
                        {savedError}
                    </p>
                )}

            </div>

            <p className="tutor-booking-policy">
                Cancellation allowed up to 6 hours before the session
            </p>
        </aside>
    )
}

export default TutorBookingSummary
