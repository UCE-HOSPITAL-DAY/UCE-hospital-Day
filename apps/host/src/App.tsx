import { Route, Routes } from 'react-router-dom'
import AppLayout from './components/AppLayout'
import AppProviders from './components/AppProviders'
import ProtectedRoute from './components/ProtectedRoute'
import AdminPage from './pages/AdminPage'
import AuthCallbackPage from './pages/AuthCallbackPage'
import HomePage from './pages/HomePage'
import PatientPage from './pages/PatientPage'
import ProfessionalPage from './pages/ProfessionalPage'

export default function App() {
  return (
    <AppProviders>
      <Routes>
        <Route path="/" element={<HomePage />} />
        <Route path="/auth/callback" element={<AuthCallbackPage />} />
        <Route element={<ProtectedRoute />}>
          <Route element={<AppLayout />}>
            <Route path="/patient" element={<PatientPage />} />
            <Route path="/professional" element={<ProfessionalPage />} />
            <Route path="/admin" element={<AdminPage />} />
          </Route>
        </Route>
      </Routes>
    </AppProviders>
  )
}
