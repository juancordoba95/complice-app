import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { api, setToken } from '../api/client.js'
import Alert from '../components/Alert.jsx'
import Button from '../components/Button.jsx'
import TextField from '../components/TextField.jsx'

export default function Register() {
  const navigate = useNavigate()
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)

  async function handleSubmit(event) {
    event.preventDefault()
    setError('')
    setLoading(true)
    try {
      const credentials = { email: email.trim(), password }
      await api.post('/users/register', { name: name.trim(), ...credentials })
      // Después de registrarse se loguea directo; un usuario nuevo nunca tiene pareja
      const { token } = await api.post('/users/login', credentials)
      setToken(token)
      navigate('/couple', { replace: true })
    } catch (err) {
      setError(err.message)
      setLoading(false)
    }
  }

  return (
    <form onSubmit={handleSubmit} className="space-y-4">
      <h2 className="font-display text-2xl font-bold">Crear cuenta</h2>
      <TextField
        id="name"
        label="Nombre"
        autoComplete="given-name"
        required
        value={name}
        onChange={(e) => setName(e.target.value)}
      />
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
        autoComplete="new-password"
        required
        value={password}
        onChange={(e) => setPassword(e.target.value)}
      />
      <Alert>{error}</Alert>
      <Button type="submit" loading={loading}>
        Crear cuenta
      </Button>
      <p className="text-center text-sm text-cocoa-700">
        ¿Ya tenés cuenta?{' '}
        <Link to="/login" className="font-semibold text-coral-600 hover:underline">
          Iniciá sesión
        </Link>
      </p>
    </form>
  )
}
