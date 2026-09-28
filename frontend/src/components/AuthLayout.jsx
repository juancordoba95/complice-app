import { Outlet } from 'react-router'

// Layout de login/registro: marca arriba y tarjeta centrada
export default function AuthLayout() {
  return (
    <div className="flex min-h-dvh flex-col bg-gradient-to-b from-blush-100 to-cream px-4 py-10">
      <header className="mx-auto mb-8 text-center">
        <p className="text-4xl" aria-hidden="true">💞</p>
        <h1 className="mt-2 font-display text-4xl font-bold text-coral-600">Cómplice</h1>
        <p className="mt-1 text-sm text-cocoa-700">Planes para dos, sin pensarlo tanto</p>
      </header>
      <main className="mx-auto w-full max-w-sm rounded-3xl bg-white/80 p-6 shadow-lg shadow-blush-200/50 backdrop-blur">
        <Outlet />
      </main>
    </div>
  )
}
