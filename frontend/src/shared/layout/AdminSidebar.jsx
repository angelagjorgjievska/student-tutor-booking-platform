import { NavLink } from 'react-router-dom'
import {House, Users, BookOpen, ClipboardList, Flag, Settings, CreditCard,} from 'lucide-react'
import './WorkspaceSidebar.css'


function AdminSidebar() {
    return (
        <aside className="student-dashboard-sidebar">
            <p className="workspace-sidebar-label">Workspace</p>
            <nav
                className="student-dashboard-nav"
                aria-label="Administrator navigation"
            >
                <NavLink
                    to="/admin/dashboard"
                    className="student-dashboard-nav-link"
                    end
                >
                    <House size={20} aria-hidden="true" />
                    <span>Dashboard</span>
                </NavLink>

                <NavLink
                    to="/admin/subjects"
                    className="student-dashboard-nav-link"
                >
                    <BookOpen size={20} aria-hidden="true" />
                    <span>Subjects</span>
                </NavLink>

                <NavLink
                    to="/admin/subject-requests"
                    className="student-dashboard-nav-link"
                >
                    <ClipboardList size={20} aria-hidden="true" />
                    <span>Subject requests</span>
                </NavLink>

                <NavLink
                    to="/admin/users"
                    className="student-dashboard-nav-link"
                >
                    <Users size={20} aria-hidden="true" />
                    <span>Users</span>
                </NavLink>

                <NavLink
                    to="/admin/reported-issues"
                    className="student-dashboard-nav-link"
                >
                    <Flag size={20} aria-hidden="true" />
                    <span>Reported issues</span>
                </NavLink>

                <NavLink
                    to="/admin/payments"
                    className="student-dashboard-nav-link"
                >
                    <CreditCard size={20} aria-hidden="true" />
                    <span>Payments</span>
                </NavLink>

                <NavLink
                    to="/admin/settings"
                    className="student-dashboard-nav-link student-dashboard-settings-link"
                >
                    <Settings size={20} aria-hidden="true" />
                    <span>Settings</span>
                </NavLink>
            </nav>
        </aside>
    )
}

export default AdminSidebar