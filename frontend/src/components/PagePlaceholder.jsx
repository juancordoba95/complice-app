// Tarjeta genérica para las pantallas que todavía no están implementadas
export default function PagePlaceholder({ title, description }) {
  return (
    <section>
      <h2 className="font-display text-3xl font-bold text-cocoa-900">{title}</h2>
      <p className="mt-2 text-cocoa-700">{description}</p>
      <div className="mt-6 rounded-3xl border border-dashed border-blush-200 bg-white/70 p-6 text-center text-sm text-cocoa-700/70">
        Próximamente
      </div>
    </section>
  )
}
