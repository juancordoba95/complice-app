import { api } from '../api/client.js'

export function fetchCurrentUser() {
  return api.get('/users/me')
}

// Pantalla de inicio según el estado de la pareja: sin pareja o con invite pendiente va a /couple
export function homePathFor(currentUser) {
  return currentUser.coupleStatus === 'ACTIVE' ? '/proposal' : '/couple'
}
