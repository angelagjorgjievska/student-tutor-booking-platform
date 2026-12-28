import { Link } from 'react-router-dom'
import { ArrowRight, Text, Link2, FileText, ExternalLink, Download, Trash2 } from 'lucide-react'
import useMaterialDownload from '../hooks/useMaterialDownload.js'

function StudentLessonMaterialsCard({ lesson,
                                        participantName = lesson.tutorName,
                                        detailsBasePath = '/student/bookings',
                                        onDeleteMaterial,
                                        isDeletingMaterial = false,}) {
    const {
        downloadingMaterialId,
        downloadError,
        handleDownloadMaterial,
    } = useMaterialDownload()

    const dateLabel = new Intl.DateTimeFormat('en-US', {
        month: 'short',
        day: 'numeric',
        year: 'numeric',
    }).format(new Date(lesson.startTime))

    const startTime = lesson.startTime.slice(11, 16)
    const endTime = lesson.endTime.slice(11, 16)

    return (
        <article className="student-materials-card">
            <header className="student-materials-card-header">
                <div>
                    <h2>{lesson.subjectName}</h2>

                    <p className="student-materials-tutor">
                        {participantName}
                    </p>

                    <p className="student-materials-session-time">
                        <time dateTime={lesson.startTime}>
                            {dateLabel}
                        </time>
                        {' · '}
                        {startTime}–{endTime}
                    </p>
                </div>

                <span className="student-materials-count">
                    {lesson.materials.length}{' '}
                    {lesson.materials.length === 1 ? 'material' : 'materials'}
                </span>
            </header>

            <ul className="student-material-items">
                {lesson.materials.map((material) => (
                    <li
                        key={material.id}
                        className="student-material-item"
                    >
            <span
                className="student-material-icon"
                aria-hidden="true"
            >
                {material.type === 'TEXT' && <Text size={18} />}
                {material.type === 'LINK' && <Link2 size={18} />}
                {material.type === 'FILE' && <FileText size={18} />}
            </span>

                        <div className="student-material-content">
                            <h3>{material.title}</h3>

                            {material.type === 'TEXT' && (
                                <p className="student-material-text">
                                    {material.content}
                                </p>
                            )}

                            {material.type === 'LINK' && (
                                <p className="student-material-url">
                                    {material.content}
                                </p>
                            )}

                            {material.type === 'FILE' && (
                                <p className="student-material-filename">
                                    {material.originalFileName || 'Lesson file'}
                                </p>
                            )}
                        </div>

                        <div className="student-material-actions">
                            {material.type === 'LINK' && (
                                <a
                                    href={material.content}
                                    target="_blank"
                                    rel="noopener noreferrer"
                                    className="student-material-action"
                                >
                                    Open link
                                    <ExternalLink size={14} aria-hidden="true" />
                                </a>
                            )}

                            {material.type === 'FILE' && (
                                <button
                                    type="button"
                                    className="student-material-action"
                                    disabled={
                                        downloadingMaterialId !== null ||
                                        isDeletingMaterial
                                    }
                                    aria-busy={downloadingMaterialId === material.id}
                                    onClick={() => handleDownloadMaterial(material)}
                                >
                                    <Download size={14} aria-hidden="true" />

                                    {downloadingMaterialId === material.id
                                        ? 'Downloading...'
                                        : 'Download'}
                                </button>
                            )}

                            {onDeleteMaterial && (
                                <button
                                    type="button"
                                    className="student-material-action"
                                    disabled={
                                        isDeletingMaterial ||
                                        downloadingMaterialId === material.id
                                    }
                                    onClick={() => onDeleteMaterial(material)}
                                    aria-label={`Delete ${material.title}`}
                                >
                                    <Trash2 size={15} aria-hidden="true" />
                                    Delete
                                </button>
                            )}
                        </div>
                    </li>
                ))}
            </ul>

            {downloadError && (
                <p className="student-material-download-error" role="alert">
                    {downloadError}
                </p>
            )}

            <footer className="student-materials-card-footer">
                <Link to={`${detailsBasePath}/${lesson.bookingId}`}>
                    View lesson details
                    <ArrowRight size={16} aria-hidden="true" />
                </Link>
            </footer>
        </article>
    )
}

export default StudentLessonMaterialsCard