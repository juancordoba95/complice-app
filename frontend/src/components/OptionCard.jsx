import { CATEGORY_ICONS, CATEGORY_LABELS, formatDistance } from '../lib/format.js'
import { TASTES_BY_KEY } from '../lib/tastes.js'
import Button from './Button.jsx'

// Tarjeta de un lugar propuesto, con el botón para elegirlo (o la marca de elegido)
export default function OptionCard({ option, choosing = false, chosen = false, disabled = false, onChoose }) {
  const taste = TASTES_BY_KEY[option.taste]
  return (
    <article className="rounded-3xl bg-white p-4 shadow-sm ring-1 ring-blush-200/70">
      <div className="flex items-start gap-3">
        <span
          className="flex size-11 shrink-0 items-center justify-center rounded-2xl bg-blush-100 text-xl"
          aria-hidden="true"
        >
          {taste?.icon ?? CATEGORY_ICONS[option.category]}
        </span>
        <div className="min-w-0 flex-1">
          <div className="flex items-baseline justify-between gap-2">
            <h3 className="font-semibold">{option.placeName}</h3>
            {option.distanceMeters != null && (
              <span className="shrink-0 rounded-full bg-coral-400/15 px-2 py-0.5 text-xs font-semibold text-coral-600">
                {formatDistance(option.distanceMeters)}
              </span>
            )}
          </div>
          <p className="mt-0.5 text-sm text-cocoa-700">{option.placeAddress}</p>
          <p className="mt-1 text-xs text-cocoa-700/60">
            {CATEGORY_LABELS[option.category]}
            {taste && ` · ${taste.label}`}
          </p>
        </div>
      </div>
      {chosen ? (
        <p className="mt-3 rounded-2xl bg-emerald-50 py-2.5 text-center text-sm font-semibold text-emerald-800">
          ¡Elegida! Ya está en el historial ✓
        </p>
      ) : (
        <Button className="mt-3 py-2.5" loading={choosing} disabled={disabled} onClick={onChoose}>
          Elegir esta
        </Button>
      )}
    </article>
  )
}
