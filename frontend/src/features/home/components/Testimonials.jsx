function Testimonials() {
    const testimonials = [
        {
            id: 1,
            quote:
                'My tutor helped me finally understand calculus concepts that had confused me for months.',
            name: 'Aiden Torres',
            details: 'High School Junior · AP Calculus',
            initials: 'AT',
        },
        {
            id: 2,
            quote:
                'The lessons were patient, structured, and focused exactly on what I needed to improve.',
            name: 'Mei-Ling Ho',
            details: 'College Sophomore · French',
            initials: 'MH',
        },
        {
            id: 3,
            quote:
                'Every session was tailored to my project instead of following a generic curriculum.',
            name: 'Darius Webb',
            details: 'Software Engineering Student',
            initials: 'DW',
        },
    ]

    return(
        <section className="testimonials">
            <div className="testimonials-heading">
                <h2>Students love TutorFlow</h2>
                <p>Real stories, real results</p>
            </div>

            <div className="testimonial-grid">
                {testimonials.map((testimonial) => (
                    <article className="testimonial-card" key={testimonial.id}>
                        <span className="quote-mark" aria-hidden="true">
                            “
                        </span>

                        <p className="testimonial-quote">
                            {testimonial.quote}
                        </p>

                        <div className="testimonial-author">
                            <div className="testimonial-avatar">
                                {testimonial.initials}
                            </div>
                            <div>
                                <strong>{testimonial.name}</strong>
                                <span>{testimonial.details}</span>
                            </div>
                        </div>
                    </article>
                ))}
            </div>
        </section>
    )
}

export default Testimonials