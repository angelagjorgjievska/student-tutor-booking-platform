import { useState } from 'react'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import { sendContactMessage } from '../api/contactApi.js'
import '../../auth/pages/LoginPage.css'
import './ContactPage.css'

export default function ContactPage() {
    const [status, setStatus] = useState('idle')
    const [error, setError] = useState('')
    const isSending = status === 'sending'

    async function handleSubmit(event) {
        event.preventDefault()
        if (isSending) return

        const form = event.currentTarget
        const values = Object.fromEntries(new FormData(form))

        setError('')
        setStatus('sending')

        try {
            await sendContactMessage(values)
            form.reset()
            setStatus('sent')
        } catch (error) {
            setError(error.message || 'Unable to send your message.')
            setStatus('idle')
        }
    }

    return (
        <>
            <Header />

            <main className="page-shell login-page contact-page">
                <h1>Contact Us</h1>
                <p>Have a question about TutorFlow? Send us a message and we’ll reply by email.</p>

                <form onSubmit={handleSubmit}>
                    <fieldset className="login-form contact-fields" disabled={isSending}>
                        <label htmlFor="contact-name">Full name</label>
                        <input
                            id="contact-name"
                            name="name"
                            autoComplete="name"
                            maxLength={100}
                            required
                        />

                        <label htmlFor="contact-email">Email address</label>
                        <input
                            id="contact-email"
                            name="email"
                            type="email"
                            autoComplete="email"
                            maxLength={254}
                            required
                        />

                        <label htmlFor="contact-subject">Subject</label>
                        <input id="contact-subject" name="subject" maxLength={150} required />

                        <label htmlFor="contact-message">Message</label>
                        <textarea
                            id="contact-message"
                            name="message"
                            rows={6}
                            maxLength={3000}
                            required
                        />

                        <button type="submit">
                            {isSending ? 'Sending…' : 'Send message'}
                        </button>
                    </fieldset>

                    {status === 'sent' && (
                        <p className="contact-success" role="status">Your message was sent.</p>
                    )}
                    {error && <p className="login-error contact-feedback" role="alert">{error}</p>}
                </form>
            </main>

            <Footer />
        </>
    )
}