import { Link } from 'react-router'

export default function Register() {
  return (
    <section>
      <h2 className="font-display text-2xl font-bold">Crear cuenta</h2>
      <p className="mt-1 text-sm text-cocoa-700">El formulario de registro va acá.</p>
      <p className="mt-6 text-center text-sm text-cocoa-700">
        ¿Ya tenés cuenta?{' '}
        <Link to="/login" className="font-semibold text-coral-600 hover:underline">
          Iniciá sesión
        </Link>
      </p>
    </section>
  )
}
