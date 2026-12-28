import { useEffect, useState } from 'react'
import { Navigate } from 'react-router-dom'
import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import AdminSidebar from '../../../shared/layout/AdminSidebar.jsx'
import { getAdminUsers } from '../api/adminUserApi.js'
import { Search } from 'lucide-react'
import '../../dashboard/pages/StudentDashboardPage.css'
import './AdminSubjectRequestsPage.css'
import './AdminUsersPage.css'
import Pagination from "../../../shared/components/Pagination.jsx";

function AdminUsersPage() {
    const [usersPage, setUsersPage] = useState(null)
    const [status, setStatus] = useState('loading')
    const [error, setError] = useState('')
    const [reloadKey, setReloadKey] = useState(0)
    const [isSessionExpired, setIsSessionExpired] = useState(false)

    const [searchInput, setSearchInput] = useState('')
    const [query, setQuery] = useState({
        search: '',
        role: 'ALL',
        page: 0,
    })

    const users = usersPage?.content ?? []
    const totalPages = usersPage?.totalPages ?? 0
    const totalElements = usersPage?.totalElements ?? 0
    const isLoading = status === 'loading'

    const hasFilters = query.search !== '' || query.role !== 'ALL'

    useEffect(() => {
        const search = searchInput.trim()

        const timer = window.setTimeout(() => {
            setQuery((previous) => {
                if (previous.search === search) return previous

                return { ...previous, search, page: 0 }
            })
        }, 300)

        return () => window.clearTimeout(timer)
    }, [searchInput])

    useEffect(() => {
        const controller = new AbortController()

        async function loadUsers() {
            setStatus('loading')
            setError('')

            try {
                const data = await getAdminUsers({
                    ...query,
                    size: 10,
                    signal: controller.signal,
                })

                if (controller.signal.aborted) return

                setUsersPage(data)
                setStatus('success')
            } catch (error) {
                if (controller.signal.aborted) return

                if (error.status === 401) {
                    setIsSessionExpired(true)
                    return
                }

                setError(error.message || 'Unable to load users.')
                setStatus('error')
            }
        }

        loadUsers()

        return () => controller.abort()
    }, [query, reloadKey])

    function handleSearch(event) {
        event.preventDefault()

        if (isLoading) return

        setQuery((previous) => ({
            ...previous,
            search: searchInput.trim(),
            page: 0,
        }))
    }

    function handleRoleChange(role) {
        setQuery((previous) => ({
            ...previous,
            role,
            page: 0,
        }))
    }

    function handlePageChange(page) {
        if (isLoading) return

        setQuery((previous) => ({
            ...previous,
            page,
        }))
    }

    function handleClearFilters() {
        setSearchInput('')
        setQuery({
            search: '',
            role: 'ALL',
            page: 0,
        })
    }

    if (isSessionExpired) {
        return (
            <Navigate
                to="/login"
                replace
                state={{ from: '/admin/users' }}
            />
        )
    }

    return (
        <>
            <Header />

            <main className="page-shell student-dashboard-page">
                <AdminSidebar />

                <div className="student-dashboard-content">
                    <div className="admin-users-heading">
                        <div className="student-dashboard-heading">
                            <span className="admin-users-eyebrow">People &amp; access</span>
                            <h1>Users</h1>
                            <p>Find and review everyone in your TutorFlow workspace.</p>
                        </div>

                        {status === 'success' && (
                            <span className="admin-users-total">
                                <strong>{totalElements}</strong>
                                {hasFilters ? 'matching users' : 'total users'}
                            </span>
                        )}
                    </div>

                    <section className="admin-users-panel" aria-label="User directory">
                        <div className="admin-users-controls">
                            <form
                                className="admin-users-search"
                                role="search"
                                aria-label="Search users"
                                onSubmit={handleSearch}
                            >
                                <div className="admin-users-search-field">
                                    <Search size={17} aria-hidden="true" />
                                    <input
                                        type="search"
                                        aria-label="Search by name or email"
                                        placeholder="Search name or email"
                                        value={searchInput}
                                        onChange={(event) => setSearchInput(event.target.value)}
                                        maxLength={100}
                                    />
                                </div>
                            </form>

                            <div className="admin-users-role-filter" role="group" aria-label="Filter by role">
                                {[
                                    { value: 'ALL', label: 'All Users' },
                                    { value: 'TUTOR', label: 'Tutors' },
                                    { value: 'STUDENT', label: 'Students' },
                                ].map(({ value, label }) => (
                                    <button
                                        key={value}
                                        type="button"
                                        aria-pressed={query.role === value}
                                        disabled={isLoading}
                                        onClick={() => handleRoleChange(value)}
                                    >
                                        {label}
                                    </button>
                                ))}
                            </div>

                            <button
                                type="button"
                                className="admin-users-clear"
                                disabled={!hasFilters && searchInput === ''}
                                onClick={handleClearFilters}
                            >
                                Clear filters
                            </button>
                        </div>



                        {status === 'loading' && (
                            <p role="status">Loading users...</p>
                        )}

                        {status === 'error' && (
                            <div className="admin-users-empty">
                                <p role="alert">{error}</p>

                                <button
                                    type="button"
                                    className="admin-subject-button"
                                    onClick={() =>
                                        setReloadKey((previous) => previous + 1)
                                    }
                                >
                                    Try again
                                </button>
                            </div>
                        )}

                        {status === 'success' && (
                            <>
                                {users.length === 0 ? (
                                    <div className="admin-users-empty">
                                        <h2>
                                            {hasFilters
                                                ? 'No matching users'
                                                : 'No users yet'}
                                        </h2>

                                        <p>
                                            {hasFilters
                                                ? 'Try another name, email or role.'
                                                : 'Student and tutor accounts will appear here.'}
                                        </p>
                                    </div>
                                ) : (
                                    <div className="admin-users-table-wrapper">
                                        <table className="admin-users-table"
                                               aria-label="Student and tutor accounts">

                                            <thead>
                                            <tr>
                                                <th scope="col">User</th>
                                                <th scope="col">User ID</th>
                                                <th scope="col">Email address</th>
                                                <th scope="col">Role</th>
                                            </tr>
                                            </thead>

                                            <tbody>
                                            {users.map((user) => {
                                                const fullName =
                                                    `${user.name ?? ''} ${
                                                        user.surname ?? ''
                                                    }`.trim()

                                                const initials = [user.name, user.surname]
                                                    .map((part) => part?.trim().charAt(0) ?? '')
                                                    .join('')
                                                    .toUpperCase()

                                                return (
                                                    <tr key={user.id}>
                                                        <td>
                                                            <div className="admin-users-identity">
                                                                <span className="admin-users-initials" data-role={user.role} aria-hidden="true">
                                                                    {initials || '?'}
                                                                </span>

                                                                <div className="admin-users-name">
                                                                    <strong>{fullName || 'Unnamed user'}</strong>
                                                                </div>
                                                            </div>
                                                        </td>

                                                        <td className="admin-users-id">{user.id}</td>
                                                        <td>{user.email}</td>

                                                        <td>
                                                                <span
                                                                    className="admin-users-role"
                                                                    data-role={user.role}
                                                                >
                                                                    {user.role === 'TUTOR'
                                                                        ? 'Tutor'
                                                                        : 'Student'}
                                                                </span>
                                                        </td>
                                                    </tr>
                                                )
                                            })}
                                            </tbody>
                                        </table>
                                    </div>
                                )}

                                <div className="admin-users-results-footer">
                                    <p className="admin-users-count" role="status">
                                        {users.length > 0
                                            ? `Showing ${usersPage.page * 10 + 1}–${usersPage.page * 10 + users.length} of ${totalElements} users`
                                            : '0 users found'}
                                    </p>

                                    {totalPages > 0 && (
                                        <Pagination
                                            page={usersPage.page}
                                            totalPages={totalPages}
                                            onPageChange={handlePageChange}
                                            disabled={isLoading}
                                            label="User pages"
                                        />
                                    )}
                                </div>
                            </>
                        )}
                    </section>
                </div>
            </main>

            <Footer />
        </>
    )
}

export default AdminUsersPage
