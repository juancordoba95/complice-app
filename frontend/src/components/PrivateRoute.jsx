import { Navigate, Outlet } from 'react-router'
import { getToken } from '../api/client.js'

// Sin token no se entra: se redirige al login
export default function PrivateRoute() {
  return getToken() ? <Outlet /> : <Navigate to="/login" replace />
}
