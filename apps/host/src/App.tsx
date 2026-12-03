import { Route, Routes } from 'react-router-dom'
import AppLayout from './components/AppLayout'
import AppProviders from './components/AppProviders'
import AdminPage from './pages/AdminPage'
import HomePage from './pages/HomePage'
import PatientPage from './pages/PatientPage'
import ProfessionalPage from './pages/ProfessionalPage'

export default function App() {
  return (
    <AppProviders>
      <AppLayout>
        <Routes>
          <Route path="/" element={<HomePage />} />
          <Route path="/patient" element={<PatientPage />} />
          <Route path="/professional" element={<ProfessionalPage />} />
          <Route path="/admin" element={<AdminPage />} />
        </Routes>
      </AppLayout>
    </AppProviders>
  )
}