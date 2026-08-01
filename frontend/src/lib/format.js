const timeFormatter = new Intl.DateTimeFormat('es', { hour: '2-digit', minute: '2-digit' })
const dayFormatter = new Intl.DateTimeFormat('es', { day: 'numeric', month: 'long', year: 'numeric' })

/** Hora corta que va dentro de la burbuja (18:42) */
export function formatTime(timestamp) {
  return timeFormatter.format(new Date(timestamp))
}

/** Etiqueta del separador de día: HOY, AYER o la fecha completa */
export function formatDay(timestamp) {
  const date = new Date(timestamp)
  const today = new Date()
  const yesterday = new Date()
  yesterday.setDate(today.getDate() - 1)

  if (isSameDay(date, today)) return 'HOY'
  if (isSameDay(date, yesterday)) return 'AYER'
  return dayFormatter.format(date).toUpperCase()
}

export function isSameDay(a, b) {
  return (
    a.getFullYear() === b.getFullYear() &&
    a.getMonth() === b.getMonth() &&
    a.getDate() === b.getDate()
  )
}

/** Iniciales para el avatar (máximo dos letras) */
export function initials(name) {
  const parts = name.trim().split(/\s+/).slice(0, 2)
  return parts.map((part) => part[0]?.toUpperCase() ?? '').join('') || '?'
}

const AUTHOR_COLORS = [
  '#e17076', '#7bc862', '#65aadd', '#a695e7', '#ee7aae',
  '#faa774', '#6ec9cb', '#d3907e', '#5eb5a6', '#b98ad4',
]

/** Color estable por autor, como los nombres de colores en los grupos */
export function colorForAuthor(name) {
  let hash = 0
  for (let i = 0; i < name.length; i++) {
    hash = (hash * 31 + name.charCodeAt(i)) | 0
  }
  return AUTHOR_COLORS[Math.abs(hash) % AUTHOR_COLORS.length]
}
