import { NavLink } from 'react-router-dom'
import { House, CalendarDays, Heart, BookOpen, CreditCard, Settings, ClipboardList } from 'lucide-react'
import './WorkspaceSidebar.css'

function StudentSidebar() {
    return (
        <aside className="student-dashboard-sidebar">
            <p className="workspace-sidebar-label">Workspace</p>
            <nav
                className="student-dashboard-nav"
                aria-label="Student navigation"
            >
                <NavLink
                    to="/student/dashboard"
                    className="student-dashboard-nav-link"
                    end
                >
                    <House size={20} aria-hidden="true" />
                    <span>Dashboard</span>
                </NavLink>

                <NavLink to="/student/calendar" className="student-dashboard-nav-link">
                    <CalendarDays size={20} aria-hidden="true" />
                    <span>Calendar</span>
                </NavLink>

                <NavLink
                    to="/student/bookings"
                    className="student-dashboard-nav-link"
                >
                    <ClipboardList size={20} aria-hidden="true" />
                    <span>Bookings</span>
                </NavLink>

                <NavLink
                    to="/student/saved-tutors"
                    className="student-dashboard-nav-link"
                >
                    <Heart size={20} aria-hidden="true" />
                    <span>Saved tutors</span>
                </NavLink>

                <NavLink
                    to="/student/materials"
                    className="student-dashboard-nav-link"
                >
                    <BookOpen size={20} aria-hidden="true" />
                    <span>Materials</span>
                </NavLink>

                <NavLink
                    to="/student/payments"
                    className="student-dashboard-nav-link"
                >
                    <CreditCard size={20} aria-hidden="true" />
                    <span>Payments</span>
                </NavLink>

                <NavLink
                    to="/student/settings"
                    className="student-dashboard-nav-link student-dashboard-settings-link"
                >
                    <Settings size={20} aria-hidden="true" />
                    <span>Settings</span>
                </NavLink>
            </nav>
        </aside>
    )
}

export default StudentSidebar