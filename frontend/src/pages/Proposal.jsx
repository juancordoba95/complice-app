import { useRef, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api/client.js'
import Alert from '../components/Alert.jsx'
import Button from '../components/Button.jsx'
import ChipGroup from '../components/ChipGroup.jsx'
import { CATEGORY_ICONS, CATEGORY_LABELS, formatDistance } from '../lib/format.js'
import { TASTES_BY_KEY, fitsBudget, tastesOf } from '../lib/tastes.js'

const CATEGORY_OPTIONS = [
  { value: 'FOOD', label: 'Comida', icon: '🍽️' },
  { value: 'OUTDOOR', label: 'Aire libre', icon: '🌿' },
  { value: 'CULTURE', label: 'Cultura', icon: '🎭' },
  { value: 'SURPRISE', label: 'Sorpréndanos', icon: '🎲' },
]

const BUDGET_OPTIONS = [
  { value: 'LOW', label: 'Económico' },
  { value: 'MEDIUM', label: 'Intermedio' },
  { value: 'HIGH', label: 'Sin límite' },
]

// Tienen que coincidir con MIN_RADIUS_KM / MAX_RADIUS_KM del backend
const MIN_RADIUS_KM = 1
const MAX_RADIUS_KM = 50

const BUDGET_HINTS = { MEDIUM: 'Disponible desde presupuesto intermedio', HIGH: 'Disponible con presupuesto sin límite' }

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
  const [filters, setFilters] = useState({ category: 'SURPRISE', tastes: [], radiusKm: 5, budget: 'MEDIUM' })
  // Valor que muestra la barra mientras se arrastra; recién al soltarla pasa a filters y se busca
  const [sliderKm, setSliderKm] = useState(5)
  const [options, setOptions] = useState(null)
  // placeIds ya mostrados con estos filtros, para que "Ver otras opciones" traiga lugares nuevos
  const [seenIds, setSeenIds] = useState([])
  const [chosen, setChosen] = useState(null)
  const [loading, setLoading] = useState(false)
  const [choosingId, setChoosingId] = useState(null)
  const [error, setError] = useState(null)
  const [hasSearched, setHasSearched] = useState(false)

  const coordsRef = useRef(null)
  // Si hay búsquedas superpuestas (ej: cambios rápidos de filtros) solo se muestra la última
  const requestIdRef = useRef(0)

  async function search(searchFilters, { fresh }) {
    const requestId = ++requestIdRef.current
    setError(null)
    setLoading(true)
    setHasSearched(true)
    try {
      // La ubicación se pide una sola vez y se reutiliza
      coordsRef.current ??= await getPosition()
      const { lat, lng } = coordsRef.current
      const exclude = fresh ? [] : seenIds

      const params = new URLSearchParams({
        lat,
        lng,
        category: searchFilters.category,
        radiusKm: searchFilters.radiusKm,
        budget: searchFilters.budget,
      })
      if (searchFilters.category !== 'SURPRISE' && searchFilters.tastes.length > 0) {
        params.set('tastes', searchFilters.tastes.join(','))
      }
      if (exclude.length > 0) params.set('exclude', exclude.join(','))

      const result = await api.get(`/proposals/options?${params}`)
      if (requestId !== requestIdRef.current) return
      setOptions(result)
      setSeenIds([...exclude, ...result.map((option) => option.placeId)])
      setChosen(null)
    } catch (err) {
      if (requestId !== requestIdRef.current) return
      setError(err)
    } finally {
      if (requestId === requestIdRef.current) setLoading(false)
    }
  }

  // Cambiar un filtro arranca una búsqueda nueva; si todavía no buscaron, solo se guarda
  function applyFilters(changes, { forceSearch = false } = {}) {
    const next = { ...filters, ...changes }
    setFilters(next)
    setSeenIds([])
    if (forceSearch || hasSearched) {
      search(next, { fresh: true })
    } else {
      setOptions(null)
      setError(null)
    }
  }

  function handleCategory(category) {
    applyFilters({ category, tastes: [] })
  }

  function handleBudget(budget) {
    // Se sacan los gustos afinados que no entran en el nuevo presupuesto
    const tastes = filters.tastes.filter((key) => fitsBudget(TASTES_BY_KEY[key], budget))
    applyFilters({ budget, tastes })
  }

  // Se dispara al soltar la barra (mouse, dedo o teclado), no en cada movimiento
  function commitRadius() {
    if (sliderKm !== filters.radiusKm) {
      applyFilters({ radiusKm: sliderKm }, { forceSearch: true })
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
      setHasSearched(false)
    } catch (err) {
      setError(err)
    } finally {
      setChoosingId(null)
    }
  }

  const tasteOptions =
    filters.category === 'SURPRISE'
      ? []
      : tastesOf(filters.category).map((taste) => {
          const available = fitsBudget(taste, filters.budget)
          return {
            value: taste.key,
            label: taste.label,
            icon: taste.icon,
            disabled: !available,
            hint: available ? undefined : BUDGET_HINTS[taste.minBudget],
          }
        })

  return (
    <section className="space-y-6">
      <header>
        <h2 className="font-display text-3xl font-bold">¿Salimos?</h2>
        <p className="mt-2 text-cocoa-700">Contanos qué tienen ganas hoy y elegí el plan que más les guste.</p>
      </header>

      <div className="space-y-5 rounded-3xl bg-white p-5 shadow-sm ring-1 ring-blush-200/70">
        <ChipGroup label="¿Qué tienen ganas?" options={CATEGORY_OPTIONS} value={filters.category} onChange={handleCategory} />

        {filters.category === 'SURPRISE' ? (
          <p className="-mt-2 text-xs text-cocoa-700/70">Buscamos según los gustos que tengan en común.</p>
        ) : (
          <ChipGroup
            multiple
            label="Afinar (opcional)"
            options={tasteOptions}
            value={filters.tastes}
            onChange={(tastes) => applyFilters({ tastes })}
          />
        )}

        <div>
          <div className="mb-1.5 flex items-baseline justify-between">
            <label htmlFor="radius" className="text-xs font-semibold tracking-wide text-cocoa-700/70 uppercase">
              Distancia
            </label>
            <span className="text-sm font-semibold text-coral-600">Hasta {sliderKm} km</span>
          </div>
          <input
            id="radius"
            type="range"
            min={MIN_RADIUS_KM}
            max={MAX_RADIUS_KM}
            step={1}
            value={sliderKm}
            onChange={(e) => setSliderKm(Number(e.target.value))}
            onPointerUp={commitRadius}
            onKeyUp={commitRadius}
            className="w-full accent-coral-500"
          />
          <div className="flex justify-between text-[11px] text-cocoa-700/60">
            <span>{MIN_RADIUS_KM} km</span>
            <span>{MAX_RADIUS_KM} km</span>
          </div>
        </div>

        <ChipGroup label="Presupuesto" options={BUDGET_OPTIONS} value={filters.budget} onChange={handleBudget} />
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

      {options && options.length === 0 && !loading && (
        <Alert type="info">
          {seenIds.length > 0
            ? 'No encontramos más lugares con estos filtros.'
            : 'No encontramos lugares con estos filtros.'}{' '}
          Probá ampliar la distancia o el presupuesto.
        </Alert>
      )}

      {options && options.length > 0 && (
        <ul className={`space-y-3 transition-opacity ${loading ? 'opacity-50' : ''}`}>
          {options.map((option) => (
            <li key={option.placeId}>
              <OptionCard
                option={option}
                choosing={choosingId === option.placeId}
                disabled={choosingId !== null || loading}
                onChoose={() => handleChoose(option)}
              />
            </li>
          ))}
        </ul>
      )}

      {error && <ProposalError error={error} />}

      {options && options.length > 0 ? (
        <Button
          variant="secondary"
          loading={loading}
          disabled={choosingId !== null}
          onClick={() => search(filters, { fresh: false })}
        >
          {loading ? 'Buscando…' : 'Ver otras opciones'}
        </Button>
      ) : (
        <Button loading={loading} onClick={() => search(filters, { fresh: true })}>
          {loading ? 'Buscando…' : chosen ? 'Buscar otra cita' : 'Mostrame opciones ✨'}
        </Button>
      )}
    </section>
  )
}

function OptionCard({ option, choosing, disabled, onChoose }) {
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
      <Button className="mt-3 py-2.5" loading={choosing} disabled={disabled} onClick={onChoose}>
        Elegir esta
      </Button>
    </article>
  )
}

// El 409 cubre varios casos (sin gustos cargados, sin pareja activa, lugar repetido); se distinguen por el mensaje
function ProposalError({ error }) {
  if (error.status === 409 && /gustos/i.test(error.message)) {
    return (
      <Alert>
        <p className="font-semibold">Faltan gustos por cargar</p>
        <p className="mt-1">
          Para “Sorpréndanos” al menos uno de los dos tiene que cargar sus gustos. O elegí una categoría.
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
