import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { api, setToken } from '../api/client.js'
import Alert from '../components/Alert.jsx'
import Button from '../components/Button.jsx'
import TextField from '../components/TextField.jsx'
import { fetchCurrentUser, homePathFor } from '../lib/session.js'

export default function Login() {
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)

  async function handleSubmit(event) {
    event.preventDefault()
    setError('')
    setLoading(true)
    try {
      const { token } = await api.post('/users/login', { email: email.trim(), password })
      setToken(token)
      const currentUser = await fetchCurrentUser()
      navigate(homePathFor(currentUser), { replace: true })
    } catch (err) {
      setError(err.message)
      setLoading(false)
    }
  }

  return (
    <form onSubmit={handleSubmit} className="space-y-4">
      <h2 className="font-display text-2xl font-bold">Iniciar sesión</h2>
      <TextField
        id="email"
        label="Email"
        type="email"
        autoComplete="email"
        required
        value={email}
        onChange={(e) => setEmail(e.target.value)}
      />
      <TextField
        id="password"
        label="Contraseña"
        type="password"
        autoComplete="current-password"
        required
        value={password}
        onChange={(e) => setPassword(e.target.value)}
      />
      <Alert>{error}</Alert>
      <Button type="submit" loading={loading}>
        Entrar
      </Button>
      <p className="text-center text-sm text-cocoa-700">
        ¿No tenés cuenta?{' '}
        <Link to="/register" className="font-semibold text-coral-600 hover:underline">
          Registrate
        </Link>
      </p>
    </form>
  )
}
