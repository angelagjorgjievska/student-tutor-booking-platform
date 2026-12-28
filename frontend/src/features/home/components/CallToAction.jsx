import { Link } from 'react-router-dom'

function CallToAction() {
    return(
        <section className="cta-section">
            <div className="cta-content">
                <h2>Ready to start learning?</h2>

                <p>
                    Find the right tutor and book your first session today.
                </p>

                <div className="cta-actions">
                    <Link className="cta-primary" to="/find-tutors">
                        Browse Tutors
                    </Link>

                    <Link className="cta-secondary" to="/register">
                        Become a Tutor
                    </Link>
                </div>


            </div>
        </section>
    )
}

export default CallToAction
