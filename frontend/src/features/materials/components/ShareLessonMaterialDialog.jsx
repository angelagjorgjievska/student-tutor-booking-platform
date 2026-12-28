import { useState } from 'react'
import { FileText, Link2, Type } from 'lucide-react'
import BookingDialog from '../../../shared/components/BookingDialog.jsx'
import { createBookingMaterial } from '../api/lessonMaterialApi.js'
import './ShareLessonMaterialDialog.css'

const materialTypes = [
    { value: 'TEXT', label: 'Note', icon: Type },
    { value: 'LINK', label: 'Link', icon: Link2 },
    { value: 'FILE', label: 'File', icon: FileText },
]

function ShareLessonMaterialDialog({ booking, onClose, onCreated }) {
    const [materialType, setMaterialType] = useState('TEXT')
    const [title, setTitle] = useState('')
    const [content, setContent] = useState('')
    const [file, setFile] = useState(null)
    const [isSubmitting, setIsSubmitting] = useState(false)
    const [error, setError] = useState('')

    const lessonDate = new Intl.DateTimeFormat('en-US', {
        weekday: 'short',
        month: 'short',
        day: 'numeric',
    }).format(new Date(booking.startTime))

    function handleTypeChange(type) {
        if (isSubmitting || type === materialType) return

        setMaterialType(type)
        setContent('')
        setFile(null)
        setError('')
    }

    async function handleSubmit(event) {
        event.preventDefault()

        if(isSubmitting) return

        setError('')

        if(!title.trim()) {
            setError('Enter a title.')
            return
        }

        if(materialType === 'FILE'){
            if(!file){
                setError('Choose a file to upload.')
                return
            }
        }else if(!content.trim()) {
            setError(materialType === 'LINK'
                ? 'Enter a link.'
                : 'Enter content.'
            )
            return
        }

        if(materialType === 'LINK') {
            try {
                const url = new URL(content.trim())

                if(!['http:', 'https:'].includes(url.protocol)) {
                    throw new Error('Unsupported protocol')
                }
            } catch {
                setError('Enter a valid link starting with http:// or https://.')
                return
            }
        }

        setIsSubmitting(true)

        try {
            const createdMaterial = await createBookingMaterial(
                booking.id,
                {
                    type: materialType,
                    title,
                    content,
                    file
                }
            )
            onCreated(createdMaterial)
        } catch (error) {
            setError(error.message || 'Unable to share this material.')
        } finally {
            setIsSubmitting(false)
        }
    }

    return(
        <BookingDialog
            title="Share Lesson Material"
            onClose={onClose}
            isBusy={isSubmitting}
        >
            <form
                className="share-material-form"
                onSubmit={handleSubmit}
                aria-busy={isSubmitting}
            >
                <p className="booking-dialog-description">
                    Add a note, a useful link, or a file for this lesson.
                </p>

                <div className="share-material-lesson">
                    <span>Lesson</span>

                    <p>
                        {booking.studentName}
                        {' · '}
                        {booking.subjectName}
                        {' · '}
                        {lessonDate}
                    </p>
                </div>

                <div
                    className="share-material-types"
                    role="group"
                    aria-label="Material type"
                >
                    {materialTypes.map(({ value, label, icon: Icon}) => (
                        <button
                            key={value}
                            type="button"
                            aria-pressed={materialType === value}
                            onClick={() => handleTypeChange(value)}
                            disabled={isSubmitting}
                        >
                            <Icon size={18} aria-hidden="true" />
                            {label}
                        </button>
                    ))}
                </div>

                <div className="share-material-field">
                    <label htmlFor="share-material-title">
                        Title
                    </label>

                    <input
                        id="share-material-title"
                        type="text"
                        maxLength={120}
                        placeholder="e.g. Practice exercises"
                        value={title}
                        onChange={(event) => setTitle(event.target.value)}
                        disabled={isSubmitting}
                        required
                    />
                </div>

                <div className="share-material-field">
                    {materialType === 'TEXT' && (
                        <>
                            <label htmlFor="share-material-note">
                                Note
                            </label>

                            <textarea
                                id="share-material-note"
                                rows={6}
                                maxLength={5000}
                                placeholder="Write your recap, instructions, or practice tasks."
                                value={content}
                                onChange={(event) =>
                                    setContent(event.target.value)
                                }
                                disabled={isSubmitting}
                                required
                            />
                        </>
                    )}

                    {materialType === 'LINK' && (
                        <>
                            <label htmlFor="share-material-link">
                                Link
                            </label>

                            <input
                                id="share-material-link"
                                type="url"
                                maxLength={5000}
                                placeholder="https://example.com/practice"
                                value={content}
                                onChange={(event) =>
                                    setContent(event.target.value)
                                }
                                disabled={isSubmitting}
                                required
                            />
                        </>
                    )}

                    {materialType === 'FILE' && (
                        <>
                            <label htmlFor="share-material-file">
                                File
                            </label>

                            <input
                                id="share-material-file"
                                type="file"
                                onChange={(event) =>
                                    setFile(event.target.files?.[0] ?? null)
                                }
                                disabled={isSubmitting}
                                required
                            />
                        </>
                    )}
                </div>

                {error && (
                    <p className="booking-dialog-error" role="alert">
                        {error}
                    </p>
                )}

                <div className="booking-dialog-actions">
                    <button
                        type="button"
                        className="booking-dialog-secondary"
                        onClick={onClose}
                        disabled={isSubmitting}
                    >
                        Back
                    </button>

                    <button
                        type="submit"
                        className="booking-dialog-primary"
                        disabled={isSubmitting}
                    >
                        {isSubmitting ? 'Sharing...' : 'Share material'}
                    </button>
                </div>
            </form>
        </BookingDialog>
    )
}

export default ShareLessonMaterialDialog