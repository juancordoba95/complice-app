const GEOLOCATION_ERRORS = {
  1: 'Necesitamos permiso para usar tu ubicación. Habilitalo en el navegador y probá de nuevo.',
  2: 'No pudimos obtener tu ubicación. Revisá que el GPS esté activado.',
  3: 'La ubicación tardó demasiado. Probá de nuevo.',
}

// Ubicación del navegador como { lat, lng }; solo funciona con HTTPS o en localhost
export function getPosition() {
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
