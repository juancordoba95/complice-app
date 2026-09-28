export const CATEGORY_LABELS = {
  FOOD: 'Comida',
  OUTDOOR: 'Aire libre',
  CULTURE: 'Cultura',
  BUDGET: 'Presupuesto',
}

export const CATEGORY_ICONS = {
  FOOD: '🍝',
  OUTDOOR: '🌳',
  CULTURE: '🎭',
  BUDGET: '💸',
}

// El backend manda LocalDateTime sin zona horaria (hora del servidor); se interpreta como hora local
function parseLocalDateTime(value) {
  return new Date(value.slice(0, 23))
}

export function formatDateTime(value) {
  return parseLocalDateTime(value).toLocaleString('es-AR', {
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
  })
}

// 850 -> "850 m", 3240 -> "3,2 km"
export function formatDistance(meters) {
  if (meters == null) return ''
  if (meters < 1000) return `${Math.round(meters / 10) * 10} m`
  return `${(meters / 1000).toLocaleString('es-AR', { maximumFractionDigits: 1 })} km`
}

export function formatDate(value) {
  return parseLocalDateTime(value).toLocaleDateString('es-AR', {
    weekday: 'short',
    day: 'numeric',
    month: 'long',
    year: 'numeric',
  })
}
