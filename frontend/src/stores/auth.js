import { reactive } from 'vue'

const TOKEN_KEY = 'yardos.token'
const USER_KEY = 'yardos.user'
const EXPIRY_KEY = 'yardos.expiresAt'

function readUser() {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY) || 'null')
  } catch {
    return null
  }
}

export const authState = reactive({
  token: localStorage.getItem(TOKEN_KEY) || '',
  user: readUser(),
  expiresAt: Number(localStorage.getItem(EXPIRY_KEY) || 0)
})

export function getToken() {
  if (!authState.token) return ''
  if (authState.expiresAt && Date.now() > authState.expiresAt) {
    clearSession()
    return ''
  }
  return authState.token
}

export function isAuthenticated() {
  return Boolean(getToken())
}

export function saveSession(loginResponse) {
  const expiresAt = Date.now() + Number(loginResponse.expiresIn || 0) * 1000
  authState.token = loginResponse.token
  authState.user = loginResponse.user
  authState.expiresAt = expiresAt
  localStorage.setItem(TOKEN_KEY, authState.token)
  localStorage.setItem(USER_KEY, JSON.stringify(authState.user))
  localStorage.setItem(EXPIRY_KEY, String(expiresAt))
}

export function clearSession() {
  authState.token = ''
  authState.user = null
  authState.expiresAt = 0
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
  localStorage.removeItem(EXPIRY_KEY)
  sessionStorage.removeItem(TOKEN_KEY)
  sessionStorage.removeItem(USER_KEY)
  sessionStorage.removeItem(EXPIRY_KEY)
}

// A sign-out in another tab must clear this tab too. Only removals sync; a
// login in another tab never restores a session that was signed out here.
if (typeof window !== 'undefined') {
  window.addEventListener('storage', (event) => {
    if (event.key === TOKEN_KEY && !event.newValue) {
      clearSession()
    }
  })
}

export function initials(user = authState.user) {
  if (!user) return 'OP'
  const name = user.displayName || user.username || 'Operator'
  return name.split(/\s+/).map((part) => part[0]).join('').slice(0, 2).toUpperCase()
}
