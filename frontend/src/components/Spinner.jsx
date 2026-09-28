export default function Spinner({ label = 'Cargando…' }) {
  return (
    <div className="flex flex-col items-center gap-3 py-16 text-sm text-cocoa-700" role="status">
      <span className="size-8 animate-spin rounded-full border-3 border-coral-400 border-t-transparent" aria-hidden="true" />
      {label}
    </div>
  )
}
