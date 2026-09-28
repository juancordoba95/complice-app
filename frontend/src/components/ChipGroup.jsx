// Chips que hacen salto de línea para que no se corten en pantallas chicas.
// multiple=false: value es un string (selección única). multiple=true: value es un array.
export default function ChipGroup({ label, options, value, onChange, multiple = false }) {
  function isSelected(optionValue) {
    return multiple ? value.includes(optionValue) : value === optionValue
  }

  function handleClick(optionValue) {
    if (!multiple) {
      onChange(optionValue)
      return
    }
    onChange(isSelected(optionValue) ? value.filter((v) => v !== optionValue) : [...value, optionValue])
  }

  return (
    <div role={multiple ? 'group' : 'radiogroup'} aria-label={label}>
      {label && <p className="mb-1.5 text-xs font-semibold tracking-wide text-cocoa-700/70 uppercase">{label}</p>}
      <div className="flex flex-wrap gap-2">
        {options.map((option) => {
          const selected = isSelected(option.value)
          return (
            <button
              key={option.value}
              type="button"
              role={multiple ? 'checkbox' : 'radio'}
              aria-checked={selected}
              disabled={option.disabled}
              title={option.hint}
              onClick={() => handleClick(option.value)}
              className={`rounded-full px-3.5 py-2 text-sm font-medium whitespace-nowrap transition-colors disabled:cursor-not-allowed disabled:opacity-40 ${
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
