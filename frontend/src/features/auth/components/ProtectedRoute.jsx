import { Navigate, useLocation } from 'react-router-dom'
import { getSession } from '../../../shared/utils/session.js'

function ProtectedRoute({ children, allowedRoles = [] }) {
    const session = getSession()
    const location = useLocation()

    if (!session) {
        return (
            <Navigate
                to="/login"
                replace
                state={{ from: location.pathname + location.search }}
            />
        )
    }

    if (
        allowedRoles.length > 0 &&
        !allowedRoles.includes(session.user.role)
    ) {
        return <Navigate to="/" replace />
    }

    return children
}

export default ProtectedRoute