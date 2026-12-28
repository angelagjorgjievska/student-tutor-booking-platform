import { formatCurrency } from '../../../shared/utils/formatters.js'

function BookingReviewSummary({ tutor, subject, slot, topic }){
    const tutorName = `${tutor.name ?? ''} ${tutor.surname ?? ''}`.trim()

    const dateLabel = new Intl.DateTimeFormat('en-US', {
        weekday: 'long',
        month: 'long',
        day: 'numeric',
        year: 'numeric'
    }).format(new Date(slot.start))

    const startTime = slot.start.slice(11, 16)
    const endTime = slot.end.slice(11, 16)

    return(
        <>
            <dl className="booking-review-details">
                <div>
                    <dt>Tutor</dt>
                    <dd>{tutorName}</dd>
                </div>

                <div>
                    <dt>Subject</dt>
                    <dd>{subject.subjectName}</dd>
                </div>

                <div>
                    <dt>Date</dt>
                    <dd>{dateLabel}</dd>
                </div>

                <div>
                    <dt>Time</dt>
                    <dd>{startTime} – {endTime}</dd>
                </div>

                <div>
                    <dt>Lesson topic</dt>
                    <dd className="booking-review-topic">
                        {topic}
                    </dd>
                </div>

                <div>
                    <dt>Payment</dt>
                    <dd>
                        Demo card payment
                    </dd>
                </div>
            </dl>

            <div className="booking-review-total">
                <span>Total</span>

                <strong>
                    {subject.price != null
                        ? formatCurrency(subject.price)
                        : `Price unavailable`
                    }
                </strong>
            </div>
        </>
    )
}

export default BookingReviewSummary
