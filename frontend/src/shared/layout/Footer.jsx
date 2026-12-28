import { Link } from 'react-router-dom'

function Footer() {
    return(
        <footer className="site-footer">
            <div className="footer-content">
                <div className="footer-brand">
                    <a href="/">TutorFlow</a>
                    <p>
                        Connecting students with expert tutors for personalized learning.
                    </p>
                </div>

                <div className="footer-links">
                    <div>
                        <h3>Platform</h3>
                        <a href="/find-tutors">Find Tutors</a>
                        <a href="/register">Become a Tutor</a>
                        <Link to="/#how-it-works">
                            How It Works
                        </Link>
                        <Link to="/faq">FAQ</Link>
                    </div>
                    <div>
                        <h3>Subjects</h3>
                        <a href="/find-tutors?search=Mathematics">Mathematics</a>
                        <a href="/find-tutors?search=Programming">Programming</a>
                        <a href="/find-tutors?search=Languages">Languages</a>
                    </div>
                    <div>
                        <h3>Company</h3>
                        <a href="/about">About Us</a>
                        <a href="/contact">Contact Us</a>
                        <a href="/privacy">Privacy Policy</a>
                    </div>
                </div>
            </div>

            <div className="footer-bottom">
                <p>&copy; 2026 TutorFlow. All rights reserved.</p>

                <div>
                    <a href="/privacy">Privacy Policy</a>
                    <a href="/terms">Terms of Service</a>
                </div>
            </div>

        </footer>
    )
}

export default Footer
