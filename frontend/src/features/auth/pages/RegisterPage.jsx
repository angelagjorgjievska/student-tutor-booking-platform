import { Link, useNavigate } from 'react-router-dom'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import './LoginPage.css'
import { useState } from 'react'
import { registerUser } from '../api/authApi.js'

function RegisterPage(){
    const navigate = useNavigate()

    const [status, setStatus] = useState('idle')
    const [error, setError] = useState('')

    const [formData, setFormData] = useState({
        name: '',
        surname: '',
        email: '',
        password: '',
        repeatPassword: '',
        role: 'STUDENT',
    })

    function handleChange(event) {
        const { name, value } = event.target

        setFormData((previous) => ({
            ...previous,
            [name]: value,
        }))
    }

    async function handleRegister(event) {
        event.preventDefault()

        if(status === 'loading') return

        setError('')

        if(formData.password !== formData.repeatPassword){
            setError('Passwords do not match.')
            setStatus('error')
            return
        }

        setStatus('loading')

        try {
            const user = await registerUser(formData)

            navigate('/login', {
                replace: true,
                state: {
                    registrationSuccess: true,
                    email: user.email,
                    from: user.role === 'TUTOR' ? '/tutor/profile' : '/student/dashboard',
                },
            })
        } catch (error) {
            setError(
                error.code === 'ERR_NETWORK'
                    ? 'Unable to connect to the server. Please try again.'
                    : error.message
            )
            setStatus('error')
        }

    }

    return (
        <>
            <Header />

            <main className="page-shell login-page register-page">
                <h1>Create your account</h1>
                <p>Join TutorFlow as a student or tutor.</p>

                <form
                    className="login-form"
                    onSubmit={handleRegister}
                    aria-busy={status === 'loading'}
                >
                    <fieldset
                        className="register-role-picker"
                        disabled={status === 'loading'}
                    >
                        <legend>I want to join as</legend>
                        <div className="register-role-options">
                            {['Student', 'Tutor'].map((label) => {
                                const role = label.toUpperCase()

                                return (
                                    <label className="register-role-option" key={role}>
                                        <input
                                            className="sr-only"
                                            type="radio"
                                            name="role"
                                            value={role}
                                            checked={formData.role === role}
                                            onChange={handleChange}
                                        />
                                        <span>{label}</span>
                                    </label>
                                )
                            })}
                        </div>
                    </fieldset>

                    <label htmlFor="register-name">First name</label>
                    <input
                        id="register-name"
                        name="name"
                        type="text"
                        autoComplete="given-name"
                        required
                        disabled={status === 'loading'}
                        value={formData.name}
                        onChange={handleChange}
                    />

                    <label htmlFor="register-surname">Last name</label>
                    <input
                        id="register-surname"
                        name="surname"
                        type="text"
                        autoComplete="family-name"
                        required
                        disabled={status === 'loading'}
                        value={formData.surname}
                        onChange={handleChange}
                    />

                    <label htmlFor="register-email">Email</label>
                    <input
                        id="register-email"
                        name="email"
                        type="email"
                        autoComplete="email"
                        required
                        disabled={status === 'loading'}
                        value={formData.email}
                        onChange={handleChange}
                    />

                    <label htmlFor="register-password">Password</label>
                    <input
                        id="register-password"
                        name="password"
                        type="password"
                        autoComplete="new-password"
                        minLength={8}
                        required
                        disabled={status === 'loading'}
                        value={formData.password}
                        onChange={handleChange}
                    />

                    <label htmlFor="register-repeat-password">
                        Confirm password
                    </label>
                    <input
                        id="register-repeat-password"
                        name="repeatPassword"
                        type="password"
                        autoComplete="new-password"
                        minLength={8}
                        required
                        disabled={status === 'loading'}
                        value={formData.repeatPassword}
                        onChange={handleChange}
                    />

                    {error && (
                        <p className="login-error" role="alert">
                            {error}
                        </p>
                    )}

                    <button
                        type="submit"
                        disabled={status === 'loading'}
                    >
                        {status === 'loading' ? 'Creating account...' : 'Create account'}
                    </button>

                </form>

                <p className="register-signin">
                    Already have an account?{' '}
                    <Link to="/login">Sign in</Link>
                </p>
            </main>

            <Footer />
        </>
    )
}

export default RegisterPage
