export const money = (value, currency = 'BYN') =>
  new Intl.NumberFormat('ru-BY', { style: 'currency', currency, maximumFractionDigits: 2 }).format(Number(value || 0))

export const compactMoney = (value, currency = 'BYN') =>
  new Intl.NumberFormat('ru-BY', { style: 'currency', currency, notation: 'compact', maximumFractionDigits: 1 }).format(Number(value || 0))

export const axisMoney = (value) => {
  const numeric = Number(value || 0)
  const absolute = Math.abs(numeric)
  const format = (number) => new Intl.NumberFormat('ru-BY', { maximumFractionDigits: 1 }).format(number)
  if (absolute >= 1_000_000) return `${format(numeric / 1_000_000)} млн`
  if (absolute >= 1_000) return `${format(numeric / 1_000)} тыс.`
  return format(numeric)
}

export const date = (value, options = {}) =>
  new Intl.DateTimeFormat('ru-BY', { day: 'numeric', month: 'short', ...options }).format(new Date(value))

export const dateTime = (value) =>
  new Intl.DateTimeFormat('ru-BY', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' }).format(new Date(value))

export const todayIso = () => {
  const now = new Date()
  now.setMinutes(now.getMinutes() - now.getTimezoneOffset())
  return now.toISOString().slice(0, 16)
}

export const accountType = {
  BANK: 'Банковский счёт',
  CARD: 'Карта',
  CASH: 'Наличные',
  SAVINGS: 'Накопительный',
}

export const permissionName = { OWNER: 'Владелец', EDITOR: 'Редактор', VIEWER: 'Наблюдатель' }

