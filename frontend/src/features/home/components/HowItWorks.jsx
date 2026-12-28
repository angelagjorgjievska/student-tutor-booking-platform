import {Search, CalendarDays, BookOpen} from 'lucide-react'

function HowItWorks(){
    const steps = [
        {
            icon: Search,
            title: 'Find a tutor',
            description: 'Search by subject, rating, or price to find the right tutor.'
        },
        {
            icon: CalendarDays,
            title: 'Book a session',
            description: 'Choose an available time and subject that work for you.',
        },
        {
            icon: BookOpen,
            title: 'Start learning',
            description: 'Join the online lesson and build real understanding.',
        }
    ]

    return(
        <section className="how-it-works" id="how-it-works">
            <h2>How TutorFlow works</h2>
            <p>Three simple steps from search to session</p>

            <div className="steps-grid">
                {steps.map((step) => {
                    const Icon = step.icon
                    return (
                        <article className="step" key={step.title}>
                            <div className="step-icon">
                                <Icon size={22}/>
                            </div>

                            <h3>{step.title}</h3>
                            <p>{step.description}</p>
                        </article>
                    )
                })}
            </div>
        </section>
    )
}

export default HowItWorks