import { colorForAuthor, initials } from '../lib/format.js'
import { PeopleIcon } from './Icons.jsx'

/**
 * Panel lateral con los conectados
 */
export default function Sidebar({ users, me }) {
  return (
    <aside className="sidebar">
      <header className="sidebar__header">
        <div className="avatar avatar--me" style={{ background: colorForAuthor(me || '?') }}>
          {initials(me || '?')}
        </div>
        <div className="sidebar__identity">
          <strong>{me}</strong>
          <span>tú</span>
        </div>
      </header>

      <div className="sidebar__section">
        <PeopleIcon />
        <span>En línea — {users.length}</span>
      </div>

      <ul className="people">
        {users.map((user) => (
          <li key={user} className={`people__item ${user === me ? 'people__item--me' : ''}`}>
            <div className="avatar" style={{ background: colorForAuthor(user) }}>
              {initials(user)}
            </div>
            <div className="people__info">
              <span className="people__name">{user}</span>
              <span className="people__status">
                <i className="dot dot--online" /> conectado
              </span>
            </div>
          </li>
        ))}
      </ul>

      <footer className="sidebar__footer">
        Servidor Java · <code>ServerSocket</code> + hilos virtuales
      </footer>
    </aside>
  )
}
