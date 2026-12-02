import { Link } from 'react-router-dom'

export default function AppNav() {
  return (
    <nav style={{ display: 'flex', gap: 16, padding: 16 }}>
      <Link to="/">Inicio</Link>
      <Link to="/patient">Paciente</Link>
      <Link to="/professional">Profesional</Link>
      <Link to="/admin">Administración</Link>
    </nav>
  )
}