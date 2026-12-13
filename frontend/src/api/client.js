import { clearSession, getToken } from '../stores/auth'
import { markBackend } from '../stores/backend'
import { getLocale, i18n } from '../i18n'

export const baseURL = (import.meta.env.VITE_API_BASE || 'http://127.0.0.1:8081').replace(/\/$/, '')

export class ApiError extends Error {
  constructor(message, code = 500, status = 0, data = null) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.status = status
    this.data = data
    this.rawMessage = message
  }
}

function localizeServerMessage(message, code) {
  if (typeof message !== 'string') return message
  const snapshots = [
    [/^Invalid username or password$/, 'errorInvalidCredentials'],
    [/^Invalid or expired JWT$/, 'errorTokenInvalid'],
    [/^Operator no longer exists$/, 'errorOperatorMissing'],
    [/^Operator account is (\S+)$/, 'errorOperatorInactive', (m) => ({ status: m[1] })],
    [/^Authorization: Bearer <token> is required$/, 'errorAuthorizationRequired'],
    [/^Charge (\S+) was not found$/, 'errorChargeNotFound', (m) => ({ chargeNo: m[1] })],
    [/^Charge (\S+) is VOID and cannot be paid$/, 'errorChargeVoidCannotPay', (m) => ({ chargeNo: m[1] })],
    [/^Charge (\S+) is PAID; a refund flow is required before voiding$/, 'errorChargePaidCannotVoid', (m) => ({ chargeNo: m[1] })],
    [/^Charge (\S+) changed concurrently; refresh and retry$/, 'errorChargeChanged', (m) => ({ chargeNo: m[1] })],
    [/^(?:Container eligibility failed \[[A-Z_]+\]: )?Container (\S+) was not found in the yard inventory$/, 'errorContainerNotFound', (m) => ({ containerNo: m[1] })],
    [/^Container (\S+) does not exist$/, 'errorContainerNotFound', (m) => ({ containerNo: m[1] })],
    [/^Container (\S+) already exists$/, 'errorContainerExists', (m) => ({ containerNo: m[1] })],
    [/^(?:Container eligibility failed \[[A-Z_]+\]: )?Container (\S+) is (\w+) and cannot be dispatched$/, 'errorContainerNotDispatchable', (m) => ({ containerNo: m[1], status: m[2] })],
    [/^Container (\S+) changed concurrently; refresh and retry$/, 'errorContainerChanged', (m) => ({ containerNo: m[1] })],
    [/^(?:Driver eligibility failed \[[A-Z_]+\]: )?Driver (\S+) was not found$/, 'errorDriverNotFound', (m) => ({ driverCode: m[1] })],
    [/^Driver (\S+) does not exist$/, 'errorDriverNotFound', (m) => ({ driverCode: m[1] })],
    [/^Driver (\S+) changed concurrently; refresh and retry$/, 'errorDriverChanged', (m) => ({ driverCode: m[1] })],
    [/^(?:Driver eligibility failed \[[A-Z_]+\]: )?Driver (\S+) is (\w+); only AVAILABLE drivers can be assigned$/, 'errorDriverNotAvailable', (m) => ({ driverCode: m[1], status: m[2] })],
    [/^(?:Driver eligibility failed \[[A-Z_]+\]: )?Driver (\S+) has an expired qualification \((.+)\)$/, 'errorDriverQualificationExpired', (m) => ({ driverCode: m[1], date: m[2] })],
    [/^(?:Driver eligibility failed \[[A-Z_]+\]: )?Driver (\S+) has reached the active-load limit \(([^)]+)\)$/, 'errorDriverLoadLimit', (m) => ({ driverCode: m[1], loads: m[2] })],
    [/^Unsupported driver status: (.+)$/, 'errorDriverUnsupportedStatus', (m) => ({ status: m[1] })],
    [/^ON_TRIP is set automatically when a dispatch order claims the driver$/, 'errorDriverOnTripAutomatic'],
    [/^Driver (\S+) still has (\d+) active loads(?:.*)$/, 'errorDriverActiveLoads', (m) => ({ driverCode: m[1], count: m[2] })],
    [/^Driver (\S+) is at the active-load limit and cannot be AVAILABLE$/, 'errorDriverAtLimit', (m) => ({ driverCode: m[1] })],
    [/^Unable to claim driver capacity: (.+)$/, 'errorDispatchClaimFailed', (m) => ({ reason: m[1] })],
    [/^Simulated mid-flow failure after driver claim: (.+)$/, 'errorDispatchChaos', (m) => ({ reason: m[1] })],
    [/^Billing check failed: (.+)$/, 'errorBillingCheckFailed', (m) => ({ reason: m[1] })],
    [/^Dispatch orchestration is temporarily degraded: .+$/, 'errorChaosFallback'],
    [/^Container number must be 6-20 characters$/, 'errorContainerNumberLength'],
    [/^Cargo weight exceeds the container maximum gross weight$/, 'errorContainerOverweight'],
    [/^Unsupported container status: (.+)$/, 'errorContainerUnsupportedStatus', (m) => ({ status: m[1] })],
    [/^(?:Container eligibility failed \[[A-Z_]+\]: )?Container (\S+) is (\w+), expected (\w+)\. Refresh and retry\.$/, 'errorContainerExpectedStatus', (m) => ({ containerNo: m[1], status: m[2], expected: m[3] })],
    [/^Illegal container transition (\w+) -> (\w+)$/, 'errorContainerIllegalTransition', (m) => ({ from: m[1], to: m[2] })],
    [/^(?:Container eligibility failed \[[A-Z_]+\]: )?Cargo weight (\d+(?:\.\d+)?) kg exceeds max gross (\d+(?:\.\d+)?) kg$/, 'errorContainerOverweightCheck', (m) => ({ weight: m[1], max: m[2] })],
    [/^(?:Container eligibility failed \[[A-Z_]+\]: )?Yard clearance ([\d.]+) m is below required ([\d.]+) m$/, 'errorContainerClearance', (m) => ({ actual: m[1], required: m[2] })],
    [/^(?:Customs eligibility failed \[[A-Z_]+\]: )?Container (\S+) is on customs HOLD and cannot be dispatched$/, 'errorCustomsHold', (m) => ({ containerNo: m[1] })],
    [/^(?:Customs eligibility failed \[[A-Z_]+\]: )?Container (\S+) is held for customs INSPECTION$/, 'errorCustomsInspection', (m) => ({ containerNo: m[1] })],
    [/^Only CONFIRMED orders can be completed/, 'errorOrderNotCompletable'],
    [/^Only CONFIRMED orders can be cancelled/, 'errorOrderNotCancellable'],
    [/^Dispatch order (\S+) was not found$/, 'errorOrderNotFound', (m) => ({ orderNo: m[1] })]
  ]
  for (const [pattern, key, params] of snapshots) {
    const match = message.match(pattern)
    if (match) return i18n.global.t(key, params ? params(match) : {})
  }
  const stable = message.match(/\[([A-Z][A-Z0-9_]+)\]/)
  const candidates = []
  if (stable) candidates.push(`error${stable[1]}`)
  if (code) candidates.push(`errorHTTP${code}`)
  candidates.push('errorUnknown')
  for (const key of candidates) {
    if (i18n.global.te(key)) return i18n.global.t(key)
  }
  return message
}

