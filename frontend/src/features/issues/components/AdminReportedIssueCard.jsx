import { bookingIssueTypeLabels } from '../../bookings/utils/bookingStatus.js'

const lessonDateFormatter = new Intl.DateTimeFormat('en-GB', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
})

function AdminReportedIssueCard({ issue, issueStatus, onView }) {
    return (
                                    <article className="admin-issue-report">
                                        <div className="admin-issue-report-body">
                                            <div className="admin-issue-report-top">
                                                <h2 className="admin-issue-report-type">
                                                    {bookingIssueTypeLabels[issue.issueType] || 'Reported problem'}
                                                </h2>

                                                <div className="admin-issue-report-state">
        <span
            className="admin-issue-status"
            data-status={issueStatus}
        >
            {issueStatus === 'OPEN' ? 'Open' : 'Resolved'}
        </span>

                                                    {issue.reportedAt && (
                                                        <time dateTime={issue.reportedAt}>
                                                            Reported {lessonDateFormatter.format(new Date(issue.reportedAt))}
                                                        </time>
                                                    )}
                                                </div>
                                            </div>

                                            <p className="admin-issue-preview admin-issue-report-preview">
                                                {issue.issueDescription || 'No description provided.'}
                                            </p>

                                            <dl className="admin-issue-report-facts">
                                                <div>
                                                    <dt>Student</dt>
                                                    <dd>{issue.studentName || '—'}</dd>
                                                </div>

                                                <div>
                                                    <dt>Tutor</dt>
                                                    <dd>{issue.tutorName || '—'}</dd>
                                                </div>

                                                <div>
                                                    <dt>Subject</dt>
                                                    <dd>{issue.subjectName || '—'}</dd>
                                                </div>

                                                <div>
                                                    <dt>Lesson time</dt>
                                                    <dd>
                                                        {issue.startTime ? (
                                                            <>
                                                                <time dateTime={issue.startTime}>
                                                                    {lessonDateFormatter.format(new Date(issue.startTime))}
                                                                </time>
                                                                <span className="admin-issue-report-hours">
                                                                    {issue.startTime.slice(11, 16)}
                                                                    {issue.endTime && `–${issue.endTime.slice(11, 16)}`}
                                                                </span>
                                                            </>
                                                        ) : '—'}
                                                    </dd>
                                                </div>
                                            </dl>
                                        </div>

                                        <footer className="admin-issue-report-footer">
                                            <span>Booking #{issue.bookingId}</span>

                                            <button
                                                type="button"
                                                className="admin-subject-button admin-issue-report-action"
                                                onClick={() => onView(issue.id)}
                                            >
                                                View details
                                            </button>
                                        </footer>
                                    </article>
    )
}

export default AdminReportedIssueCard
