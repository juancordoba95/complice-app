import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api/client.js'
import Alert from '../components/Alert.jsx'
import Button from '../components/Button.jsx'
import Spinner from '../components/Spinner.jsx'
import { CATEGORY_ICONS, CATEGORY_LABELS } from '../lib/format.js'

// FOOD, OUTDOOR y CULTURE: nivel de interés del 1 al 5 (el backend espera un entero)
const INTEREST_CATEGORIES = [
  { key: 'FOOD', hint: 'Restaurantes y salidas a comer' },
  { key: 'OUTDOOR', hint: 'Parques y planes al aire libre' },
  { key: 'CULTURE', hint: 'Museos y propuestas culturales' },
]
const INTEREST_LEVELS = ['1', '2', '3', '4', '5']

// BUDGET: el backend espera LOW, MEDIUM o HIGH
const BUDGET_OPTIONS = [
  { value: 'LOW', label: '$', hint: 'Económico' },
  { value: 'MEDIUM', label: '$$', hint: 'Intermedio' },
  { value: 'HIGH', label: '$$$', hint: 'Darse un gusto' },
]

const ALL_CATEGORIES = ['FOOD', 'OUTDOOR', 'CULTURE', 'BUDGET']

export default function Preferences() {
  const [values, setValues] = useState(null)
  const [loadError, setLoadError] = useState('')
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [saved, setSaved] = useState(false)

  useEffect(() => {
    api
      .get('/preferences')
      .then((preferences) => {
        setValues(Object.fromEntries(preferences.map((p) => [p.category, p.value])))
      })
      .catch((err) => setLoadError(err.message))
  }, [])

  function update(category, value) {
    setValues((prev) => ({ ...prev, [category]: value }))
    setSaved(false)
  }

  async function handleSave() {
    setError('')
    setSaved(false)
    setSaving(true)
    try {
      // Una fila por categoría: el backend hace upsert en cada POST
      for (const category of ALL_CATEGORIES) {
        await api.post('/preferences', { category, value: values[category] })
      }
      setSaved(true)
    } catch (err) {
      setError(err.message)
    } finally {
      setSaving(false)
    }
  }

  if (loadError) return <Alert>{loadError}</Alert>
  if (!values) return <Spinner />

  const complete = ALL_CATEGORIES.every((category) => values[category])

  return (
    <section className="space-y-5">
      <header>
        <h2 className="font-display text-3xl font-bold">Tus gustos</h2>
        <p className="mt-2 text-cocoa-700">¿Cuánto te copa cada plan? Así armamos citas a la medida de los dos.</p>
      </header>

      {INTEREST_CATEGORIES.map(({ key, hint }) => (
        <fieldset key={key} className="rounded-3xl bg-white p-5 shadow-sm ring-1 ring-blush-200/70">
          <legend className="sr-only">{CATEGORY_LABELS[key]}</legend>
          <div className="flex items-center gap-3">
            <span className="text-2xl" aria-hidden="true">{CATEGORY_ICONS[key]}</span>
            <div>
              <p className="font-semibold">{CATEGORY_LABELS[key]}</p>
              <p className="text-xs text-cocoa-700/70">{hint}</p>
            </div>
          </div>
          <div className="mt-4 grid grid-cols-5 gap-2">
            {INTEREST_LEVELS.map((level) => (
              <OptionButton
                key={level}
                selected={values[key] === level}
                onClick={() => update(key, level)}
                ariaLabel={`${CATEGORY_LABELS[key]}: ${level} de 5`}
              >
                {level}
              </OptionButton>
            ))}
          </div>
          <div className="mt-1.5 flex justify-between px-1 text-[11px] text-cocoa-700/60">
            <span>Poco</span>
            <span>Me encanta</span>
          </div>
        </fieldset>
      ))}

      <fieldset className="rounded-3xl bg-white p-5 shadow-sm ring-1 ring-blush-200/70">
        <legend className="sr-only">{CATEGORY_LABELS.BUDGET}</legend>
        <div className="flex items-center gap-3">
          <span className="text-2xl" aria-hidden="true">{CATEGORY_ICONS.BUDGET}</span>
          <div>
            <p className="font-semibold">{CATEGORY_LABELS.BUDGET}</p>
            <p className="text-xs text-cocoa-700/70">Se usa el más cuidadoso de los dos</p>
          </div>
        </div>
        <div className="mt-4 grid grid-cols-3 gap-2">
          {BUDGET_OPTIONS.map((option) => (
            <OptionButton
              key={option.value}
              selected={values.BUDGET === option.value}
              onClick={() => update('BUDGET', option.value)}
            >
              <span className="block text-lg">{option.label}</span>
              <span className="block text-[11px] font-normal">{option.hint}</span>
            </OptionButton>
          ))}
        </div>
      </fieldset>

      {!complete && <Alert type="info">Completá las cuatro categorías para guardar.</Alert>}
      <Alert>{error}</Alert>
      {saved && (
        <Alert type="success">
          ¡Listo, guardamos tus gustos!{' '}
          <Link to="/proposal" className="font-semibold underline">
            Pedir una cita
          </Link>
        </Alert>
      )}

      <Button loading={saving} disabled={!complete} onClick={handleSave}>
        Guardar gustos
      </Button>
    </section>
  )
}

function OptionButton({ selected, onClick, ariaLabel, children }) {
  return (
    <button
      type="button"
      onClick={onClick}
      aria-pressed={selected}
      aria-label={ariaLabel}
      className={`rounded-2xl py-2.5 font-semibold transition-colors ${
        selected ? 'bg-coral-500 text-white shadow-md shadow-coral-500/25' : 'bg-blush-100/60 text-cocoa-700 hover:bg-blush-100'
      }`}
    >
      {children}
    </button>
  )
}
