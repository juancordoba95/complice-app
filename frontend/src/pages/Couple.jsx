import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router'
import { api } from '../api/client.js'
import Alert from '../components/Alert.jsx'
import Button from '../components/Button.jsx'
import Spinner from '../components/Spinner.jsx'
import TextField from '../components/TextField.jsx'
import { formatDateTime } from '../lib/format.js'
import { fetchCurrentUser } from '../lib/session.js'

export default function Couple() {
  const navigate = useNavigate()
  const [currentUser, setCurrentUser] = useState(null)
  const [invite, setInvite] = useState(null)
  const [loadError, setLoadError] = useState('')

  useEffect(() => {
    fetchCurrentUser()
      .then((user) => {
        setCurrentUser(user)
        if (user.coupleStatus === 'PENDING') {
          setInvite({ code: user.inviteCode, expiresAt: user.inviteExpiresAt })
        }
      })
      .catch((err) => setLoadError(err.message))
  }, [])

  if (loadError) return <Alert>{loadError}</Alert>
  if (!currentUser) return <Spinner />

  if (currentUser.coupleStatus === 'ACTIVE') {
    return (
      <section className="space-y-6 text-center">
        <p className="pt-6 text-6xl" aria-hidden="true">💑</p>
        <h2 className="font-display text-3xl font-bold">
          Estás en pareja con {currentUser.partnerName ?? 'tu cómplice'}
        </h2>
        <p className="text-cocoa-700">Ya pueden pedir propuestas de citas juntos.</p>
        <Button onClick={() => navigate('/proposal')}>Pedir una cita</Button>
      </section>
    )
  }

  return (
    <section className="space-y-6">
      <header>
        <h2 className="font-display text-3xl font-bold">Hola, {currentUser.name} 👋</h2>
        <p className="mt-2 text-cocoa-700">
          Para empezar, conectate con tu pareja: generá un código y compartíselo, o ingresá el que te pasó.
        </p>
      </header>

      <InviteCard invite={invite} onInvite={setInvite} />

      <div className="flex items-center gap-3 text-xs font-medium tracking-wide text-cocoa-700/60 uppercase">
        <span className="h-px flex-1 bg-blush-200" />o<span className="h-px flex-1 bg-blush-200" />
      </div>

      <JoinCard onJoined={() => navigate('/preferences', { replace: true })} />
    </section>
  )
}

function InviteCard({ invite, onInvite }) {
  const navigate = useNavigate()
  const [loading, setLoading] = useState(false)
  const [checking, setChecking] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [copied, setCopied] = useState(false)

  async function handleGenerate() {
    setError('')
    setLoading(true)
    try {
      const couple = await api.post('/couples/invite')
      onInvite({ code: couple.inviteCode, expiresAt: couple.expiresAt })
    } catch (err) {
      setError(err.message)
    } finally {
      setLoading(false)
    }
  }

  async function handleCopy() {
    try {
      await navigator.clipboard.writeText(invite.code)
      setCopied(true)
      setTimeout(() => setCopied(false), 2000)
    } catch {
      setError('No pudimos copiar el código. Copialo a mano.')
    }
  }

  // Quien generó el código no se entera solo cuando su pareja se une: lo consulta con este botón
  async function handleCheck() {
    setError('')
    setNotice('')
    setChecking(true)
    try {
      const user = await fetchCurrentUser()
      if (user.coupleStatus === 'ACTIVE') {
        navigate('/preferences', { replace: true })
        return
      }
      setNotice('Tu pareja todavía no usó el código.')
    } catch (err) {
      setError(err.message)
    } finally {
      setChecking(false)
    }
  }

  return (
    <div className="space-y-4 rounded-3xl bg-white p-5 shadow-sm ring-1 ring-blush-200/70">
      <h3 className="font-semibold">Invitar a mi pareja</h3>

      {invite ? (
        <>
          <div className="rounded-2xl bg-blush-100/70 py-5 text-center">
            <p className="font-mono text-4xl font-bold tracking-[0.3em] text-coral-600 select-all">{invite.code}</p>
            <p className="mt-2 text-xs text-cocoa-700">Vence el {formatDateTime(invite.expiresAt)}</p>
          </div>
          <Button variant="secondary" onClick={handleCopy}>
            {copied ? '¡Copiado! ✓' : 'Copiar código'}
          </Button>
          <Button variant="secondary" loading={checking} onClick={handleCheck}>
            Ya se unió, continuar
          </Button>
          <Alert type="info">{notice}</Alert>
        </>
      ) : (
        <>
          <p className="text-sm text-cocoa-700">
            Te damos un código de un solo uso que vence en 48 horas.
          </p>
          <Button loading={loading} onClick={handleGenerate}>
            Generar código
          </Button>
        </>
      )}

      <Alert>{error}</Alert>
    </div>
  )
}

function JoinCard({ onJoined }) {
  const [code, setCode] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  async function handleSubmit(event) {
    event.preventDefault()
    setError('')
    setLoading(true)
    try {
      await api.post('/couples/join', { inviteCode: code.trim().toUpperCase() })
      onJoined()
    } catch (err) {
      setError(err.message)
      setLoading(false)
    }
  }

  return (
    <form onSubmit={handleSubmit} className="space-y-4 rounded-3xl bg-white p-5 shadow-sm ring-1 ring-blush-200/70">
      <h3 className="font-semibold">Tengo un código</h3>
      <TextField
        id="inviteCode"
        label="Código de invitación"
        placeholder="ABC123"
        autoComplete="off"
        autoCapitalize="characters"
        maxLength={6}
        required
        value={code}
        onChange={(e) => setCode(e.target.value.toUpperCase())}
        className="text-center font-mono text-xl tracking-[0.3em] uppercase"
      />
      <Alert>{error}</Alert>
      <Button type="submit" loading={loading} disabled={code.trim().length === 0}>
        Unirme
      </Button>
    </form>
  )
}
