import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api/client.js'
import OptionCard from '../components/OptionCard.jsx'
import { getPosition } from '../lib/geolocation.js'

const STORAGE_KEY = 'assistantChat'
// El backend solo usa los últimos 10 mensajes
const MAX_SENT_MESSAGES = 10

const GREETING = {
  id: 'greeting',
  role: 'assistant',
  local: true,
  text: '¡Hola! Contame qué tienen ganas de hacer y les busco lugares reales cerca. Por ejemplo: “algo tranqui para tomar un café”.',
}

const SUGGESTIONS = ['Un café tranqui cerca', 'Cena especial, sin mirar el precio', 'Plan al aire libre y barato']

// El historial vive en sessionStorage: sobrevive al cambiar de pestaña, se borra al cerrar el navegador
function loadHistory() {
  try {
    const saved = JSON.parse(sessionStorage.getItem(STORAGE_KEY))
    return Array.isArray(saved) && saved.length > 0 ? saved : [GREETING]
  } catch {
    return [GREETING]
  }
}

function saveHistory(messages) {
  try {
    sessionStorage.setItem(STORAGE_KEY, JSON.stringify(messages))
  } catch {
    // Sin storage el chat funciona igual, solo no se conserva
  }
}

let nextId = Date.now()
const newId = () => String(nextId++)

