/** Iconos en SVG inline: sin dependencias ni peticiones extra. */

export function SendIcon(props) {
  return (
    <svg viewBox="0 0 24 24" width="24" height="24" fill="currentColor" aria-hidden="true" {...props}>
      <path d="M1.101 21.757 23.8 12.028 1.101 2.3l.011 7.912 13.623 1.816-13.623 1.817-.011 7.912z" />
    </svg>
  )
}

export function EmojiIcon(props) {
  return (
    <svg viewBox="0 0 24 24" width="24" height="24" fill="currentColor" aria-hidden="true" {...props}>
      <path d="M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20zm0 18a8 8 0 1 1 0-16 8 8 0 0 1 0 16zm-3.5-9a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3zm7 0a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3zM12 17.5c2.03 0 3.8-1.11 4.75-2.75H7.25A5.49 5.49 0 0 0 12 17.5z" />
    </svg>
  )
}

export function CheckIcon({ read = false, ...props }) {
  return (
    <svg
      viewBox="0 0 16 11"
      width="16"
      height="11"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.6"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      {...props}
    >
      <path d="M1.5 5.9 4.4 8.8 10 2.2" />
      {read && <path d="M6.2 8.8 11.8 2.2" />}
    </svg>
  )
}

export function ClockIcon(props) {
  return (
    <svg
      viewBox="0 0 16 16"
      width="14"
      height="14"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.4"
      aria-hidden="true"
      {...props}
    >
      <circle cx="8" cy="8" r="6" />
      <path d="M8 4.6V8l2.4 1.6" strokeLinecap="round" />
    </svg>
  )
}

export function PeopleIcon(props) {
  return (
    <svg viewBox="0 0 24 24" width="20" height="20" fill="currentColor" aria-hidden="true" {...props}>
      <path d="M16 11a3 3 0 1 0 0-6 3 3 0 0 0 0 6zm-8 0a3 3 0 1 0 0-6 3 3 0 0 0 0 6zm0 2c-2.7 0-8 1.3-8 4v2h9v-2c0-1.1.5-2.1 1.3-2.9-.7-.1-1.6-.1-2.3-.1zm8 0c-.3 0-.7 0-1.1.1A4.9 4.9 0 0 1 17 17v2h7v-2c0-2.7-5.3-4-8-4z" />
    </svg>
  )
}