function authFailure() {
  clearSession()
  if (!window.location.hash.includes('/login')) {
    window.location.hash = '#/login'
  }
}

function query(params = {}) {
  const search = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') search.set(key, value)
  })
  const text = search.toString()
  return text ? `?${text}` : ''
}

export async function rawRequest(path, { method = 'GET', body, headers = {}, auth = true } = {}) {
  const started = performance.now()
  const finalHeaders = { Accept: 'application/json', 'Accept-Language': getLocale(), ...headers }
  const token = auth ? getToken() : ''
  if (token) finalHeaders.Authorization = `Bearer ${token}`
  if (body !== undefined) finalHeaders['Content-Type'] = 'application/json'
  let response
  try {
    response = await fetch(`${baseURL}${path}`, {
      method,
      headers: finalHeaders,
      body: body === undefined ? undefined : JSON.stringify(body)
    })
  } catch (error) {
    markBackend(true)
    throw new ApiError(
      i18n.global.t('errorGatewayUnreachable', { baseUrl: baseURL, message: error.message }),
      0,
      0
    )
  }
  markBackend(false)
  const text = await response.text()
  let parsed = text
  try {
    parsed = text ? JSON.parse(text) : null
  } catch {
    parsed = text
  }
  const elapsedMs = Math.round(performance.now() - started)
  if (response.status === 401) authFailure()
  return {
    ok: response.ok,
    status: response.status,
    body: parsed,
    headers: Object.fromEntries(response.headers.entries()),
    elapsedMs
  }
}

export async function request(path, options = {}) {
  const result = await rawRequest(path, options)
  const businessCode = result.body?.code || result.status
  if (!result.ok) {
    throw new ApiError(
      localizeServerMessage(result.body?.message, result.body?.errorCode || businessCode),
      businessCode,
      result.status,
      result.body?.data
    )
  }
  if (result.body && typeof result.body.code === 'number' && result.body.code !== 200) {
    throw new ApiError(
      localizeServerMessage(result.body.message, result.body.errorCode || businessCode),
      businessCode,
      result.status,
      result.body.data
    )
  }
  return result.body?.data ?? result.body
}

