// Fila de chips de selección única; hacen salto de línea para que no se corten en pantallas chicas
export default function ChipGroup({ label, options, value, onChange }) {
  return (
    <div role="radiogroup" aria-label={label}>
      <p className="mb-1.5 text-xs font-semibold tracking-wide text-cocoa-700/70 uppercase">{label}</p>
      <div className="flex flex-wrap gap-2">
        {options.map((option) => {
          const selected = option.value === value
          return (
            <button
              key={option.value}
              type="button"
              role="radio"
              aria-checked={selected}
              onClick={() => onChange(option.value)}
              className={`rounded-full px-3.5 py-2 text-sm font-medium whitespace-nowrap transition-colors ${
                selected
                  ? 'bg-coral-500 text-white shadow-md shadow-coral-500/25'
                  : 'bg-white text-cocoa-700 ring-1 ring-blush-200 hover:bg-blush-100'
              }`}
            >
              {option.icon && <span aria-hidden="true">{option.icon} </span>}
              {option.label}
            </button>
          )
        })}
      </div>
    </div>
  )
}
