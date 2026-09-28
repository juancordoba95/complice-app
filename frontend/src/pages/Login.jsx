import { Link } from 'react-router'

export default function Login() {
  return (
    <section>
      <h2 className="font-display text-2xl font-bold">Iniciar sesión</h2>
      <p className="mt-1 text-sm text-cocoa-700">El formulario de ingreso va acá.</p>
      <p className="mt-6 text-center text-sm text-cocoa-700">
        ¿No tenés cuenta?{' '}
        <Link to="/register" className="font-semibold text-coral-600 hover:underline">
          Registrate
        </Link>
      </p>
    </section>
  )
}
