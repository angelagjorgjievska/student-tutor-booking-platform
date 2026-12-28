import { NavLink } from 'react-router-dom'
import {
    House,
    UserRound,
    CalendarDays,
    ClipboardList,
    Star,
    Settings,
    CreditCard,
    BookOpen
} from 'lucide-react'
import './WorkspaceSidebar.css'

function TutorSidebar() {
    return (
        <aside className="student-dashboard-sidebar">
            <p className="workspace-sidebar-label">Workspace</p>
            <nav
                className="student-dashboard-nav"
                aria-label="Tutor navigation"
            >
                <NavLink
                    to="/tutor/dashboard"
                    className="student-dashboard-nav-link"
                    end
                >
                    <House size={20} aria-hidden="true" />
                    <span>Dashboard</span>
                </NavLink>

                <NavLink
                    to="/tutor/profile"
                    className="student-dashboard-nav-link"
                    end
                >
                    <UserRound size={20} aria-hidden="true" />
                    <span>My profile</span>
                </NavLink>

                <NavLink
                    to="/tutor/availability"
                    className="student-dashboard-nav-link"
                    end
                >
                    <CalendarDays size={20} aria-hidden="true" />
                    <span>Availability</span>
                </NavLink>

                <NavLink
                    to="/tutor/bookings"
                    className="student-dashboard-nav-link"
                >
                    <ClipboardList size={20} aria-hidden="true" />
                    <span>Bookings</span>
                </NavLink>

                <NavLink
                    to="/tutor/materials"
                    className="student-dashboard-nav-link"
                >
                    <BookOpen size={20} aria-hidden="true" />
                    <span>Materials</span>
                </NavLink>

                <NavLink
                    to="/tutor/reviews"
                    className="student-dashboard-nav-link"
                >
                    <Star size={20} aria-hidden="true" />
                    <span>Reviews</span>
                </NavLink>

                <NavLink
                    to="/tutor/payments"
                    className="student-dashboard-nav-link"
                >
                    <CreditCard size={20} aria-hidden="true" />
                    <span>Payments</span>
                </NavLink>

                <NavLink
                    to="/tutor/settings"
                    className="student-dashboard-nav-link student-dashboard-settings-link"
                >
                    <Settings size={20} aria-hidden="true" />
                    <span>Settings</span>
                </NavLink>

            </nav>
        </aside>
    )
}

export default TutorSidebar
