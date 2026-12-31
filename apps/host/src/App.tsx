import { Route, Routes } from 'react-router-dom'
import PatientHomePage from './pages/PatientHomePage'
import AppLayout from './components/AppLayout'
import AppProviders from './components/AppProviders'
import ProtectedRoute from './components/ProtectedRoute'
import PublicLayout from './components/landing/PublicLayout'
import AdminCareUnitsPage from './pages/AdminCareUnitsPage'
import AdminPage from './pages/AdminPage'
import AdminProfessionalsPage from './pages/AdminProfessionalsPage'
import AdminSchedulesPage from './pages/AdminSchedulesPage'
import AuthCallbackPage from './pages/AuthCallbackPage'
import HomePage from './pages/HomePage'
import MyAppointmentsPage from './pages/MyAppointmentsPage'
import PatientPage from './pages/PatientPage'
import PaymentReturnPage from './pages/PaymentReturnPage'
import ProfessionalPage from './pages/ProfessionalPage'

export default function App() {
  return (
    <AppProviders>
      <Routes>
        <Route element={<PublicLayout />}>
          <Route path="/" element={<HomePage />} />
        </Route>
        <Route path="/auth/callback" element={<AuthCallbackPage />} />
        <Route element={<ProtectedRoute />}>
          <Route element={<AppLayout />}>
            <Route element={<ProtectedRoute role="PATIENT" />}>
              <Route path="/inicio" element={<PatientHomePage />} />
              <Route path="/patient" element={<PatientPage />} />
              <Route path="/appointments" element={<MyAppointmentsPage />} />
              <Route path="/payments/success" element={<PaymentReturnPage outcome="success" />} />
              <Route path="/payments/cancel" element={<PaymentReturnPage outcome="cancel" />} />
            </Route>
            <Route element={<ProtectedRoute role="PROFESSIONAL" />}>
              <Route path="/professional" element={<ProfessionalPage />} />
            </Route>
            <Route element={<ProtectedRoute role="ADMIN" />}>
              <Route path="/admin" element={<AdminPage />} />
              <Route path="/admin/units" element={<AdminCareUnitsPage />} />
              <Route path="/admin/professionals" element={<AdminProfessionalsPage />} />
              <Route path="/admin/professionals/:professionalId/schedules" element={<AdminSchedulesPage />} />
            </Route>
          </Route>
        </Route>
      </Routes>
    </AppProviders>
  )
}
