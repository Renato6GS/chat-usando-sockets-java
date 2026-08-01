import { useEffect, useRef } from 'react'
import { CheckIcon, ClockIcon } from './Icons.jsx'
import { colorForAuthor, formatDay, formatTime, isSameDay } from '../lib/format.js'

/**
 * El hilo de la conversación: burbujas, avisos del sistema y separadores de día.
 */
export default function MessageList({ items, typingUsers }) {
  const bottomRef = useRef(null)
  const containerRef = useRef(null)
  const stickToBottomRef = useRef(true)

  // Solo se auto-desplaza si el usuario ya estaba abajo
  function handleScroll() {
    const el = containerRef.current
    if (!el) return
    const distanceFromBottom = el.scrollHeight - el.scrollTop - el.clientHeight
    stickToBottomRef.current = distanceFromBottom < 120
  }

  useEffect(() => {
    if (stickToBottomRef.current) {
      bottomRef.current?.scrollIntoView({ block: 'end' })
    }
  }, [items, typingUsers])

  return (
    <div className="thread" ref={containerRef} onScroll={handleScroll} role="log" aria-live="polite">
      <div className="thread__inner">
        <div className="notice">
          Los mensajes viajan por un socket TCP directo entre tus dispositivos y el servidor.
        </div>

        {items.map((item, index) => (
          <Row key={item.id} item={item} previous={items[index - 1]} />
        ))}

        {typingUsers.length > 0 && <TypingBubble users={typingUsers} />}

        <div ref={bottomRef} />
      </div>
    </div>
  )
}

function Row({ item, previous }) {
  const showDay = !previous || !isSameDay(new Date(previous.sentAt), new Date(item.sentAt))

  return (
    <>
      {showDay && <div className="day-divider"><span>{formatDay(item.sentAt)}</span></div>}
      {item.kind === 'system' ? <SystemNote item={item} /> : <Bubble item={item} previous={previous} />}
    </>
  )
}

function SystemNote({ item }) {
  return <div className="system-note"><span>{item.text}</span></div>
}

function Bubble({ item, previous }) {
  // Mensajes seguidos del mismo autor se agrupan
  const grouped =
    previous?.kind === 'chat' &&
    previous.author === item.author &&
    item.sentAt - previous.sentAt < 60_000

  const side = item.mine ? 'out' : 'in'
  const classes = ['bubble', `bubble--${side}`, grouped ? 'bubble--grouped' : ''].join(' ')

  return (
    <div className={`bubble-row bubble-row--${side}`}>
      <div className={classes}>
        {!grouped && !item.mine && (
          <div className="bubble__author" style={{ color: colorForAuthor(item.author) }}>
            {item.author}
          </div>
        )}

        <div className="bubble__text">{item.text}</div>

        <div className="bubble__meta">
          <time dateTime={new Date(item.sentAt).toISOString()}>{formatTime(item.sentAt)}</time>
          {item.mine &&
            (item.status === 'delivered' ? (
              <CheckIcon read className="bubble__check bubble__check--read" />
            ) : (
              <ClockIcon className="bubble__check" />
            ))}
        </div>
      </div>
    </div>
  )
}

function TypingBubble({ users }) {
  const label =
    users.length === 1 ? `${users[0]} está escribiendo` : `${users.slice(0, 2).join(' y ')} están escribiendo`

  return (
    <div className="bubble-row bubble-row--in">
      <div className="bubble bubble--in bubble--typing">
        <span className="typing__label">{label}</span>
        <span className="typing__dots" aria-hidden="true">
          <i />
          <i />
          <i />
        </span>
      </div>
    </div>
  )
}
