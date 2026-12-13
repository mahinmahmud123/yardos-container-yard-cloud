import { createI18n } from 'vue-i18n'
import en from './locales/en.json'
import zhCN from './locales/zh-CN.json'
import bn from './locales/bn.json'
import nl from './locales/nl.json'
import de from './locales/de.json'
import fr from './locales/fr.json'
import es from './locales/es.json'
import pt from './locales/pt.json'

export const LOCALE_KEY = 'yardos.locale'
export const NUMBER_DIGITS = 'latn'

const intlOptions = (options = {}) => ({ numberingSystem: NUMBER_DIGITS, ...options })

export const languages = [
  { code: 'en', label: 'English', intl: 'en-GB' },
  { code: 'zh-CN', label: '中文', intl: 'zh-CN' },
  { code: 'bn', label: 'বাংলা', intl: 'bn-BD' },
  { code: 'nl', label: 'Nederlands', intl: 'nl-NL' },
  { code: 'de', label: 'Deutsch', intl: 'de-DE' },
  { code: 'fr', label: 'Français', intl: 'fr-FR' },
  { code: 'es', label: 'Español', intl: 'es-ES' },
  { code: 'pt', label: 'Português', intl: 'pt-BR' }
]

const stored = localStorage.getItem(LOCALE_KEY)
const initial = languages.some((item) => item.code === stored) ? stored : 'en'

export const i18n = createI18n({
  legacy: false,
  locale: initial,
  fallbackLocale: 'en',
  messages: { en, 'zh-CN': zhCN, bn, nl, de, fr, es, pt },
  missingWarn: false,
  fallbackWarn: false
})

function applyDocumentLang(code) {
  document.documentElement.lang = code
}

applyDocumentLang(initial)

export function t(key, params) {
  return params ? i18n.global.t(key, params) : i18n.global.t(key)
}

export function getLocale() {
  return i18n.global.locale.value
}

export function setLocale(code) {
  if (!languages.some((item) => item.code === code)) return
  i18n.global.locale.value = code
  localStorage.setItem(LOCALE_KEY, code)
  applyDocumentLang(code)
  window.dispatchEvent(new CustomEvent('yard:locale', { detail: { locale: code } }))
}

export function intlLocale() {
  return languages.find((item) => item.code === getLocale())?.intl || 'en-GB'
}

export function formatTime(value, options = { hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false }) {
  return new Intl.DateTimeFormat(intlLocale(), intlOptions(options)).format(value instanceof Date ? value : new Date(value))
}

export function formatDate(value, options = { weekday: 'short', day: '2-digit', month: 'short', year: 'numeric' }) {
  return new Intl.DateTimeFormat(intlLocale(), intlOptions(options)).format(value instanceof Date ? value : new Date(value))
}

export function formatNumber(value, options = {}) {
  return new Intl.NumberFormat(intlLocale(), intlOptions(options)).format(value)
}

export function formatCurrency(value, currency = 'CNY') {
  return new Intl.NumberFormat(intlLocale(), intlOptions({ style: 'currency', currency, maximumFractionDigits: 2 })).format(value)
}

export function formatRelativeTime(value, unit = 'minute') {
  const target = value instanceof Date ? value : new Date(value)
  const deltaMs = target.getTime() - Date.now()
  const divisors = { second: 1000, minute: 60000, hour: 3600000, day: 86400000 }
  return new Intl.RelativeTimeFormat(intlLocale(), intlOptions({ numeric: 'auto' }))
    .format(Math.round(deltaMs / (divisors[unit] || divisors.minute)), unit)
}
