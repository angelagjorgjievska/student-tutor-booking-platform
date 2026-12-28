import './TutorIssueResponse.css'

function TutorIssueResponse({ issue }) {
    if (!issue?.tutorResponse?.trim()) return null

    const responseDate = issue.tutorResponseUpdatedAt || issue.tutorRespondedAt

    const parsedDate = responseDate ? new Date(responseDate) : null

    const dateLabel =
        parsedDate && !Number.isNaN(parsedDate.getTime())
            ? new Intl.DateTimeFormat('en-GB', {
                day: 'numeric',
                month: 'short',
                year: 'numeric',
                hour: '2-digit',
                minute: '2-digit',
                hour12: false,
            }).format(parsedDate)
            : ''

    const wasEdited =
        issue.tutorResponseUpdatedAt &&
        issue.tutorRespondedAt &&
        new Date(issue.tutorResponseUpdatedAt).getTime() >
        new Date(issue.tutorRespondedAt).getTime()

    return (
        <div className="tutor-issue-response">
            <h3>Tutor’s response</h3>

            <p>{issue.tutorResponse}</p>

            <div className="tutor-issue-response-meta">
                {issue.tutorName && <span>{issue.tutorName}</span>}

                {dateLabel && (
                    <time dateTime={responseDate}>
                        {wasEdited ? 'Updated ' : ''}
                        {dateLabel}
                    </time>
                )}
            </div>
        </div>
    )
}

export default TutorIssueResponse