import { useEffect, useState } from 'react'
import { Navigate } from 'react-router-dom'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import StudentSidebar from '../../../shared/layout/StudentSidebar.jsx'
import TutorSidebar from '../../../shared/layout/TutorSidebar.jsx'
import {getMyAccount, updateMyAccount, changeMyPassword,} from '../api/accountApi.js'
import {getSession, updateSessionUser,} from '../../../shared/utils/session.js'
import AdminSidebar from '../../../shared/layout/AdminSidebar.jsx'
import '../../dashboard/pages/StudentDashboardPage.css'
import './SettingsPage.css'
import GoogleMeetSettingsCard from '../../google-meet/components/GoogleMeetSettingsCard.jsx'

const emptyPasswords = {
    currentPassword: '',
    newPassword: '',
    repeatPassword: '',
}

const passwordFields = [
    {
        name: 'currentPassword',
        label: 'Current password',
        autoComplete: 'current-password',
    },
    {
        name: 'newPassword',
        label: 'New password',
        autoComplete: 'new-password',
        minLength: 8,
        maxLength: 64,
    },
    {
        name: 'repeatPassword',
        label: 'Confirm new password',
        autoComplete: 'new-password',
        minLength: 8,
        maxLength: 64,
    },
]

const settingsByRole = {
    STUDENT: {
        path: '/student/settings',
        Sidebar: StudentSidebar,
    },
    TUTOR: {
        path: '/tutor/settings',
        Sidebar: TutorSidebar,
    },
    ADMIN: {
        path: '/admin/settings',
        Sidebar: AdminSidebar,
    },
}

