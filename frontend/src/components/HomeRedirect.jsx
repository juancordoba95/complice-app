import { useEffect, useState } from 'react'
import { Navigate } from 'react-router'
import { fetchCurrentUser, homePathFor } from '../lib/session.js'
import Alert from './Alert.jsx'
import Spinner from './Spinner.jsx'

// Decide la pantalla inicial según el estado de la pareja del usuario logueado
export default function HomeRedirect() {
  const [path, setPath] = useState(null)
  const [error, setError] = useState('')

  useEffect(() => {
    fetchCurrentUser()
      .then((user) => setPath(homePathFor(user)))
      .catch((err) => setError(err.message))
  }, [])

  if (path) return <Navigate to={path} replace />
  if (error) return <div className="p-4"><Alert>{error}</Alert></div>
  return <Spinner />
}
