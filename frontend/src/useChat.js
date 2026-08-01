import { useCallback, useEffect, useRef, useState } from 'react'
import { newClientId, resolveWebSocketUrl } from './lib/connection.js'

const HEARTBEAT_MS = 25_000
const TYPING_TIMEOUT_MS = 2_500
const RECONNECT_BASE_MS = 800
const RECONNECT_MAX_MS = 8_000

/**
 * Toda la conversación con el backend en un custom hook.
 *
 * Se encarga de conectar, reconectar con backoff, mantener el historial en
 * memoria y confirmar los mensajes propios (un check al enviar, dos cuando el
 * servidor lo devuelve difundido).
 *
 * @param {string|null} username nombre elegido; si es null no se conecta todavía
 */
export function useChat(username) {
  const [status, setStatus] = useState('idle') // idle | connecting | online | offline
  const [items, setItems] = useState([]) // mensajes y avisos del sistema, en orden
  const [users, setUsers] = useState([])
  const [typingUsers, setTypingUsers] = useState([])
  const [assignedName, setAssignedName] = useState(null)

  const socketRef = useRef(null)
  const reconnectRef = useRef({ attempts: 0, timer: null })
  const heartbeatRef = useRef(null)
  const typingTimersRef = useRef(new Map())
  const typingSentRef = useRef(false)
  const typingStopRef = useRef(null)
  // El nombre vive en una ref además del estado para que `connect` no cambie de
  // identidad en cada render y dispare reconexiones en cadena.
  const usernameRef = useRef(username)
  // Nombre definitivo que asignó el servidor: puede llevar sufijo si el elegido
  // ya estaba ocupado, y es el que decide qué burbujas salen a la derecha.
  const myNameRef = useRef(username)
  const closedByUsRef = useRef(false)

  usernameRef.current = username

  /** Envía un objeto como JSON si el socket está abierto */
  const send = useCallback((payload) => {
    const socket = socketRef.current
    if (socket?.readyState === WebSocket.OPEN) {
      socket.send(JSON.stringify(payload))
      return true
    }
    return false
  }, [])

  const markTyping = useCallback((name, active) => {
    const timers = typingTimersRef.current
    clearTimeout(timers.get(name))

    if (!active) {
      timers.delete(name)
      setTypingUsers((current) => current.filter((item) => item !== name))
      return
    }

    setTypingUsers((current) => (current.includes(name) ? current : [...current, name]))
    // Red de seguridad: si el "dejé de escribir" se pierde, el indicador se apaga solo.
    timers.set(
      name,
      setTimeout(() => {
        timers.delete(name)
        setTypingUsers((current) => current.filter((item) => item !== name))
      }, TYPING_TIMEOUT_MS),
    )
  }, [])

  const handleEvent = useCallback(
    (event) => {
      switch (event.type) {
        case 'welcome':
          myNameRef.current = event.username
          setAssignedName(event.username)
          break

        case 'history':
          // Al (re)conectar, el servidor manda el historial. Se conservan los
          // mensajes propios que aún no ha confirmado para no perderlos.
          setItems((current) => {
            const known = new Set(event.messages.map((message) => message.id))
            const pending = current.filter((item) => item.kind === 'chat' && item.status === 'sent')
            const restored = event.messages.map((message) => toChatItem(message, myNameRef.current))
            return [...restored, ...pending.filter((item) => !known.has(item.id))]
          })
          break

        case 'chat':
          setItems((current) => appendChat(current, event.message, myNameRef.current))
          markTyping(event.message.author, false)
          break

        case 'system':
          setItems((current) => [
            ...current,
            { kind: 'system', id: `sys-${event.at}-${current.length}`, text: event.text, sentAt: event.at },
          ])
          break

        case 'presence':
          setUsers(event.users)
          break

        case 'typing':
          markTyping(event.username, event.active)
          break

        case 'error':
          console.warn('[chat] error del servidor:', event.reason)
          break

        default:
          console.warn('[chat] evento desconocido:', event)
      }
    },
    [markTyping],
  )

  /** Abre la conexión y programa la reconexión si se cae */
  const connect = useCallback(() => {
    if (!usernameRef.current) return

    setStatus('connecting')
    const socket = new WebSocket(resolveWebSocketUrl())
    socketRef.current = socket

    socket.onopen = () => {
      reconnectRef.current.attempts = 0
      setStatus('online')
      send({ type: 'join', username: usernameRef.current })
      heartbeatRef.current = setInterval(() => send({ type: 'heartbeat' }), HEARTBEAT_MS)
    }

    socket.onmessage = (raw) => {
      try {
        handleEvent(JSON.parse(raw.data))
      } catch (error) {
        console.error('[chat] no se pudo procesar el mensaje:', error)
      }
    }

    socket.onclose = () => {
      // Un socket que ya fue reemplazado (por ejemplo, el doble montaje de
      // StrictMode en desarrollo) no debe programar reconexiones.
      if (socketRef.current !== socket) return

      clearInterval(heartbeatRef.current)
      setStatus('offline')
      setTypingUsers([])
      if (closedByUsRef.current) return

      // Backoff exponencial con techo: no martillear al servidor si está caído.
      const attempts = ++reconnectRef.current.attempts
      const delay = Math.min(RECONNECT_BASE_MS * 2 ** (attempts - 1), RECONNECT_MAX_MS)
      reconnectRef.current.timer = setTimeout(connect, delay)
    }

    socket.onerror = () => socket.close()
  }, [handleEvent, send])

  useEffect(() => {
    if (!username) return undefined

    closedByUsRef.current = false
    connect()

    return () => {
      closedByUsRef.current = true
      clearTimeout(reconnectRef.current.timer)
      clearInterval(heartbeatRef.current)
      typingTimersRef.current.forEach(clearTimeout)
      typingTimersRef.current.clear()
      socketRef.current?.close()
    }
  }, [username, connect])

  /** Avisa al resto de que estamos escribiendo */
  const setTyping = useCallback(
    (active) => {
      clearTimeout(typingStopRef.current)

      if (active) {
        // Solo se manda el aviso en el flanco, una vez por ráfaga de tecleo.
        if (!typingSentRef.current) {
          typingSentRef.current = true
          send({ type: 'typing', active: true })
        }
        typingStopRef.current = setTimeout(() => setTyping(false), TYPING_TIMEOUT_MS)
        return
      }

      if (typingSentRef.current) {
        typingSentRef.current = false
        send({ type: 'typing', active: false })
      }
    },
    [send],
  )

  /** Envía un mensaje, mostrándolo de inmediato con un solo check */
  const sendMessage = useCallback(
    (text) => {
      const trimmed = text.trim()
      if (!trimmed) return

      const clientId = newClientId()
      setItems((current) => [
        ...current,
        {
          kind: 'chat',
          id: clientId,
          clientId,
          author: myNameRef.current,
          text: trimmed,
          sentAt: Date.now(),
          mine: true,
          status: 'sent',
        },
      ])

      send({ type: 'say', clientId, text: trimmed })
      setTyping(false)
    },
    [send, setTyping],
  )

  return { status, items, users, typingUsers, assignedName, sendMessage, setTyping }
}

function toChatItem(message, myName) {
  return {
    kind: 'chat',
    id: message.id,
    clientId: message.clientId,
    author: message.author,
    text: message.text,
    sentAt: message.sentAt,
    mine: message.author === myName,
    status: 'delivered',
  }
}

/**
 * Añade un mensaje difundido por el servidor.
 *
 * Si es el eco de uno propio, sustituye la versión optimista en su sitio en vez
 * de duplicarla: así el mensaje no salta de posición al confirmarse.
 */
function appendChat(current, message, myName) {
  const item = toChatItem(message, myName)

  if (message.clientId) {
    const index = current.findIndex((existing) => existing.clientId === message.clientId)
    if (index >= 0) {
      const copy = [...current]
      copy[index] = { ...item, mine: current[index].mine }
      return copy
    }
  }

  if (current.some((existing) => existing.id === message.id)) {
    return current
  }
  return [...current, item]
}
