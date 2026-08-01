import { useState } from 'react'

/**
 * Pantalla inicial: pide el nombre con el que el usuario aparecerá en la sala
 */
export default function NameGate({ onSubmit }) {
  const [name, setName] = useState('')

  function handleSubmit(event) {
    event.preventDefault()
    const clean = name.trim()
    if (clean) onSubmit(clean)
  }

  return (
    <div className="gate">
      <form className="gate__card" onSubmit={handleSubmit}>
        <div className="gate__logo" aria-hidden="true">
          <svg viewBox="0 0 100 100" width="44" height="44">
            <path
              d="M50 22c-16 0-29 11-29 25 0 8 4 15 11 20l-3 11 12-6c3 1 6 1 9 1 16 0 29-11 29-26S66 22 50 22z"
              fill="currentColor"
            />
          </svg>
        </div>

        <h1 className="gate__title">Chat en tiempo real</h1>
        <p className="gate__subtitle">
          Sockets TCP con WebSocket implementado a mano. Escribe tu nombre para entrar a la sala.
        </p>

        <input
          className="gate__input"
          type="text"
          value={name}
          onChange={(event) => setName(event.target.value)}
          placeholder="Tu nombre"
          maxLength={24}
          autoFocus
          autoComplete="off"
          aria-label="Tu nombre"
        />

        <button className="gate__button" type="submit" disabled={!name.trim()}>
          Entrar a la sala
        </button>
      </form>
    </div>
  )
}
