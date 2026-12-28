import { lazy, Suspense } from 'react'
import { Routes, Route } from 'react-router-dom'
import HomePage from '../features/home/pages/HomePage.jsx'

import './App.css'

import ProtectedRoute from '../features/auth/components/ProtectedRoute.jsx'

const FindTutorsPage = lazy(() => import('../features/tutors/pages/FindTutorsPage.jsx'))
const TutorProfilePage = lazy(() => import('../features/tutors/pages/TutorProfilePage.jsx'))
const BookingPage = lazy(() => import('../features/bookings/pages/BookingPage.jsx'))
const LoginPage = lazy(() => import('../features/auth/pages/LoginPage.jsx'))
const MyBookingsPage = lazy(() => import('../features/bookings/pages/MyBookingsPage.jsx'))
const StudentDashboardPage = lazy(() => import('../features/dashboard/pages/StudentDashboardPage.jsx'))
const BookingDetailsPage = lazy(() => import('../features/bookings/pages/BookingDetailsPage.jsx'))
const SavedTutorsPage = lazy(() => import('../features/tutors/pages/SavedTutorsPage.jsx'))
const StudentMaterialsPage = lazy(() => import('../features/materials/pages/StudentMaterialsPage.jsx'))
const StudentPaymentsPage = lazy(() => import('../features/payments/pages/StudentPaymentsPage.jsx'))
const RegisterPage = lazy(() => import('../features/auth/pages/RegisterPage.jsx'))
const TutorDashboardPage = lazy(() => import('../features/dashboard/pages/TutorDashboardPage.jsx'))
const TutorMyProfilePage = lazy(() => import('../features/tutors/pages/TutorMyProfilePage.jsx'))
const TutorAvailabilityPage = lazy(() => import('../features/availability/pages/TutorAvailabilityPage.jsx'))
const TutorBookingDetailsPage = lazy(() => import('../features/bookings/pages/TutorBookingDetailsPage.jsx'))
const TutorBookingsPage = lazy(() => import('../features/bookings/pages/TutorBookingPage.jsx'))
const TutorMaterialsPage = lazy(() => import('../features/materials/pages/TutorMaterialsPage.jsx'))
const TutorReviewsPage = lazy(() => import('../features/reviews/pages/TutorReviewsPage.jsx'))
const SettingsPage = lazy(() => import('../features/settings/pages/SettingsPage.jsx'))
const AdminSubjectRequestsPage = lazy(() => import('../features/admin/pages/AdminSubjectRequestsPage.jsx'))
const AdminUsersPage = lazy(() => import('../features/admin/pages/AdminUsersPage.jsx'))
const AdminReportedIssuesPage = lazy(() => import('../features/admin/pages/AdminReportedIssuesPage.jsx'))
const AdminDashboardPage = lazy(() => import('../features/admin/pages/AdminDashboardPage.jsx'))
const AdminSubjectsPage = lazy(() => import('../features/admin/pages/AdminSubjectsPage.jsx'))
const AdminPaymentsPage = lazy(() => import('../features/admin/pages/AdminPaymentsPage.jsx'))
const TutorPaymentsPage = lazy(() => import('../features/payments/pages/TutorPaymentsPage.jsx'))
const ContactPage = lazy(() => import('../features/help/pages/ContactPage.jsx'))
const StudentCalendarPage = lazy(() => import('../features/bookings/pages/StudentCalendarPage.jsx'))
const FaqPage = lazy(() => import('../features/help/pages/FaqPage.jsx'))

