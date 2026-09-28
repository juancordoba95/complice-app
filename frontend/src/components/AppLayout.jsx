import { NavLink, Outlet, useNavigate } from 'react-router'
import { clearToken } from '../api/client.js'

const NAV_ITEMS = [
  { to: '/preferences', label: 'Gustos', icon: '💛' },
  { to: '/proposal', label: 'Cita', icon: '✨' },
  { to: '/assistant', label: 'Asistente', icon: '💬' },
  { to: '/history', label: 'Historial', icon: '📖' },
]

// Layout de la app autenticada: header arriba y navegación inferior (mobile-first)
export default function AppLayout() {
  const navigate = useNavigate()

  function handleLogout() {
    clearToken()
    navigate('/login', { replace: true })
  }

  return (
    <div className="mx-auto flex min-h-dvh max-w-md flex-col">
      <header className="sticky top-0 z-10 flex items-center justify-between bg-cream/90 px-4 py-3 backdrop-blur">
        <span className="font-display text-2xl font-bold text-coral-600">Cómplice</span>
        <button
          type="button"
          onClick={handleLogout}
          className="rounded-full px-3 py-1 text-sm font-medium text-cocoa-700 hover:bg-blush-100"
        >
          Salir
        </button>
      </header>

      <main className="flex-1 px-4 pt-2 pb-28">
        <Outlet />
      </main>

      <nav className="fixed inset-x-0 bottom-0 z-10 border-t border-blush-200 bg-white/95 pb-[env(safe-area-inset-bottom)] backdrop-blur">
        <ul className="mx-auto grid max-w-md grid-cols-4">
          {NAV_ITEMS.map((item) => (
            <li key={item.to}>
              <NavLink
                to={item.to}
                className={({ isActive }) =>
                  `flex flex-col items-center gap-0.5 py-2.5 text-xs font-medium transition-colors ${
                    isActive ? 'text-coral-600' : 'text-cocoa-700/60'
                  }`
                }
              >
                <span className="text-xl" aria-hidden="true">{item.icon}</span>
                {item.label}
              </NavLink>
            </li>
          ))}
        </ul>
      </nav>
    </div>
  )
}
