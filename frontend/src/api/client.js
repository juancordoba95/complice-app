// Cliente HTTP mínimo: agrega el JWT y maneja el 401 globalmente
const BASE_URL = '/api'
const TOKEN_KEY = 'token'

export function getToken() {
  return localStorage.getItem(TOKEN_KEY)
}

export function setToken(token) {
  localStorage.setItem(TOKEN_KEY, token)
}

export function clearToken() {
  localStorage.removeItem(TOKEN_KEY)
}

// Error con el status HTTP, para que las pantallas puedan distinguir casos (ej: 409)
export class ApiError extends Error {
  constructor(message, status) {
    super(message)
    this.status = status
  }
}

export async function apiFetch(path, { body, headers, ...options } = {}) {
  const token = getToken()

  let response
  try {
    response = await fetch(`${BASE_URL}${path}`, {
      ...options,
      headers: {
        ...(body !== undefined && { 'Content-Type': 'application/json' }),
        ...(token && { Authorization: `Bearer ${token}` }),
        ...headers,
      },
      body: body !== undefined ? JSON.stringify(body) : undefined,
    })
  } catch {
    throw new ApiError('No pudimos conectarnos con el servidor. Revisá tu conexión e intentá de nuevo.', 0)
  }

  // Token inválido o vencido: se limpia la sesión y se vuelve al login.
  // Si no había token (ej: login con credenciales incorrectas) se muestra el mensaje del backend.
  if (response.status === 401 && token) {
    clearToken()
    if (window.location.pathname !== '/login') {
      window.location.assign('/login')
    }
    throw new ApiError('Tu sesión expiró. Volvé a iniciar sesión.', 401)
  }

  const text = await response.text()
  const data = text ? safeJson(text) : null

  if (!response.ok) {
    throw new ApiError(errorMessage(response.status, data), response.status)
  }

  return data
}

// El backend devuelve los errores como texto plano en español; si no hay texto útil, se usa uno genérico
function errorMessage(status, data) {
  if (typeof data === 'string' && data.trim()) return data
  if (data && typeof data.message === 'string' && data.message.trim()) return data.message
  if (status >= 500) return 'Algo salió mal del lado del servidor. Probá de nuevo en un rato.'
  return 'No pudimos completar la acción. Intentá de nuevo.'
}

function safeJson(text) {
  try {
    return JSON.parse(text)
  } catch {
    return text
  }
}

export const api = {
  get: (path, options) => apiFetch(path, { ...options, method: 'GET' }),
  post: (path, body, options) => apiFetch(path, { ...options, method: 'POST', body }),
  del: (path, options) => apiFetch(path, { ...options, method: 'DELETE' }),
}