export default function Assistant() {
  const [messages, setMessages] = useState(loadHistory)
  const [input, setInput] = useState('')
  const [sending, setSending] = useState(false)
  const coordsRef = useRef(null)
  const bottomRef = useRef(null)

  useEffect(() => {
    saveHistory(messages)
    bottomRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' })
  }, [messages])

  async function send(text) {
    const trimmed = text.trim()
    if (!trimmed || sending) return

    const userMessage = { id: newId(), role: 'user', text: trimmed }
    const history = [...messages, userMessage]
    setMessages(history)
    setInput('')
    setSending(true)

    // La ubicación se pide una vez; sin ubicación el asistente responde igual pero no busca lugares
    if (!coordsRef.current) {
      try {
        coordsRef.current = await getPosition()
      } catch {
        coordsRef.current = null
      }
    }

    try {
      const sent = history
        .filter((m) => !m.local)
        .slice(-MAX_SENT_MESSAGES)
        .map(({ role, text }) => ({ role, text }))
      const response = await api.post('/assistant/chat', {
        messages: sent,
        lat: coordsRef.current?.lat,
        lng: coordsRef.current?.lng,
      })
      setMessages((prev) => [
        ...prev,
        {
          id: newId(),
          role: 'assistant',
          text: response.reply,
          options: response.options,
          aiAvailable: response.aiAvailable,
          // El mensaje de respaldo no se manda como historial a la IA
          local: !response.aiAvailable,
        },
      ])
    } catch (err) {
      setMessages((prev) => [...prev, { id: newId(), role: 'assistant', text: err.message, error: true, local: true }])
    } finally {
      setSending(false)
    }
  }

  function updateMessage(id, changes) {
    setMessages((prev) => prev.map((m) => (m.id === id ? { ...m, ...changes } : m)))
  }

  async function handleChoose(messageId, option) {
    updateMessage(messageId, { choosingId: option.placeId, chooseError: null })
    try {
      await api.post('/proposals', {
        placeId: option.placeId,
        placeName: option.placeName,
        placeAddress: option.placeAddress,
        category: option.category,
      })
      updateMessage(messageId, { choosingId: null, chosenId: option.placeId })
    } catch (err) {
      updateMessage(messageId, { choosingId: null, chooseError: err.message })
    }
  }

  function handleReset() {
    setMessages([GREETING])
  }

  const onlyGreeting = messages.length === 1

  return (
    <section className="flex min-h-[calc(100dvh-10rem)] flex-col">
      <header className="flex items-start justify-between gap-3">
        <div>
          <h2 className="font-display text-3xl font-bold">Asistente</h2>
          <p className="mt-1 text-sm text-cocoa-700">Contame el plan y te busco lugares reales.</p>
        </div>
        {!onlyGreeting && (
          <button
            type="button"
            onClick={handleReset}
            disabled={sending}
            className="shrink-0 rounded-full px-3 py-1.5 text-sm font-medium text-cocoa-700 hover:bg-blush-100"
          >
            Nueva charla
          </button>
        )}
      </header>

      <ol className="mt-5 flex-1 space-y-4" aria-live="polite">
        {messages.map((message) => (
          <li key={message.id}>
            <Bubble message={message} />
            {message.options?.length > 0 && (
              <ul className="mt-3 space-y-3">
                {message.options.map((option) => (
                  <li key={option.placeId}>
                    <OptionCard
                      option={option}
                      choosing={message.choosingId === option.placeId}
                      chosen={message.chosenId === option.placeId}
                      disabled={Boolean(message.choosingId || message.chosenId)}
                      onChoose={() => handleChoose(message.id, option)}
                    />
                  </li>
                ))}
              </ul>
            )}
            {message.chooseError && <p className="mt-2 text-sm text-coral-600">{message.chooseError}</p>}
            {message.aiAvailable === false && (
              <Link
                to="/proposal"
                className="mt-2 inline-block rounded-full bg-coral-500 px-4 py-2 text-sm font-semibold text-white"
              >
                Ir a pedir cita
              </Link>
            )}
          </li>
        ))}
        {sending && (
          <li>
            <div className="inline-flex gap-1 rounded-3xl rounded-bl-md bg-white px-4 py-3 ring-1 ring-blush-200/70">
              <span className="sr-only">Escribiendo…</span>
              {[0, 150, 300].map((delay) => (
                <span
                  key={delay}
                  className="size-2 animate-bounce rounded-full bg-coral-400"
                  style={{ animationDelay: `${delay}ms` }}
                  aria-hidden="true"
                />
              ))}
            </div>
          </li>
        )}
      </ol>

      {onlyGreeting && (
        <div className="mt-4 flex flex-wrap gap-2">
          {SUGGESTIONS.map((suggestion) => (
            <button
              key={suggestion}
              type="button"
              onClick={() => send(suggestion)}
              className="rounded-full bg-white px-3.5 py-2 text-sm text-cocoa-700 ring-1 ring-blush-200 hover:bg-blush-100"
            >
              {suggestion}
            </button>
          ))}
        </div>
      )}

      <div ref={bottomRef} />

      <form
        onSubmit={(e) => {
          e.preventDefault()
          send(input)
        }}
        className="sticky bottom-[calc(4.5rem+env(safe-area-inset-bottom))] mt-4 flex gap-2 bg-cream/95 py-2 backdrop-blur"
      >
        <label htmlFor="chat-input" className="sr-only">
          Mensaje
        </label>
        <input
          id="chat-input"
          value={input}
          onChange={(e) => setInput(e.target.value)}
          maxLength={500}
          autoComplete="off"
          placeholder="Escribí qué tienen ganas…"
          className="min-w-0 flex-1 rounded-full border border-blush-200 bg-white px-4 py-3 text-base outline-none focus:border-coral-400 focus:ring-4 focus:ring-coral-400/15"
        />
        <button
          type="submit"
          disabled={sending || !input.trim()}
          aria-label="Enviar"
          className="flex size-12 shrink-0 items-center justify-center rounded-full bg-coral-500 text-lg text-white shadow-md shadow-coral-500/25 disabled:bg-coral-400/50 disabled:shadow-none"
        >
          ➤
        </button>
      </form>
    </section>
  )
}

// Burbuja de chat; el texto de la IA se muestra como texto plano (sin HTML)
function Bubble({ message }) {
  const fromUser = message.role === 'user'
  const style = fromUser
    ? 'ml-auto rounded-br-md bg-coral-500 text-white'
    : message.error
      ? 'rounded-bl-md bg-coral-400/10 text-coral-600 ring-1 ring-coral-400/40'
      : 'rounded-bl-md bg-white text-cocoa-900 ring-1 ring-blush-200/70'

  return (
    <div className={`w-fit max-w-[85%] rounded-3xl px-4 py-2.5 text-[15px] whitespace-pre-line ${style}`}>
      {message.text}
    </div>
  )
}
