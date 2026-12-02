import { BrowserRouter, Route, Routes } from 'react-router-dom'
import AppNav from './components/AppNav'
import AdminPage from './pages/AdminPage'
import HomePage from './pages/HomePage'
import PatientPage from './pages/PatientPage'
import ProfessionalPage from './pages/ProfessionalPage'

export default function App() {
  return (
    <BrowserRouter>
      <AppNav />
      <main>
        <Routes>
          <Route path="/" element={<HomePage />} />
          <Route path="/patient" element={<PatientPage />} />
          <Route path="/professional" element={<ProfessionalPage />} />
          <Route path="/admin" element={<AdminPage />} />
        </Routes>
      </main>
    </BrowserRouter>
  )
}