function App(){
    return (
        <Suspense fallback={<main className="page-shell" role="status">Loading page...</main>}>
            <Routes>
                <Route path="/" element={<HomePage/>} />
                <Route path="/faq" element={<FaqPage />} />
                <Route path="/student/calendar" element={
                    <ProtectedRoute allowedRoles={['STUDENT']}>
                        <StudentCalendarPage />
                    </ProtectedRoute>
                } />
                <Route path="/contact" element={<ContactPage />} />
                <Route path="/find-tutors" element={<FindTutorsPage/>} />
                <Route
                    path="/tutors/:userId"
                    element={<TutorProfilePage/>}
                />
                <Route
                    path="/tutors/:userId/book"
                    element={<BookingPage/>}
                />
                <Route path="/login" element={<LoginPage />} />
                <Route
                    path="/student/bookings"
                    element={
                        <ProtectedRoute allowedRoles={['STUDENT']}>
                            <MyBookingsPage></MyBookingsPage>
                        </ProtectedRoute>
                    }
                />
                <Route
                    path="/student/bookings/:bookingId"
                    element={
                        <ProtectedRoute allowedRoles={['STUDENT']}>
                            <BookingDetailsPage />
                        </ProtectedRoute>
                    }
                />
                <Route
                    path="/student/dashboard"
                    element={
                        <ProtectedRoute allowedRoles={['STUDENT']}>
                            <StudentDashboardPage />
                        </ProtectedRoute>
                    }
                />

                <Route
                    path="/student/saved-tutors"
                    element={
                        <ProtectedRoute allowedRoles={['STUDENT']}>
                            <SavedTutorsPage />
                        </ProtectedRoute>
                    }
                />

                <Route
                    path="/student/materials"
                    element={
                        <ProtectedRoute allowedRoles={['STUDENT']}>
                            <StudentMaterialsPage />
                        </ProtectedRoute>
                    }
                />

                <Route
                    path="/student/payments"
                    element={
                        <ProtectedRoute allowedRoles={['STUDENT']}>
                            <StudentPaymentsPage />
                        </ProtectedRoute>
                    }
                />

                <Route
                    path="/register"
                    element={<RegisterPage />}
                />

                <Route
                    path="/tutor/dashboard"
                    element={
                        <ProtectedRoute allowedRoles={['TUTOR']}>
                            <TutorDashboardPage />
                        </ProtectedRoute>
                    }
                />

                <Route
                    path="/tutor/profile"
                    element={
                        <ProtectedRoute allowedRoles={['TUTOR']}>
                            <TutorMyProfilePage />
                        </ProtectedRoute>
                    }
                />

                <Route
                    path="/tutor/availability"
                    element={
                        <ProtectedRoute allowedRoles={['TUTOR']}>
                            <TutorAvailabilityPage />
                        </ProtectedRoute>
                    }
                />

                <Route
                    path="/tutor/bookings/:bookingId"
                    element={
                        <ProtectedRoute allowedRoles={['TUTOR']}>
                            <TutorBookingDetailsPage />
                        </ProtectedRoute>
                    }
                />

                <Route
                    path="/tutor/bookings"
                    element={
                        <ProtectedRoute allowedRoles={['TUTOR']}>
                            <TutorBookingsPage />
                        </ProtectedRoute>
                    }
                />

                <Route
                    path="/tutor/payments"
                    element={
                        <ProtectedRoute allowedRoles={['TUTOR']}>
                            <TutorPaymentsPage />
                        </ProtectedRoute>
                    }
                />

                <Route
                    path="/tutor/materials"
                    element={
                        <ProtectedRoute allowedRoles={['TUTOR']}>
                            <TutorMaterialsPage />
                        </ProtectedRoute>
                    }
                />

                <Route
                    path="/tutor/reviews"
                    element={
                        <ProtectedRoute allowedRoles={['TUTOR']}>
                            <TutorReviewsPage />
                        </ProtectedRoute>
                    }
                />

                <Route
                    path="/student/settings"
                    element={
                        <ProtectedRoute allowedRoles={['STUDENT']}>
                            <SettingsPage />
                        </ProtectedRoute>
                    }
                />

                <Route
                    path="/tutor/settings"
                    element={
                        <ProtectedRoute allowedRoles={['TUTOR']}>
                            <SettingsPage />
                        </ProtectedRoute>
                    }
                />

                <Route
                    path="/admin/subject-requests"
                    element={
                        <ProtectedRoute allowedRoles={['ADMIN']}>
                            <AdminSubjectRequestsPage />
                        </ProtectedRoute>
                    }
                />

                <Route
                    path="/admin/users"
                    element={
                        <ProtectedRoute allowedRoles={['ADMIN']}>
                            <AdminUsersPage />
                        </ProtectedRoute>
                    }
                />

                <Route
                    path="/admin/payments"
                    element={
                        <ProtectedRoute allowedRoles={['ADMIN']}>
                            <AdminPaymentsPage />
                        </ProtectedRoute>
                    }
                />

                <Route
                    path="/admin/reported-issues"
                    element={
                        <ProtectedRoute allowedRoles={['ADMIN']}>
                            <AdminReportedIssuesPage />
                        </ProtectedRoute>
                    }
                />

                <Route
                    path="/admin/settings"
                    element={
                        <ProtectedRoute allowedRoles={['ADMIN']}>
                            <SettingsPage />
                        </ProtectedRoute>
                    }
                />

                <Route
                    path="/admin/dashboard"
                    element={
                        <ProtectedRoute allowedRoles={['ADMIN']}>
                            <AdminDashboardPage />
                        </ProtectedRoute>
                    }
                />

                <Route
                    path="/admin/subjects"
                    element={
                        <ProtectedRoute allowedRoles={['ADMIN']}>
                            <AdminSubjectsPage />
                        </ProtectedRoute>
                    }
                />

            </Routes>
        </Suspense>
    )
}

export default App