export const api = {
  baseURL,
  rawRequest,
  login: (username, password) =>
    request('/api/auth/login', { method: 'POST', auth: false, body: { username, password } }),
  me: () => request('/api/auth/me'),
  dashboard: () => request('/api/dashboard/summary'),
  containers: (params) => request(`/api/containers${query(params)}`),
  availableContainers: () => request('/api/containers/available'),
  container: (containerNo) => request(`/api/containers/${encodeURIComponent(containerNo)}`),
  containerCacheDemo: (containerNo) => request(`/api/containers/${encodeURIComponent(containerNo)}/cache-demo`),
  containerCacheStats: () => request('/api/containers/cache-stats'),
  containerConfig: () => request('/api/containers/config'),
  containerInstance: () => request('/api/containers/instance'),
  publishContainerConfig: (payload) =>
    request('/api/containers/config/publish', { method: 'POST', body: payload }),
  updateContainerStatus: (containerNo, payload) =>
    request(`/api/containers/${encodeURIComponent(containerNo)}/status`, { method: 'POST', body: payload }),
  drivers: (params) => request(`/api/drivers${query(params)}`),
  availableDrivers: () => request('/api/drivers/available'),
  driver: (driverCode) => request(`/api/drivers/${encodeURIComponent(driverCode)}`),
  createDispatch: (payload) => request('/api/dispatch/orders', { method: 'POST', body: payload }),
  orders: (params) => request(`/api/dispatch/orders${query(params)}`),
  order: (orderNo) => request(`/api/dispatch/orders/${encodeURIComponent(orderNo)}`),
  completeOrder: (orderNo) => request(`/api/dispatch/orders/${encodeURIComponent(orderNo)}/complete`, { method: 'POST' }),
  cancelOrder: (orderNo, reason) =>
    request(`/api/dispatch/orders/${encodeURIComponent(orderNo)}/cancel${query({ reason })}`, { method: 'POST' }),
  billing: (params) => request(`/api/billing${query(params)}`),
  billingStats: () => request('/api/billing/stats'),
  billingCharge: (chargeNo) => request(`/api/billing/${encodeURIComponent(chargeNo)}`),
  payCharge: (chargeNo) => request(`/api/billing/${encodeURIComponent(chargeNo)}/pay`, { method: 'POST' }),
  customs: (params) => request(`/api/customs${query(params)}`),
  customsStats: () => request('/api/customs/stats'),
  customsDeclaration: (containerNo) => request(`/api/customs/${encodeURIComponent(containerNo)}`),
  setCustomsStatus: (containerNo, status) =>
    request(`/api/customs/${encodeURIComponent(containerNo)}/status${query({ status })}`, { method: 'POST' }),
  agentChat: (message) => request('/api/agent/chat', { method: 'POST', body: { message } }),
  agentConfirm: (proposalNo, decision) =>
    request('/api/agent/confirm', { method: 'POST', body: { proposalNo, decision } }),
  agentTools: () => request('/api/agent/tools'),
  agentProposals: (params) => request(`/api/agent/proposals${query(params)}`),
  agentStats: () => request('/api/agent/stats'),
  agentHealth: () => request('/api/agent/health'),
  auditEvents: (params) => request(`/api/audit/events${query(params)}`),
  auditStats: () => request('/api/audit/stats'),
  i18nMessages: (params) => request(`/api/i18n/messages${query(params)}`),
  i18nLanguages: () => request('/api/i18n/languages'),
  i18nTranslate: (payload) => request('/api/i18n/translate', { method: 'POST', body: payload }),
  i18nStats: () => request('/api/i18n/stats'),
  notifications: (params) => request(`/api/notifications${query(params)}`),
  notificationUnread: (role) => request(`/api/notifications/unread-count${query({ role })}`),
  markNotificationRead: (id) => request(`/api/notifications/${encodeURIComponent(id)}/read`, { method: 'POST' }),
  markAllNotificationsRead: (role) => request(`/api/notifications/read-all${query({ role })}`, { method: 'POST' }),
  sentinel: () => request('/api/governance/sentinel'),
  setSentinelQps: (qps) => request(`/api/governance/sentinel${query({ qps })}`, { method: 'POST' }),
  disableSentinel: () => request('/api/governance/sentinel', { method: 'DELETE' }),
  chaos: () => request('/api/governance/chaos'),
  toggleChaos: (enabled, phase) => request(`/api/governance/chaos${query({ enabled, phase })}`, { method: 'POST' }),
  circuitBreaker: () => request('/api/governance/circuit-breaker'),
  setCircuitBreakerMode: (mode) => request(`/api/governance/circuit-breaker${query({ mode })}`, { method: 'POST' }),
  resetCircuitBreaker: () => request('/api/governance/circuit-breaker/reset', { method: 'POST' }),
  probeCircuitBreaker: () => request('/api/governance/circuit-breaker/probe', { method: 'POST' }),
  governanceOverview: () => request('/api/governance/overview'),
  resetDemo: () => request('/api/governance/reset-demo', { method: 'POST' }),
  systemOverview: () => request('/api/system/overview'),
  mysqlStats: () => request('/api/containers/db-stats')
}
