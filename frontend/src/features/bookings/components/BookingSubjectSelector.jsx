function BookingSubjectSelector({
    subjects,
    selectedSubjectId,
    onSubjectChange,
}) {
    const items = subjects ?? []

    return (
        <fieldset className="booking-subject-selector">
            <legend>Select subject</legend>

            {items.length === 0 ? (
                <p>No subjects available for this tutor.</p>
            ) : (
                <div className="booking-subject-options">
                    {items.map((subject) => {
                        const isSelected =
                            subject.subjectId === selectedSubjectId

                        return (
                            <button
                                key={subject.subjectId}
                                type="button"
                                className={`booking-subject-button ${
                                    isSelected ? 'is-selected' : ''
                                }`}
                                aria-pressed={isSelected}
                                onClick={() =>
                                    onSubjectChange(subject.subjectId)
                                }
                            >
                                {subject.subjectName}
                            </button>
                        )
                    })}
                </div>
            )}
        </fieldset>
    )
}

export default BookingSubjectSelector