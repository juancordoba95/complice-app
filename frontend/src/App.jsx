import { Navigate, Route, Routes } from 'react-router'
import AppLayout from './components/AppLayout.jsx'
import Assistant from './pages/Assistant.jsx'
import AuthLayout from './components/AuthLayout.jsx'
import HomeRedirect from './components/HomeRedirect.jsx'
import PrivateRoute from './components/PrivateRoute.jsx'
import Couple from './pages/Couple.jsx'
import History from './pages/History.jsx'
import Login from './pages/Login.jsx'
import Preferences from './pages/Preferences.jsx'
import Proposal from './pages/Proposal.jsx'
import Register from './pages/Register.jsx'

export default function App() {
  return (
    <Routes>
      {/* Rutas públicas */}
      <Route element={<AuthLayout />}>
        <Route path="/login" element={<Login />} />
        <Route path="/register" element={<Register />} />
      </Route>

      {/* Rutas privadas: requieren token */}
      <Route element={<PrivateRoute />}>
        <Route path="/" element={<HomeRedirect />} />
        <Route element={<AppLayout />}>
          <Route path="/couple" element={<Couple />} />
          <Route path="/preferences" element={<Preferences />} />
          <Route path="/proposal" element={<Proposal />} />
          <Route path="/assistant" element={<Assistant />} />
          <Route path="/history" element={<History />} />
        </Route>
      </Route>

      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}
