import { useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import { loginUser } from '../api/authApi.js'
import './LoginPage.css'

function LoginPage() {
    const navigate = useNavigate()
    const location = useLocation()

    const [email, setEmail] = useState(location.state?.email ?? '')
    const [password, setPassword] = useState('')
    const [status, setStatus] = useState('idle')
    const [error, setError] = useState('')

    async function handleLogin(event) {
        event.preventDefault()

        if (status === 'loading') return

        setStatus('loading')
        setError('')

        try {
            const { token, user } = await loginUser({ email, password })

            sessionStorage.setItem(
                'tutorflow-session',
                JSON.stringify({ token, user })
            )

            const dashboardPath = {
                STUDENT: '/student/dashboard',
                TUTOR: '/tutor/dashboard',
                ADMIN: '/admin/dashboard',
            }[user.role] ?? '/'

            navigate(location.state?.from ?? dashboardPath, {
                replace: true,
            })
        } catch (error) {
            setError(error.message || 'Unable to sign in.')
            setStatus('error')
        }
    }

    return (
        <>
            <Header />

            <main className="page-shell login-page">
                <h1>Welcome back</h1>
                <p>Sign in to access your TutorFlow account</p>

                <form className="login-form" onSubmit={handleLogin}>
                    {location.state?.registrationSuccess && (
                        <p className="login-success" role="status">
                            Your account has been created. Please sign in.
                        </p>
                    )}

                    <label htmlFor="login-email">Email</label>
                    <input
                        id="login-email"
                        type="email"
                        autoComplete="username"
                        required
                        value={email}
                        disabled={status === 'loading'}
                        onChange={(event) => setEmail(event.target.value)}
                    />

                    <label htmlFor="login-password">Password</label>
                    <input
                        id="login-password"
                        type="password"
                        autoComplete="current-password"
                        required
                        value={password}
                        disabled={status === 'loading'}
                        onChange={(event) => setPassword(event.target.value)}
                    />

                    {error && (
                        <p className="login-error" role="alert">
                            {error}
                        </p>
                    )}

                    <button type="submit" disabled={status === 'loading'}>
                        {status === 'loading' ? 'Signing in...' : 'Sign in'}
                    </button>
                </form>
            </main>

            <Footer />
        </>
    )
}

export default LoginPage
