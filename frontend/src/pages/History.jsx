import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api/client.js'
import Alert from '../components/Alert.jsx'
import Spinner from '../components/Spinner.jsx'
import { CATEGORY_ICONS, CATEGORY_LABELS, formatDate } from '../lib/format.js'

export default function History() {
  const [proposals, setProposals] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    api
      .get('/proposals/history')
      .then(setProposals)
      .catch(setError)
  }, [])

  return (
    <section className="space-y-5">
      <header>
        <h2 className="font-display text-3xl font-bold">Historial</h2>
        <p className="mt-2 text-cocoa-700">Todas las citas que eligieron.</p>
      </header>

      {error ? (
        error.status === 409 ? (
          <Alert>
            <p>Todavía no tenés una pareja conectada.</p>
            <Link to="/couple" className="mt-2 inline-block font-semibold underline">
              Conectar con mi pareja
            </Link>
          </Alert>
        ) : (
          <Alert>{error.message}</Alert>
        )
      ) : !proposals ? (
        <Spinner />
      ) : proposals.length === 0 ? (
        <div className="rounded-3xl border border-dashed border-blush-200 bg-white/70 p-8 text-center">
          <p className="text-4xl" aria-hidden="true">📖</p>
          <p className="mt-3 text-cocoa-700">Todavía no pidieron ninguna cita.</p>
          <Link to="/proposal" className="mt-3 inline-block font-semibold text-coral-600 underline">
            Pedir la primera
          </Link>
        </div>
      ) : (
        <ul className="space-y-3">
          {proposals.map((proposal) => (
            <li key={proposal.id}>
              <HistoryItem
                proposal={proposal}
                onDeleted={() => setProposals((prev) => prev.filter((p) => p.id !== proposal.id))}
              />
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}

function HistoryItem({ proposal, onDeleted }) {
  const [confirming, setConfirming] = useState(false)
  const [deleting, setDeleting] = useState(false)
  const [error, setError] = useState('')

  async function handleDelete() {
    setError('')
    setDeleting(true)
    try {
      await api.del(`/proposals/${proposal.id}`)
      onDeleted()
    } catch (err) {
      setError(err.message)
      setDeleting(false)
      setConfirming(false)
    }
  }

  return (
    <div className="rounded-3xl bg-white p-4 shadow-sm ring-1 ring-blush-200/70">
      <div className="flex gap-4">
        <span
          className="flex size-12 shrink-0 items-center justify-center rounded-2xl bg-blush-100 text-2xl"
          aria-hidden="true"
        >
          {CATEGORY_ICONS[proposal.category]}
        </span>
        <div className="min-w-0 flex-1">
          <p className="text-xs font-medium text-coral-600">
            {CATEGORY_LABELS[proposal.category]} · {formatDate(proposal.createdAt)}
          </p>
          <p className="mt-0.5 font-semibold">{proposal.placeName}</p>
          <p className="mt-0.5 text-sm text-cocoa-700">{proposal.placeAddress}</p>
        </div>
        {!confirming && (
          <button
            type="button"
            onClick={() => setConfirming(true)}
            aria-label={`Borrar ${proposal.placeName}`}
            className="-mt-1 -mr-1 size-9 shrink-0 rounded-full text-lg text-cocoa-700/50 hover:bg-blush-100 hover:text-coral-600"
          >
            🗑
          </button>
        )}
      </div>

      {confirming && (
        <div className="mt-3 flex items-center justify-between gap-3 rounded-2xl bg-blush-100/60 px-3 py-2">
          <span className="text-sm text-cocoa-700">¿Borrar esta cita?</span>
          <div className="flex gap-2">
            <button
              type="button"
              onClick={() => setConfirming(false)}
              disabled={deleting}
              className="rounded-full px-3 py-1.5 text-sm font-medium text-cocoa-700 hover:bg-white"
            >
              No
            </button>
            <button
              type="button"
              onClick={handleDelete}
              disabled={deleting}
              className="rounded-full bg-coral-500 px-4 py-1.5 text-sm font-semibold text-white hover:bg-coral-600 disabled:opacity-60"
            >
              {deleting ? 'Borrando…' : 'Sí, borrar'}
            </button>
          </div>
        </div>
      )}

      {error && (
        <div className="mt-3">
          <Alert>{error}</Alert>
        </div>
      )}
    </div>
  )
}
