// Catálogo de gustos: tiene que coincidir con el enum Taste del backend (keys, categoría y presupuesto mínimo)
export const TASTES = [
  { key: 'CAFE', category: 'FOOD', label: 'Café', icon: '☕', minBudget: 'LOW' },
  { key: 'ICE_CREAM', category: 'FOOD', label: 'Heladería', icon: '🍦', minBudget: 'LOW' },
  { key: 'DESSERT', category: 'FOOD', label: 'Dulces', icon: '🧁', minBudget: 'LOW' },
  { key: 'BURGER', category: 'FOOD', label: 'Hamburguesas', icon: '🍔', minBudget: 'LOW' },
  { key: 'PIZZA', category: 'FOOD', label: 'Pizza', icon: '🍕', minBudget: 'LOW' },
  { key: 'GRILL', category: 'FOOD', label: 'Parrilla', icon: '🥩', minBudget: 'MEDIUM' },
  { key: 'ITALIAN', category: 'FOOD', label: 'Italiana', icon: '🍝', minBudget: 'MEDIUM' },
  { key: 'MEXICAN', category: 'FOOD', label: 'Mexicana', icon: '🌮', minBudget: 'MEDIUM' },
  { key: 'BAR', category: 'FOOD', label: 'Bar', icon: '🍸', minBudget: 'MEDIUM' },
  { key: 'BREWERY', category: 'FOOD', label: 'Cervecería', icon: '🍺', minBudget: 'MEDIUM' },
  { key: 'SUSHI', category: 'FOOD', label: 'Sushi', icon: '🍣', minBudget: 'HIGH' },

  { key: 'PARK', category: 'OUTDOOR', label: 'Parques y plazas', icon: '🌳', minBudget: 'LOW' },
  { key: 'GARDEN', category: 'OUTDOOR', label: 'Jardines', icon: '🌷', minBudget: 'LOW' },
  { key: 'NATURE_RESERVE', category: 'OUTDOOR', label: 'Reserva natural', icon: '🦆', minBudget: 'LOW' },
  { key: 'VIEWPOINT', category: 'OUTDOOR', label: 'Miradores', icon: '🌅', minBudget: 'LOW' },
  { key: 'BEACH', category: 'OUTDOOR', label: 'Playa', icon: '🏖️', minBudget: 'LOW' },
  { key: 'PICNIC', category: 'OUTDOOR', label: 'Picnic', icon: '🧺', minBudget: 'LOW' },
  { key: 'ZOO', category: 'OUTDOOR', label: 'Zoológico', icon: '🦒', minBudget: 'HIGH' },
  { key: 'THEME_PARK', category: 'OUTDOOR', label: 'Parque de diversiones', icon: '🎢', minBudget: 'HIGH' },

  { key: 'MUSEUM', category: 'CULTURE', label: 'Museos', icon: '🏛️', minBudget: 'LOW' },
  { key: 'GALLERY', category: 'CULTURE', label: 'Galerías de arte', icon: '🖼️', minBudget: 'LOW' },
  { key: 'ARTS_CENTRE', category: 'CULTURE', label: 'Centros culturales', icon: '🎨', minBudget: 'LOW' },
  { key: 'SIGHTS', category: 'CULTURE', label: 'Lugares históricos', icon: '🏰', minBudget: 'LOW' },
  { key: 'CINEMA', category: 'CULTURE', label: 'Cine', icon: '🎬', minBudget: 'MEDIUM' },
  { key: 'PLANETARIUM', category: 'CULTURE', label: 'Planetario', icon: '🔭', minBudget: 'MEDIUM' },
  { key: 'THEATRE', category: 'CULTURE', label: 'Teatro', icon: '🎭', minBudget: 'HIGH' },
  { key: 'AQUARIUM', category: 'CULTURE', label: 'Acuario', icon: '🐠', minBudget: 'HIGH' },
]

export const TASTE_CATEGORIES = [
  { key: 'FOOD', label: 'Comida', icon: '🍽️' },
  { key: 'OUTDOOR', label: 'Aire libre', icon: '🌿' },
  { key: 'CULTURE', label: 'Cultura', icon: '🎭' },
]

export const TASTES_BY_KEY = Object.fromEntries(TASTES.map((taste) => [taste.key, taste]))

const BUDGET_ORDER = ['LOW', 'MEDIUM', 'HIGH']

export function tastesOf(category) {
  return TASTES.filter((taste) => taste.category === category)
}

export function fitsBudget(taste, budget) {
  return BUDGET_ORDER.indexOf(taste.minBudget) <= BUDGET_ORDER.indexOf(budget)
}
