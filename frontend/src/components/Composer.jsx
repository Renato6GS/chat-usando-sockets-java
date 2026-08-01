import { useRef, useState } from 'react'
import { EmojiIcon, SendIcon } from './Icons.jsx'

const MAX_LENGTH = 2000

/**
 * Campo de escritura. El textarea crece con el contenido hasta un tope y
 * Enter envía (Shift+Enter hace salto de línea, como en escritorio)
 */
export default function Composer({ onSend, onTyping, disabled }) {
  const [text, setText] = useState('')
  const textareaRef = useRef(null)

  function resize() {
    const el = textareaRef.current
    if (!el) return
    el.style.height = 'auto'
    el.style.height = `${Math.min(el.scrollHeight, 120)}px`
  }

  function handleChange(event) {
    setText(event.target.value)
    onTyping(event.target.value.length > 0)
    requestAnimationFrame(resize)
  }

  function submit() {
    const clean = text.trim()
    if (!clean || disabled) return

    onSend(clean)
    setText('')
    requestAnimationFrame(() => {
      resize()
      textareaRef.current?.focus()
    })
  }

  function handleKeyDown(event) {
    if (event.key === 'Enter' && !event.shiftKey) {
      event.preventDefault()
      submit()
    }
  }

  return (
    <form
      className="composer"
      onSubmit={(event) => {
        event.preventDefault()
        submit()
      }}
    >
      <button type="button" className="composer__icon" tabIndex={-1} aria-label="Emoji">
        <EmojiIcon />
      </button>

      <div className="composer__field">
        <textarea
          ref={textareaRef}
          className="composer__input"
          value={text}
          onChange={handleChange}
          onKeyDown={handleKeyDown}
          onBlur={() => onTyping(false)}
          placeholder={disabled ? 'Sin conexión…' : 'Escribe un mensaje'}
          rows={1}
          maxLength={MAX_LENGTH}
          aria-label="Escribe un mensaje"
        />
      </div>

      <button
        type="submit"
        className="composer__send"
        disabled={!text.trim() || disabled}
        aria-label="Enviar mensaje"
      >
        <SendIcon />
      </button>
    </form>
  )
}