function SettingsPage() {
    const session = getSession()

    const isTutor = session?.user?.role === 'TUTOR'

    const { path: settingsPath, Sidebar } =
    settingsByRole[session?.user?.role]
    ?? settingsByRole.STUDENT

    const [account, setAccount] = useState(null)
    const [loadStatus, setLoadStatus] = useState('loading')
    const [loadError, setLoadError] = useState('')
    const [reloadKey, setReloadKey] = useState(0)
    const [isSessionExpired, setIsSessionExpired] = useState(false)

    const [personalData, setPersonalData] = useState({
        name: '',
        surname: '',
    })
    const [accountStatus, setAccountStatus] = useState('idle')
    const [accountError, setAccountError] = useState('')

    const [passwords, setPasswords] = useState(emptyPasswords)
    const [passwordStatus, setPasswordStatus] = useState('idle')
    const [passwordError, setPasswordError] = useState('')

    const isSavingAccount = accountStatus === 'loading'
    const isChangingPassword = passwordStatus === 'loading'

    const hasAccountChanges = account && (
        personalData.name.trim() !== account.name ||
        personalData.surname.trim() !== account.surname
    )

    useEffect(() => {
        const controller = new AbortController()

        async function loadAccount() {
            setLoadStatus('loading')
            setLoadError('')

            try {
                const data = await getMyAccount(controller.signal)

                if (controller.signal.aborted) return

                setAccount(data)
                setPersonalData({
                    name: data.name ?? '',
                    surname: data.surname ?? '',
                })
                setLoadStatus('success')
            } catch (error) {
                if (controller.signal.aborted) return

                if (error.status === 401) {
                    setIsSessionExpired(true)
                    return
                }

                setLoadError(
                    error.message || 'Unable to load your account.'
                )
                setLoadStatus('error')
            }
        }
        loadAccount()

        return () => controller.abort()
    }, [reloadKey])

    function handlePersonalChange(event) {
        const { name, value } = event.target

        setPersonalData((previous) => ({
            ...previous,
            [name]: value,
        }))

        setAccountStatus('idle')
        setAccountError('')
    }

    function handlePasswordChange(event) {
        const { name, value } = event.target

        setPasswords((previous) => ({
            ...previous,
            [name]: value,
        }))

        setPasswordStatus('idle')
        setPasswordError('')
    }

    async function handleSaveAccount(event) {
        event.preventDefault()

        if (isSavingAccount || !hasAccountChanges) return

        setAccountError('')

        if (
            !personalData.name.trim() ||
            !personalData.surname.trim()
        ) {
            setAccountError('Please enter your first and last name.')
            return
        }

        setAccountStatus('loading')

        try {
            const updatedAccount = await updateMyAccount(personalData)

            setAccount(updatedAccount)
            setPersonalData({
                name: updatedAccount.name,
                surname: updatedAccount.surname,
            })

            updateSessionUser(updatedAccount)
            setAccountStatus('success')
        } catch (error) {
            if (error.status === 401) {
                setIsSessionExpired(true)
            }

            setAccountError(
                error.message || 'Unable to update your account.'
            )
            setAccountStatus('error')
        }
    }

    async function handleChangePassword(event) {
        event.preventDefault()

        if (isChangingPassword) return

        setPasswordError('')

        if (passwords.newPassword !== passwords.repeatPassword) {
            setPasswordError('New passwords do not match.')
            return
        }

        setPasswordStatus('loading')

        try {
            await changeMyPassword(passwords)

            setPasswords(emptyPasswords)
            setPasswordStatus('success')
        } catch (error) {
            if (error.status === 401) {
                setIsSessionExpired(true)
            }

            setPasswordError(
                error.message || 'Unable to change your password.'
            )
            setPasswordStatus('error')
        }
    }

    if (isSessionExpired) {
        return (
            <Navigate
                to="/login"
                replace
                state={{ from: settingsPath }}
            />
        )
    }

    return (
        <>
            <Header />

            <main
                className="page-shell student-dashboard-page settings-page"
                data-role={session?.user?.role?.toLowerCase()}
            >
                <Sidebar />

                <div className="student-dashboard-content">
                    <div className="student-dashboard-heading">
                        <h1>Settings</h1>
                        <p>
                            Manage your personal information and password.
                        </p>
                    </div>

                    {loadStatus === 'loading' && (
                        <p role="status">Loading your account...</p>
                    )}

                    {loadStatus === 'error' && (
                        <div className="settings-card">
                            <p className="settings-error" role="alert">
                                {loadError}
                            </p>

                            <button
                                type="button"
                                className="settings-button"
                                onClick={() =>
                                    setReloadKey((previous) => previous + 1)
                                }
                            >
                                Try again
                            </button>
                        </div>
                    )}

                    {loadStatus === 'success' && (
                        <div className="settings-sections">
                            <section
                                className="settings-card"
                                aria-labelledby="personal-information-title"
                            >
                                <h2 id="personal-information-title">
                                    Personal information
                                </h2>

                                <p className="settings-description">
                                    Keep your name up to date.
                                </p>

                                <form
                                    onSubmit={handleSaveAccount}
                                    aria-busy={isSavingAccount}
                                >
                                    <fieldset
                                        className="settings-fields"
                                        disabled={isSavingAccount}
                                    >
                                        <div className="settings-name-fields">
                                            <label className="settings-field">
                                                <span>First name</span>
                                                <input
                                                    name="name"
                                                    value={personalData.name}
                                                    onChange={handlePersonalChange}
                                                    autoComplete="given-name"
                                                    maxLength={100}
                                                    required
                                                />
                                            </label>

                                            <label className="settings-field">
                                                <span>Last name</span>
                                                <input
                                                    name="surname"
                                                    value={personalData.surname}
                                                    onChange={handlePersonalChange}
                                                    autoComplete="family-name"
                                                    maxLength={100}
                                                    required
                                                />
                                            </label>
                                        </div>

                                        <label className="settings-field">
                                            <span>Email address</span>
                                            <input
                                                type="email"
                                                value={account.email ?? ''}
                                                autoComplete="email"
                                                readOnly
                                            />
                                        </label>

                                        <p className="settings-hint">
                                            Your email address is used to sign in
                                            and cannot be changed here.
                                        </p>

                                        <label className="settings-field">
                                            <span>Role</span>
                                            <input
                                                type="text"
                                                value={{
                                                    STUDENT: 'Student',
                                                    TUTOR: 'Tutor',
                                                    ADMIN: 'Administrator',
                                                }[session?.user?.role] ?? ''}
                                                readOnly
                                            />
                                        </label>

                                        {accountError && (
                                            <p
                                                className="settings-error"
                                                role="alert"
                                            >
                                                {accountError}
                                            </p>
                                        )}

                                        {accountStatus === 'success' && (
                                            <p
                                                className="settings-success"
                                                role="status"
                                            >
                                                Your personal information has
                                                been updated.
                                            </p>
                                        )}

                                        <div className="settings-actions">
                                            <button
                                                type="submit"
                                                className="settings-button"
                                                disabled={!hasAccountChanges}
                                            >
                                                {isSavingAccount
                                                    ? 'Saving...'
                                                    : 'Save changes'}
                                            </button>
                                        </div>
                                    </fieldset>
                                </form>
                            </section>



                            <section
                                className="settings-card"
                                aria-labelledby="change-password-title"
                            >
                                <h2 id="change-password-title">
                                    Change password
                                </h2>

                                <p className="settings-description">
                                    Enter your current password to choose a new one.
                                </p>

                                <form
                                    onSubmit={handleChangePassword}
                                    aria-busy={isChangingPassword}
                                >
                                    <fieldset
                                        className="settings-fields"
                                        disabled={isChangingPassword}
                                    >
                                        {passwordFields.map((field) => (
                                            <label
                                                key={field.name}
                                                className="settings-field"
                                            >
                                                <span>{field.label}</span>
                                                <input
                                                    type="password"
                                                    name={field.name}
                                                    value={passwords[field.name]}
                                                    onChange={handlePasswordChange}
                                                    autoComplete={field.autoComplete}
                                                    minLength={field.minLength}
                                                    maxLength={field.maxLength}
                                                    required
                                                />
                                            </label>
                                        ))}

                                        <p className="settings-hint">
                                            Use between 8 and 64 characters.
                                        </p>

                                        {passwordError && (
                                            <p
                                                className="settings-error"
                                                role="alert"
                                            >
                                                {passwordError}
                                            </p>
                                        )}

                                        {passwordStatus === 'success' && (
                                            <p
                                                className="settings-success"
                                                role="status"
                                            >
                                                Your password has been changed.
                                                Use your new password next time
                                                you sign in.
                                            </p>
                                        )}

                                        <div className="settings-actions">
                                            <button
                                                type="submit"
                                                className="settings-button"
                                            >
                                                {isChangingPassword
                                                    ? 'Changing...'
                                                    : 'Change password'}
                                            </button>
                                        </div>
                                    </fieldset>
                                </form>
                            </section>
                            {isTutor && <GoogleMeetSettingsCard token={session.token} />}
                        </div>
                    )}
                </div>
            </main>

            <Footer />
        </>
    )
}

export default SettingsPage
