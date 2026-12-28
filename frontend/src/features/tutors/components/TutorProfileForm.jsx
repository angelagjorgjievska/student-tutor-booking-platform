import { useRef, useState } from 'react'
import { Camera } from 'lucide-react'
import { saveMyTutorProfile, uploadMyTutorProfileImage, } from '../api/tutorApi.js'
import { getSession } from '../../../shared/utils/session.js'
import '../../auth/pages/LoginPage.css'

function TutorProfileForm({ profile, onSaved, onImageUploaded }){
    const [formData, setFormData] = useState({
        headline: profile?.headline ?? '',
        bio: profile?.bio ?? '',
        profileImageUrl: profile?.profileImageUrl ?? '',
    })

    const [status, setStatus] = useState('idle')
    const [error, setError] = useState('')

    const [isUploading, setIsUploading] = useState(false)
    const [photoError, setPhotoError] = useState('')
    const [imageError, setImageError] = useState(false)

    const fileInputRef = useRef(null)
    const user = getSession()?.user

    const fullName = `${user?.name ?? ''} ${user?.surname ?? ''}`.trim() || user?.email || 'Tutor'

    const initials = `${user?.name?.[0] ?? ''}${user?.surname?.[0] ?? ''}`.toUpperCase() || 'T'

    const isSaving = status === 'loading'

    const isBusy = isSaving || isUploading

    function handleChange(event) {
        const { name, value } = event.target

        setFormData((previous) => ({
            ...previous,
            [name]: value,
        }))

        setStatus('idle')
        setError('')
    }

    async function handlePhotoChange(event) {
        const file = event.target.files?.[0]
        event.target.value = ''

        if (!file || !profile || isBusy) return

        setPhotoError('')
        setStatus('idle')

        if (file.size > 5 * 1024 * 1024) {
            setPhotoError('Profile image must be 5MB or less.')
            return
        }

        setIsUploading(true)

        try {
            const data = await uploadMyTutorProfileImage(file)

            setFormData((previous) => ({
                ...previous,
                profileImageUrl: data.profileImageUrl,
            }))

            setImageError(false)
            onImageUploaded(data.profileImageUrl)
        } catch (error) {
            setPhotoError(
                error.code === 'ERR_NETWORK'
                    ? 'Unable to connect to the server. Please try again.'
                    : error.message || 'Unable to upload your profile image.'
            )
        } finally {
            setIsUploading(false)
        }
    }

    async function handleSave(event) {
        event.preventDefault()

        if (isBusy) return

        setError('')
        setStatus('loading')

        try {
            const savedProfile = await saveMyTutorProfile(formData, Boolean(profile))

            setFormData({
                headline: savedProfile.headline ?? '',
                bio: savedProfile.bio ?? '',
                profileImageUrl: savedProfile.profileImageUrl ?? '',
            })

            onSaved(savedProfile)
            setStatus('success')
        } catch (error) {
            setError(
                error.code === 'ERR_NETWORK'
                    ? 'Unable to connect to the server. Please try again.'
                    : error.message || 'Unable to save your profile.'
            )
            setStatus('error')
        }
    }

    return (
        <form
            className="login-form tutor-profile-form"
            onSubmit={handleSave}
            aria-busy={isBusy}
        >
            <div className="tutor-profile-photo">
                <span className="tutor-profile-photo-avatar" aria-hidden="true">
                     {formData.profileImageUrl && !imageError ? (
                         <img
                             src={formData.profileImageUrl}
                             alt=""
                             width={88}
                             height={88}
                             onError={() => setImageError(true)}
                         />
                     ) : (
                         initials
                     )}
                </span>

                <div className="tutor-profile-photo-details">
                    <strong>{fullName}</strong>
                    <p>{user?.email}</p>

                    <input
                        ref={fileInputRef}
                        type="file"
                        accept="image/jpeg,image/png"
                        onChange={handlePhotoChange}
                        disabled={!profile || isBusy}
                        hidden
                    />

                    <button
                        type="button"
                        className="tutor-profile-photo-button"
                        onClick={() => fileInputRef.current?.click()}
                        disabled={!profile || isBusy}
                    >
                        <Camera size={17} aria-hidden="true" />
                        {isUploading ? 'Uploading...' : 'Change photo'}
                    </button>

                    {!profile && (
                        <p className="tutor-subject-help">
                            Create your profile to upload a photo.
                        </p>
                    )}
                </div>
            </div>


            {photoError && (
                <p className="login-error" role="alert">
                    {photoError}
                </p>
            )}

            <div className="tutor-profile-section-heading">
                <h2 id="tutor-profile-information-heading">
                    Profile information
                </h2>
            </div>

            <p className="tutor-profile-section-description">
                Help students get to know you and your teaching approach.
            </p>

            <label htmlFor="tutor-headline">Headline</label>
            <input
                id="tutor-headline"
                name="headline"
                type="text"
                maxLength={120}
                placeholder="Mathematics tutor specialising in algebra"
                value={formData.headline}
                onChange={handleChange}
                disabled={isBusy}
            />

            <label htmlFor="tutor-bio">About you</label>
            <textarea
                id="tutor-bio"
                name="bio"
                rows={7}
                maxLength={2000}
                placeholder="Tell students about your experience and teaching approach."
                value={formData.bio}
                onChange={handleChange}
                disabled={isBusy}
            />

            {error && (
                <p className="login-error" role="alert">{error}</p>
            )}

            {status === 'success' && (
                <p className="login-success" role="status">
                    Your tutor profile has been saved.
                </p>
            )}

            <button type="submit" disabled={isBusy}>
                {isSaving
                    ? 'Saving...'
                    : profile
                        ? 'Save changes'
                        : 'Create profile'}
            </button>
        </form>
    )
}

export default TutorProfileForm
