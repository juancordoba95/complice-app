const STYLES = {
  error: 'border-coral-400/40 bg-coral-400/10 text-coral-600',
  success: 'border-emerald-300 bg-emerald-50 text-emerald-800',
  info: 'border-blush-200 bg-blush-100/60 text-cocoa-700',
}

// Mensaje destacado para errores, confirmaciones o avisos
export default function Alert({ type = 'error', children }) {
  if (!children) return null
  return (
    <div role={type === 'error' ? 'alert' : 'status'} className={`rounded-2xl border px-4 py-3 text-sm ${STYLES[type]}`}>
      {children}
    </div>
  )
}
