/**
 * Resuelve la URL del WebSocket del backend.
 *
 */
export function resolveWebSocketUrl() {
  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'

  const override = new URLSearchParams(window.location.search).get('server')
  if (override) {
    return `${protocol}//${override}/ws`
  }

  const port = import.meta.env.DEV
    ? import.meta.env.VITE_BACKEND_PORT || '8090'
    : window.location.port

  const host = port ? `${window.location.hostname}:${port}` : window.location.hostname
  return `${protocol}//${host}/ws`
}

/** Identificador local para poder confirmar los mensajes que envía el usuario */
export function newClientId() {
  return crypto.randomUUID ? crypto.randomUUID() : `c-${Date.now()}-${Math.random()}`
}
