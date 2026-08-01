import { useEffect, useState } from 'react'
import Composer from './components/Composer.jsx'
import MessageList from './components/MessageList.jsx'
import NameGate from './components/NameGate.jsx'
import Sidebar from './components/Sidebar.jsx'
import { useChat } from './useChat.js'
import { colorForAuthor, initials } from './lib/format.js'

const STORAGE_KEY = 'chat-sockets:username'
const ROOM_NAME = 'Sala general'

export default function App() {
  // El nombre se recuerda para que recargar la página
  const [username, setUsername] = useState(() => localStorage.getItem(STORAGE_KEY))
  const { status, items, users, typingUsers, assignedName, sendMessage, setTyping } = useChat(username)

  useEffect(() => {
    if (username) localStorage.setItem(STORAGE_KEY, username)
  }, [username])

  if (!username) {
    return <NameGate onSubmit={setUsername} />
  }

  const me = assignedName ?? username

  function leave() {
    localStorage.removeItem(STORAGE_KEY)
    setUsername(null)
  }

  return (
    <div className="app">
      <div className="app__frame">
        <Sidebar users={users} me={me} />

        <main className="chat">
          <ChatHeader
            status={status}
            users={users}
            typingUsers={typingUsers}
            me={me}
            onLeave={leave}
          />

          <MessageList items={items} typingUsers={typingUsers} />

          {status !== 'online' && <ConnectionBanner status={status} />}

          <Composer onSend={sendMessage} onTyping={setTyping} disabled={status !== 'online'} />
        </main>
      </div>
    </div>
  )
}

function ChatHeader({ status, users, typingUsers, me, onLeave }) {
  const others = typingUsers.filter((user) => user !== me)

  const subtitle =
    others.length > 0
      ? `${others[0]} está escribiendo…`
      : users.length > 0
        ? users.join(', ')
        : 'sin participantes'

  return (
    <header className="chat__header">
      <div className="avatar avatar--room" aria-hidden="true">
        {initials(ROOM_NAME)}
      </div>

      <div className="chat__title">
        <strong>{ROOM_NAME}</strong>
        <span className={others.length > 0 ? 'chat__subtitle chat__subtitle--typing' : 'chat__subtitle'}>
          {subtitle}
        </span>
      </div>

      <div className="chat__actions">
        <span className={`status status--${status}`}>
          <i className="dot" />
          <span>{statusLabel(status)}</span>
        </span>
        <button type="button" className="chat__leave" onClick={onLeave}>
          Salir
        </button>
        <div className="avatar avatar--small" style={{ background: colorForAuthor(me) }} title={me}>
          {initials(me)}
        </div>
      </div>
    </header>
  )
}

function ConnectionBanner({ status }) {
  return (
    <div className={`banner banner--${status}`}>
      {status === 'connecting' ? 'Conectando con el servidor…' : 'Sin conexión. Reintentando…'}
    </div>
  )
}

function statusLabel(status) {
  switch (status) {
    case 'online':
      return 'en línea'
    case 'connecting':
      return 'conectando'
    default:
      return 'desconectado'
  }
}
