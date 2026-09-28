import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api/client.js'
import Alert from '../components/Alert.jsx'
import Button from '../components/Button.jsx'
import ChipGroup from '../components/ChipGroup.jsx'
import { CATEGORY_ICONS, CATEGORY_LABELS, formatDistance } from '../lib/format.js'

const CATEGORY_OPTIONS = [
  { value: 'FOOD', label: 'Comida', icon: '🍝' },
  { value: 'OUTDOOR', label: 'Aire libre', icon: '🌳' },
  { value: 'CULTURE', label: 'Cultura', icon: '🎭' },
  { value: 'SURPRISE', label: 'Sorpréndanos', icon: '🎲' },
]

const DISTANCE_OPTIONS = [
  { value: 'NEAR', label: 'Cerca (2 km)' },
  { value: 'CITY', label: 'En la ciudad (10 km)' },
  { value: 'GETAWAY', label: 'Escapada (10–60 km)' },
]

const BUDGET_OPTIONS = [
  { value: 'LOW', label: 'Económico' },
  { value: 'MEDIUM', label: 'Intermedio' },
  { value: 'HIGH', label: 'Sin límite' },
]

const GEOLOCATION_ERRORS = {
  1: 'Necesitamos permiso para usar tu ubicación. Habilitalo en el navegador y probá de nuevo.',
  2: 'No pudimos obtener tu ubicación. Revisá que el GPS esté activado.',
  3: 'La ubicación tardó demasiado. Probá de nuevo.',
}

function getPosition() {
  return new Promise((resolve, reject) => {
    if (!window.isSecureContext || !navigator.geolocation) {
      reject(new Error('Tu navegador no permite usar la ubicación en esta página. Entrá por https://.'))
      return
    }
    navigator.geolocation.getCurrentPosition(
      (position) => resolve({ lat: position.coords.latitude, lng: position.coords.longitude }),
      (err) => reject(new Error(GEOLOCATION_ERRORS[err.code] ?? GEOLOCATION_ERRORS[2])),
      { enableHighAccuracy: false, timeout: 15000, maximumAge: 60000 },
    )
  })
}

