import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { ChevronDown, LayoutDashboard, LogOut } from 'lucide-react'
import tutorflowLogo from '../../assets/tutorflow-logo.png'
import { getSession, SESSION_UPDATED_EVENT } from '../utils/session.js'


function Header() {
    const navigate = useNavigate()

    const [user, setUser] = useState(() => getSession()?.user ?? null)
    const [isAccountOpen, setIsAccountOpen] = useState(false)

    useEffect(() => {
        function handleSessionUpdated() {
            setUser(getSession()?.user ?? null)
        }

        window.addEventListener(
            SESSION_UPDATED_EVENT,
            handleSessionUpdated
        )

        return () => {
            window.removeEventListener(
                SESSION_UPDATED_EVENT,
                handleSessionUpdated
            )
        }
    }, [])

    const fullName = user
        ? `${user.name ?? ''} ${user.surname ?? ''}`.trim()
        || user.email
        : ''

    const initials =
        `${user?.name?.[0] ?? ''}${user?.surname?.[0] ?? ''}`
            .toUpperCase()
        || user?.email?.[0]?.toUpperCase()
        || '?'

    const dashboardPath =
        user?.role === 'STUDENT'
            ? '/student/dashboard'
            : user?.role === 'TUTOR'
                ? '/tutor/dashboard'
                : user?.role === 'ADMIN'
                    ? '/admin/dashboard'
                    : null

    function handleLogout() {
        sessionStorage.removeItem('tutorflow-session')
        setUser(null)
        setIsAccountOpen(false)
        navigate('/')
    }

    return (
        <header className="site-header">
            <a className="brand" href="/">
                <img src={tutorflowLogo} alt="TutorFlow" width={2170} height={725} />
            </a>

            <nav className="nav-links">
                <a href="/find-tutors">Find Tutors</a>
                <Link to="/#how-it-works">
                    How It Works
                </Link>
                <Link to="/faq">FAQ</Link>
                <Link to="/contact">Contact Us</Link>
            </nav>

            <div className="header-actions">
                {user ? (
                    <div className="header-account">
                        <button
                            type="button"
                            className="header-user-identity"
                            aria-label={`Account menu for ${fullName}`}
                            aria-expanded={isAccountOpen}
                            aria-controls="header-account-dropdown"
                            onClick={() => setIsAccountOpen((open) => !open)}
                        >
                            <span
                                className="header-user-avatar"
                                data-role={user.role}
                                aria-hidden="true"
                            >
                                {user.profileImageUrl ? (
                                    <img
                                        src={user.profileImageUrl}
                                        alt=""
                                        width={36}
                                        height={36}
                                    />
                                ) : (
                                    initials
                                )}
                            </span>

                            <span
                                className="header-user-name"
                                title={fullName}
                            >
                                {fullName}
                            </span>

                            <ChevronDown size={16} aria-hidden="true" />
                        </button>

                        {isAccountOpen && (
                            <div
                                id="header-account-dropdown"
                                className="header-account-dropdown"
                            >
                                {dashboardPath && (
                                    <Link
                                        to={dashboardPath}
                                        className="header-account-item"
                                        onClick={() => setIsAccountOpen(false)}
                                    >
                                        <LayoutDashboard
                                            size={17}
                                            aria-hidden="true"
                                        />
                                        {user.role === 'ADMIN' ? 'Admin workspace' : 'Dashboard'}
                                    </Link>
                                )}

                                <button
                                    type="button"
                                    className="header-account-item"
                                    onClick={handleLogout}
                                >
                                    <LogOut size={17} aria-hidden="true" />
                                    Logout
                                </button>
                            </div>
                        )}
                    </div>
                ) : (
                    <>
                        <Link className="login-button" to="/login">
                            Login
                        </Link>

                        <Link className="register-button" to="/register">
                            Get Started
                        </Link>
                    </>
                )}
            </div>
        </header>
    )
}

export default Header
