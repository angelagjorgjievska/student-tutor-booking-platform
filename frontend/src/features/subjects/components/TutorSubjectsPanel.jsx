import { useState } from 'react'
import { BookOpen, Pencil, Plus, Trash2 } from 'lucide-react'
import AddTutorSubjectDialog from './AddTutorSubjectDialog.jsx'
import EditTutorSubjectPriceDialog from './EditTutorSubjectPriceDialog.jsx'
import RemoveTutorSubjectDialog from './RemoveTutorSubjectDialog.jsx'
import RequestSubjectDialog from './RequestSubjectDialog.jsx'
import { formatCurrency } from '../../../shared/utils/formatters.js'

function TutorSubjectsPanel({
                                profile,
                                onSubjectAdded,
                                onSubjectUpdated,
                                onSubjectRemoved,
                                onSubjectRequested,
                            }) {
    const [isAddOpen, setIsAddOpen] = useState(false)
    const [editingSubject, setEditingSubject] = useState(null)
    const [removingSubject, setRemovingSubject] = useState(null)
    const [isRequestOpen, setIsRequestOpen] = useState(false)

    const subjects = profile?.subjects ?? []

    function handleAdded(addedSubject) {
        onSubjectAdded(addedSubject)
        setIsAddOpen(false)
    }

    function handleUpdated(updatedSubject) {
        onSubjectUpdated(updatedSubject)
        setEditingSubject(null)
    }

    function handleRemoved(subjectId) {
        onSubjectRemoved(subjectId)
        setRemovingSubject(null)
    }

    function handleRequested() {
        setIsRequestOpen(false)
        onSubjectRequested?.()
    }

    return (
        <section
            className="tutor-profile-panel tutor-subjects-panel"
            aria-labelledby="tutor-subjects-heading"
        >
            <div className="tutor-profile-section-heading">
                <h2 id="tutor-subjects-heading">Subjects &amp; prices</h2>
                <BookOpen size={22} aria-hidden="true" />
            </div>

            <p className="tutor-profile-section-description">
                Set your price for each subject. All lessons last one hour.
            </p>

            {!profile ? (
                <p className="tutor-profile-empty">
                    Create your profile first, then add the subjects you teach.
                </p>
            ) : subjects.length === 0 ? (
                <p className="tutor-profile-empty">
                    You haven't added any subjects yet.
                </p>
            ) : (
                <ul className="tutor-profile-subject-list">
                    {subjects.map((subject) => (
                        <li
                            key={subject.subjectId}
                            className="tutor-profile-subject-row"
                        >
                            <div className="tutor-profile-subject-info">
                                <strong>{subject.subjectName}</strong>
                            </div>

                            <div className="tutor-profile-subject-actions">
                                <div className="tutor-profile-subject-price">
                                    <strong>{formatCurrency(subject.price)}</strong>
                                </div>

                                <button
                                    type="button"
                                    className="tutor-subject-action"
                                    onClick={() => setEditingSubject(subject)}
                                    aria-label={`Edit price for ${subject.subjectName}`}
                                    title="Edit price"
                                >
                                    <Pencil size={16} aria-hidden="true" />
                                </button>

                                <button
                                    type="button"
                                    className="tutor-subject-action"
                                    onClick={() => setRemovingSubject(subject)}
                                    aria-label={`Remove ${subject.subjectName}`}
                                    title="Remove subject"
                                >
                                    <Trash2 size={16} aria-hidden="true" />
                                </button>
                            </div>
                        </li>
                    ))}
                </ul>
            )}

            <button
                type="button"
                className="tutor-subjects-add"
                onClick={() => setIsAddOpen(true)}
                disabled={!profile}
            >
                <Plus size={18} aria-hidden="true" />
                Add subject
            </button>

            <button
                type="button"
                className="tutor-subject-request"
                onClick={() => setIsRequestOpen(true)}
            >
                Can't find your subject? Request one
            </button>

            {isAddOpen && (
                <AddTutorSubjectDialog
                    subjects={subjects}
                    onClose={() => setIsAddOpen(false)}
                    onAdded={handleAdded}
                />
            )}

            {editingSubject && (
                <EditTutorSubjectPriceDialog
                    subject={editingSubject}
                    onClose={() => setEditingSubject(null)}
                    onUpdated={handleUpdated}
                />
            )}

            {removingSubject && (
                <RemoveTutorSubjectDialog
                    subject={removingSubject}
                    onClose={() => setRemovingSubject(null)}
                    onRemoved={handleRemoved}
                />
            )}

            {isRequestOpen && (
                <RequestSubjectDialog
                    onClose={() => setIsRequestOpen(false)}
                    onRequested={handleRequested}
                />
            )}
        </section>
    )
}

export default TutorSubjectsPanel