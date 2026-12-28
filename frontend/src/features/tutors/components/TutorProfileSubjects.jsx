import { formatCurrency } from '../../../shared/utils/formatters.js'

function TutorProfileSubjects({ subjects }) {
    const items = subjects ?? []

    if (items.length === 0) return null

    return (
        <div className="tutor-profile-subjects">
            <h3>Subjects</h3>
            <ul className="tutor-profile-subject-tags">
                {items.map((subject) => (
                    <li key={subject.subjectId}>
                        <span>{subject.subjectName}</span>
                        <span className="tutor-profile-subject-price">
                            <strong>
                                {subject.price != null
                                    ? formatCurrency(subject.price)
                                    : 'Price unavailable'}
                            </strong>
                            {subject.price != null && <small> / lesson</small>}
                        </span>
                    </li>
                ))}
            </ul>
        </div>
    )
}

export default TutorProfileSubjects