export default function Proposal() {
  const [coords, setCoords] = useState(null)
  const [options, setOptions] = useState(null)
  // placeIds ya mostrados en esta sesión, para que "Ver otras opciones" traiga lugares nuevos
  const [seenIds, setSeenIds] = useState([])
  const [chosen, setChosen] = useState(null)
  const [loading, setLoading] = useState(false)
  const [choosingId, setChoosingId] = useState(null)
  const [error, setError] = useState(null)
  const [filters, setFilters] = useState({ category: 'SURPRISE', distance: 'CITY', budget: 'MEDIUM' })

  // El presupuesto arranca en el que el usuario guardó en sus gustos
  useEffect(() => {
    api
      .get('/preferences')
      .then((preferences) => {
        const saved = preferences.find((p) => p.category === 'BUDGET')
        if (saved) setFilters((prev) => ({ ...prev, budget: saved.value }))
      })
      .catch(() => {
        // Sin preferencias queda "Intermedio"; no hace falta mostrar error acá
      })
  }, [])

  // Cambiar un filtro arranca una búsqueda nueva: se limpian las opciones y los lugares vistos
  function updateFilter(name, value) {
    setFilters((prev) => ({ ...prev, [name]: value }))
    setOptions(null)
    setSeenIds([])
    setError(null)
  }

  async function loadOptions({ fresh }) {
    setError(null)
    setLoading(true)
    try {
      // La ubicación se pide una sola vez y se reutiliza
      const position = coords ?? (await getPosition())
      setCoords(position)
      const exclude = fresh ? [] : seenIds
      const params = new URLSearchParams({ lat: position.lat, lng: position.lng, ...filters })
      if (exclude.length > 0) params.set('exclude', exclude.join(','))

      const result = await api.get(`/proposals/options?${params}`)
      setOptions(result)
      setSeenIds([...exclude, ...result.map((option) => option.placeId)])
      setChosen(null)
    } catch (err) {
      setError(err)
    } finally {
      setLoading(false)
    }
  }

  async function handleChoose(option) {
    setError(null)
    setChoosingId(option.placeId)
    try {
      await api.post('/proposals', {
        placeId: option.placeId,
        placeName: option.placeName,
        placeAddress: option.placeAddress,
        category: option.category,
      })
      setChosen(option)
      setOptions(null)
      setSeenIds([])
    } catch (err) {
      setError(err)
    } finally {
      setChoosingId(null)
    }
  }

  return (
    <section className="space-y-6">
      <header>
        <h2 className="font-display text-3xl font-bold">¿Salimos?</h2>
        <p className="mt-2 text-cocoa-700">Contanos qué tienen ganas hoy y elegí el plan que más les guste.</p>
      </header>

      <div className="space-y-4">
        <ChipGroup
          label="¿Qué tienen ganas?"
          options={CATEGORY_OPTIONS}
          value={filters.category}
          onChange={(value) => updateFilter('category', value)}
        />
        <ChipGroup
          label="Distancia"
          options={DISTANCE_OPTIONS}
          value={filters.distance}
          onChange={(value) => updateFilter('distance', value)}
        />
        <ChipGroup
          label="Presupuesto"
          options={BUDGET_OPTIONS}
          value={filters.budget}
          onChange={(value) => updateFilter('budget', value)}
        />
        {filters.category === 'SURPRISE' && (
          <p className="text-xs text-cocoa-700/70">Con “Sorpréndanos” elegimos según los gustos de los dos.</p>
        )}
      </div>

      {chosen && (
        <div className="space-y-4 rounded-3xl bg-white p-6 text-center shadow-lg shadow-blush-200/60 ring-1 ring-blush-200/70">
          <p className="text-5xl" aria-hidden="true">🥂</p>
          <h3 className="font-display text-2xl font-bold">¡Cita elegida!</h3>
          <p className="text-cocoa-700">
            <span className="font-semibold text-cocoa-900">{chosen.placeName}</span>
            <br />
            {chosen.placeAddress}
          </p>
          <Link to="/history" className="inline-block font-semibold text-coral-600 underline">
            Ver en el historial
          </Link>
        </div>
      )}

      {options && options.length === 0 && (
        <Alert type="info">
          {seenIds.length > 0
            ? 'No encontramos más lugares con estos filtros.'
            : 'No encontramos lugares con estos filtros.'}{' '}
          Probá ampliar la distancia o el presupuesto.
        </Alert>
      )}

      {options && options.length > 0 && (
        <ul className="space-y-3">
          {options.map((option) => (
            <li key={option.placeId}>
              <OptionCard
                option={option}
                choosing={choosingId === option.placeId}
                disabled={choosingId !== null}
                onChoose={() => handleChoose(option)}
              />
            </li>
          ))}
        </ul>
      )}

      {error && <ProposalError error={error} />}

      {options ? (
        <Button variant="secondary" loading={loading} disabled={choosingId !== null} onClick={() => loadOptions({ fresh: false })}>
          {loading ? 'Buscando…' : 'Ver otras opciones'}
        </Button>
      ) : (
        <Button loading={loading} onClick={() => loadOptions({ fresh: true })}>
          {loading ? 'Buscando…' : chosen ? 'Buscar otra cita' : 'Mostrame opciones ✨'}
        </Button>
      )}
    </section>
  )
}

function OptionCard({ option, choosing, disabled, onChoose }) {
  return (
    <article className="rounded-3xl bg-white p-4 shadow-sm ring-1 ring-blush-200/70">
      <div className="flex items-start gap-3">
        <span
          className="flex size-11 shrink-0 items-center justify-center rounded-2xl bg-blush-100 text-xl"
          aria-hidden="true"
        >
          {CATEGORY_ICONS[option.category]}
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
          <p className="mt-1 text-xs text-cocoa-700/60">{CATEGORY_LABELS[option.category]}</p>
        </div>
      </div>
      <Button className="mt-3 py-2.5" loading={choosing} disabled={disabled} onClick={onChoose}>
        Elegir esta
      </Button>
    </article>
  )
}

// El 409 cubre varios casos (faltan preferencias, no hay pareja activa, lugar repetido); se distinguen por el mensaje
function ProposalError({ error }) {
  if (error.status === 409 && /preferencias/i.test(error.message)) {
    return (
      <Alert>
        <p className="font-semibold">Faltan gustos por cargar</p>
        <p className="mt-1">
          Los dos tienen que completar sus preferencias antes de pedir una cita. Si ya cargaste las tuyas, pedile a tu
          pareja que cargue las suyas.
        </p>
        <Link to="/preferences" className="mt-2 inline-block font-semibold underline">
          Ir a mis gustos
        </Link>
      </Alert>
    )
  }

  if (error.status === 409 && /pareja activa/i.test(error.message)) {
    return (
      <Alert>
        <p>Todavía no tenés una pareja conectada.</p>
        <Link to="/couple" className="mt-2 inline-block font-semibold underline">
          Conectar con mi pareja
        </Link>
      </Alert>
    )
  }

  return <Alert>{error.message}</Alert>
}
