import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api/client.js'
import Alert from '../components/Alert.jsx'
import Button from '../components/Button.jsx'
import ChipGroup from '../components/ChipGroup.jsx'
import Spinner from '../components/Spinner.jsx'
import { fetchCurrentUser } from '../lib/session.js'
import { TASTE_CATEGORIES, tastesOf } from '../lib/tastes.js'

const EMPTY_TASTES = { FOOD: [], OUTDOOR: [], CULTURE: [] }

// Perfil de gustos: el usuario marca con chips lo que le gusta de cada categoría
export default function Preferences() {
  const [user, setUser] = useState(null)
  const [tastes, setTastes] = useState(null)
  const [savedTastes, setSavedTastes] = useState(null)
  const [loadError, setLoadError] = useState('')
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [saved, setSaved] = useState(false)

  useEffect(() => {
    Promise.all([fetchCurrentUser(), api.get('/preferences')])
      .then(([currentUser, preferences]) => {
        const loaded = { ...EMPTY_TASTES }
        for (const preference of preferences) {
          loaded[preference.category] = preference.tastes
        }
        setUser(currentUser)
        setTastes(loaded)
        setSavedTastes(loaded)
      })
      .catch((err) => setLoadError(err.message))
  }, [])

  function update(category, selected) {
    setTastes((prev) => ({ ...prev, [category]: selected }))
    setSaved(false)
  }

  async function handleSave() {
    setError('')
    setSaved(false)
    setSaving(true)
    try {
      // Una fila por categoría: el backend hace upsert (y borra la fila si la lista viene vacía)
      for (const { key } of TASTE_CATEGORIES) {
        await api.post('/preferences', { category: key, tastes: tastes[key] })
      }
      setSavedTastes(tastes)
      setSaved(true)
    } catch (err) {
      setError(err.message)
    } finally {
      setSaving(false)
    }
  }

  if (loadError) return <Alert>{loadError}</Alert>
  if (!tastes) return <Spinner />

  const total = TASTE_CATEGORIES.reduce((sum, { key }) => sum + tastes[key].length, 0)
  const dirty = JSON.stringify(tastes) !== JSON.stringify(savedTastes)

  return (
    <section className="space-y-5">
      <header className="flex items-center gap-4">
        <span
          className="flex size-16 shrink-0 items-center justify-center rounded-full bg-gradient-to-br from-coral-400 to-coral-600 font-display text-2xl font-bold text-white"
          aria-hidden="true"
        >
          {user.name.charAt(0).toUpperCase()}
        </span>
        <div className="min-w-0">
          <h2 className="truncate font-display text-2xl font-bold">{user.name}</h2>
          <p className="text-sm text-cocoa-700">
            {user.partnerName ? `En pareja con ${user.partnerName}` : 'Todavía sin pareja conectada'}
          </p>
        </div>
      </header>

      <div>
        <h3 className="font-display text-xl font-bold">Mis gustos</h3>
        <p className="mt-1 text-sm text-cocoa-700">
          Marcá lo que te gusta. Con “Sorpréndanos” buscamos lo que tengan en común.
        </p>
      </div>

      {TASTE_CATEGORIES.map((category) => (
        <div key={category.key} className="rounded-3xl bg-white p-5 shadow-sm ring-1 ring-blush-200/70">
          <p className="mb-3 flex items-center gap-2 font-semibold">
            <span aria-hidden="true">{category.icon}</span>
            {category.label}
            {tastes[category.key].length > 0 && (
              <span className="ml-auto rounded-full bg-blush-100 px-2 py-0.5 text-xs font-medium text-coral-600">
                {tastes[category.key].length}
              </span>
            )}
          </p>
          <ChipGroup
            multiple
            label=""
            options={tastesOf(category.key).map((taste) => ({ value: taste.key, label: taste.label, icon: taste.icon }))}
            value={tastes[category.key]}
            onChange={(selected) => update(category.key, selected)}
          />
        </div>
      ))}

      {total === 0 && <Alert type="info">Elegí al menos un gusto para que podamos sorprenderlos.</Alert>}
      <Alert>{error}</Alert>
      {saved && (
        <Alert type="success">
          ¡Listo, guardamos tus gustos!{' '}
          <Link to="/proposal" className="font-semibold underline">
            Pedir una cita
          </Link>
        </Alert>
      )}

      <div className="sticky bottom-24 z-10">
        <Button loading={saving} disabled={!dirty} onClick={handleSave}>
          {dirty ? 'Guardar cambios' : 'Gustos guardados'}
        </Button>
      </div>
    </section>
  )
}
