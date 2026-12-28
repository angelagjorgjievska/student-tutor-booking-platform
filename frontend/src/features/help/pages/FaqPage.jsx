import { Link } from 'react-router-dom'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import './FaqPage.css'

const sections = [
    {
        title: 'Booking a lesson',
        questions: [
            ['How do I find a tutor?', 'Use Find Tutors to search by name, subject or topic. Filter by subject, price, rating and availability, then open a tutor’s profile to view their offer and reviews.'],
            ['How do I book a lesson?', 'Sign in as a student, select a subject and an available time on the tutor’s booking page, and enter your lesson topic. Review the details and complete the demo payment to confirm. Lessons last 60 minutes.'],
            ['How long does a lesson last?', 'Each lesson lasts 60 minutes. The start and end times are shown in your booking details.'],
            ['Can I choose the topic of my lesson?', 'Yes. When booking, enter the topic or questions you would like to cover within the selected subject. This helps your tutor prepare for the lesson.'],
        ],
    },
    {
        title: 'Your lessons',
        questions: [
            ['How do I join my online lesson?', 'Open the booking details and select Join session to open Google Meet. The student and tutor use the same meeting link. Tutors should join with the Google account shown in their booking details.'],
            ['Can I reschedule a lesson?', 'A booked lesson can be rescheduled more than six hours before it starts. Choose another available time with the same tutor and confirm it. The existing demo payment is used for the new time. Other eligible bookings also show a rescheduling option in their details.'],
            ['What happens if a lesson is cancelled?', 'You can cancel before the lesson starts. If you cancel more than six hours in advance, or the tutor cancels, you can request a demo refund or choose a new time using the existing payment. Once refunded, that payment cannot be used for rescheduling. For lessons marked Not held, eligibility depends on the recorded reason.'],
            ['Where are my materials and reviews?', 'Materials shared by your tutor are available in the booking details and in Materials. After a lesson is marked Completed, you can leave a rating and an optional comment.'],
            ['How do I report a problem?', 'Select Report a problem in the booking details and describe what happened. You can follow the report and read the administrator’s decision there. Use the Open issues filter in Bookings to find bookings awaiting a resolution.'],
        ],
    },
    {
        title: 'Teaching on TutorFlow',
        questions: [
            ['How do I start offering lessons?', 'Register as a tutor, complete My profile, add subjects with their prices, and connect your Google account in Settings. Add your available times in Availability so students can book lessons.'],
            ['Why do I need to connect a Google account?', 'TutorFlow uses your permission to create Google Meet links for your lessons. If your connection needs to be renewed, reconnect from Settings. You can also change or disconnect the linked account there.'],
            ['What if my subject is missing?', 'Submit a subject request from My profile with an explanation. You can follow its status there. Once approved by an administrator, the subject becomes available to add to your offer.'],
            ['What should I do after a lesson?', 'Record whether the lesson was held. If it was not held, select the reason and provide an explanation when required. You can also share notes, links and files for the lesson and respond to student reviews.'],
        ],
    },
]

function FaqPage() {
    return (
        <>
            <Header />
            <main className="page-shell faq-page">
                <h1>Frequently asked questions</h1>
                <p className="faq-intro">Answers about booking, attending and teaching lessons on TutorFlow.</p>
                <div className="faq-sections">
                    {sections.map((section) => (
                        <section key={section.title} aria-label={section.title}>
                            <h2>{section.title}</h2>
                            <div className="faq-questions">
                                {section.questions.map(([question, answer]) => (
                                    <details key={question}>
                                        <summary>{question}</summary>
                                        <p>{answer}</p>
                                    </details>
                                ))}
                            </div>
                        </section>
                    ))}
                </div>
                <p className="faq-contact">Need more help? <Link to="/contact">Contact us</Link>.</p>
            </main>
            <Footer />
        </>
    )
}

export default FaqPage
