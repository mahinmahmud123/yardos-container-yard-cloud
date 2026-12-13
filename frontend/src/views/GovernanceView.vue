<script setup>
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import AppShell from '../components/AppShell.vue'
import EmptyState from '../components/EmptyState.vue'
import KpiCard from '../components/KpiCard.vue'
import LabCard from '../components/LabCard.vue'
import StatusBadge from '../components/StatusBadge.vue'
import { api } from '../api/client'
import { pushToast } from '../composables/useToast'
import { intlLocale, NUMBER_DIGITS } from '../i18n'

const { t } = useI18n()
const governance = ref(null)
const sentinel = ref(null)
const chaos = ref(null)
const cacheStats = ref(null)
const config = ref(null)
const system = ref(null)
const mysql = ref(null)
const loading = ref(true)
const busy = reactive({ sentinel: false, chaos: false, cache: false, config: false, reset: false, burst: false })
const errors = reactive({})

const qpsInput = ref(8)
const cacheContainerNo = ref('MSKU1234567')
const cacheResult = ref(null)
const configForm = reactive({
  message: t('configGateMessage'),
  announcement: t('configAnnouncement'),
  gateFee: 52,
  minClearance: 1.25,
  capacity: 1250
})
const configPublishResult = ref(null)
const burstResult = ref(null)
const circuitBreaker = ref(null)
const cbProbeResult = ref(null)
const cbBusy = reactive({ mode: false, probe: false, burst: false, reset: false })
const cbWait = ref(0)
const cbWaiting = ref(false)
const i18nStats = ref(null)
const translateResult = ref(null)
const translateError = ref('')
const translating = ref(false)
const translateForm = reactive({ text: t('translateSampleText'), targetLang: 'zh-CN' })
const agentHealth = ref(null)
const agentHealthError = ref('')
const testingLlm = ref(false)
const languageOptions = [
  { code: 'en', label: 'English' },
  { code: 'zh-CN', label: '中文' },
  { code: 'bn', label: 'বাংলা' },
  { code: 'nl', label: 'Nederlands' },
  { code: 'de', label: 'Deutsch' },
  { code: 'fr', label: 'Français' },
  { code: 'es', label: 'Español' },
  { code: 'pt', label: 'Português' }
]
let cbWaitTimer
let pollTimer

const ownership = {
  yard_auth: 'yard-auth-service',
  yard_container: 'yard-container-service',
  yard_driver: 'yard-driver-service',
  yard_dispatch: 'yard-dispatch-service',
  yard_billing: 'yard-billing-service',
  yard_customs: 'yard-customs-service',
  yard_audit: 'yard-audit-service',
  yard_agent: 'yard-ai-agent-service',
  yard_i18n: 'yard-i18n-service',
  yard_notification: 'yard-notification-service'
}
const deployed = new Set(['yard_auth', 'yard_container', 'yard_driver', 'yard_dispatch', 'yard_billing'])
const dependencies = {
  'yard-gate-service': ['yard-auth-service', 'yard-container-service', 'yard-driver-service', 'yard-dispatch-service', 'yard-billing-service'],
  'yard-dispatch-service': ['yard-container-service', 'yard-driver-service', 'yard-billing-service'],
  'yard-billing-service': [],
  'yard-container-service': [],
  'yard-driver-service': [],
  'yard-auth-service': []
}

const metrics = computed(() => sentinel.value?.metrics || {})
const cacheEntries = computed(() => Object.entries(cacheStats.value?.caches || {}))
const services = computed(() => system.value?.services || [])
const routes = computed(() => system.value?.routes || [])
const totalInstances = computed(() => services.value.reduce((sum, service) => sum + service.instanceCount, 0))
const mysqlStatus = computed(() => mysql.value?.status || {})
const mysqlSchemas = computed(() => mysql.value?.schemas || [])
const cbStates = computed(() => ['CLOSED', 'OPEN', 'HALF_OPEN'])

function formatNumber(value, digits = 0) {
  if (value === null || value === undefined || Number.isNaN(Number(value))) return '—'
  return new Intl.NumberFormat(intlLocale(), { maximumFractionDigits: digits, minimumFractionDigits: digits, numberingSystem: NUMBER_DIGITS }).format(Number(value))
}
function formatPercent(value) {
  if (value === null || value === undefined) return '—'
  return `${(Number(value) * 100).toFixed(1)}%`
}
function chaosReason() {
  return t('chaosDefaultReason')
}
function formatBytes(value) {
  const number = Number(value || 0)
  if (number < 1024) return `${formatNumber(number)} B`
  if (number < 1024 * 1024) return `${formatNumber(number / 1024, 1)} KB`
  return `${formatNumber(number / (1024 * 1024), 1)} MB`
}
function stateLabel(state) {
  if (state === 'OPEN') return t('open')
  if (state === 'HALF_OPEN') return t('halfOpen')
  return t('closed')
}
function ownerLabel(schema) {
  return deployed.has(schema) ? ownership[schema] : t('notDeployed')
}
function dependsOn(name) {
  return (dependencies[name] || []).map((service) => service.replace(/^yard-/, '').replace(/-service$/, ''))
}

async function loadCore() {
  const results = await Promise.allSettled([
    api.governanceOverview(),
    api.sentinel(),
    api.chaos(),
    api.containerCacheStats(),
    api.containerConfig(),
    api.systemOverview(),
    api.circuitBreaker(),
    api.mysqlStats(),
    api.i18nStats()
  ])
  const [overview, sentinelResult, chaosResult, cacheResultRaw, configResult, systemResult, cbResult, mysqlResult, i18nResult] = results
  if (overview.status === 'fulfilled') governance.value = overview.value
  if (sentinelResult.status === 'fulfilled') sentinel.value = sentinelResult.value
  if (chaosResult.status === 'fulfilled') chaos.value = chaosResult.value
  if (cacheResultRaw.status === 'fulfilled') cacheStats.value = cacheResultRaw.value
  if (configResult.status === 'fulfilled') config.value = configResult.value
  if (systemResult.status === 'fulfilled') system.value = systemResult.value
  if (cbResult.status === 'fulfilled') circuitBreaker.value = cbResult.value
  if (mysqlResult.status === 'fulfilled') mysql.value = mysqlResult.value
  if (i18nResult.status === 'fulfilled') i18nStats.value = i18nResult.value
  const rejected = results.filter((result) => result.status === 'rejected')
  errors.load = rejected.length > 0 ? (rejected[0].reason?.message || t('govPartialUnavailable')) : ''
  loading.value = false
}

async function loadSentinel() {
  try {
    sentinel.value = await api.sentinel()
  } catch (ex) {
    pushToast({ type: 'error', title: t('sentinelProbeFailed'), message: ex.message })
  }
}

async function loadCircuitBreaker() {
  try {
    circuitBreaker.value = await api.circuitBreaker()
  } catch {
    /* the overview banner already reports partial telemetry */
  }
}

async function loadMysql() {
  try {
    mysql.value = await api.mysqlStats()
  } catch {
    /* the overview banner already reports partial telemetry */
  }
}

const cbBadge = computed(() => {
  const state = circuitBreaker.value?.state || 'CLOSED'
  if (state === 'OPEN') return { status: 'MAINTENANCE', label: t('cbOpenFailing') }
  if (state === 'HALF_OPEN') return { status: 'RESERVED', label: t('cbHalfOpenProbing') }
  return { status: 'IN_YARD', label: t('cbClosedFlowing') }
})

async function setCbMode(mode) {
  if (cbBusy.mode) return
  cbBusy.mode = true
  try {
    circuitBreaker.value = await api.setCircuitBreakerMode(mode)
    pushToast({
      type: mode === 'normal' ? 'success' : 'warning',
      title: t('probeModeTitle', { mode }),
      message: mode === 'slow'
        ? t('probeSlowMessage')
        : mode === 'fail'
          ? t('probeFailMessage')
          : t('probeNormalMessage')
    })
  } catch (ex) {
    pushToast({ type: 'error', title: t('couldNotSetProbeMode'), message: ex.message })
  } finally {
    cbBusy.mode = false
  }
}

async function probeCb(times = 1) {
  if (cbBusy.probe) return
  cbBusy.probe = true
  try {
    let last = null
    let blocked = 0
    for (let i = 0; i < times; i += 1) {
      last = await api.probeCircuitBreaker()
      if (last.probe?.blocked) blocked += 1
      circuitBreaker.value = last
      if (times > 1) await new Promise((resolve) => setTimeout(resolve, 90))
    }
    cbProbeResult.value = { ...last, blockedInBatch: blocked, batchSize: times }
    pushToast({
      type: blocked > 0 ? 'warning' : 'success',
      title: blocked > 0 ? t('probesRejected', { blocked, times }) : t('probesPassed', { times }),
      message: t('stateNow', { state: last.state })
    })
  } catch (ex) {
    pushToast({ type: 'error', title: t('circuitBreakerProbeFailed'), message: ex.message })
  } finally {
    cbBusy.probe = false
  }
}

async function waitAndProbe() {
  if (cbWaiting.value) return
  const window = Number(circuitBreaker.value?.rule?.timeWindowSeconds || 8) + 1
  cbWaiting.value = true
  cbWait.value = window
  cbWaitTimer = window.setInterval(() => {
    cbWait.value = Math.max(0, cbWait.value - 1)
    if (cbWait.value === 0) {
      window.clearInterval(cbWaitTimer)
      cbWaitTimer = null
      cbWaiting.value = false
      closeAfterWait()
    }
  }, 1000)
}

async function closeAfterWait() {
  try {
    circuitBreaker.value = await api.setCircuitBreakerMode('normal')
    pushToast({ type: 'info', title: t('closingStep'), message: t('closingStepMessage') })
    await probeCb(1)
  } catch (ex) {
    pushToast({ type: 'error', title: t('couldNotSetProbeMode'), message: ex.message })
  }
}

async function resetCb() {
  if (cbBusy.reset) return
  cbBusy.reset = true
  try {
    circuitBreaker.value = await api.resetCircuitBreaker()
    cbProbeResult.value = null
    cbWait.value = 0
    pushToast({ type: 'info', title: t('circuitBreakerReset'), message: t('circuitBreakerResetMessage') })
  } catch (ex) {
    pushToast({ type: 'error', title: t('resetFailed'), message: ex.message })
  } finally {
    cbBusy.reset = false
  }
}

async function loadConfig() {
  try {
    config.value = await api.containerConfig()
  } catch {
    /* handled by caller */
  }
}

async function applyQps(qps) {
  busy.sentinel = true
  try {
    sentinel.value = await api.setSentinelQps(qps)
    pushToast({
      type: 'success',
      title: qps > 0 ? t('sentinelQpsSet', { qps }) : t('sentinelRuleRemoved'),
      message: t('ruleAppliedLive')
    })
  } catch (ex) {
    pushToast({ type: 'error', title: t('couldNotApplyRule'), message: ex.message })
  } finally {
    busy.sentinel = false
  }
}

async function disableSentinel() {
  busy.sentinel = true
  try {
    sentinel.value = await api.disableSentinel()
    pushToast({ type: 'info', title: t('flowRuleDisabled'), message: t('dispatchUnrestricted') })
  } catch (ex) {
    pushToast({ type: 'error', title: t('couldNotDisableRule'), message: ex.message })
  } finally {
    busy.sentinel = false
  }
}

async function runBurst() {
  if (busy.burst) return
  busy.burst = true
  burstResult.value = null
  try {
    if (sentinel.value?.qps !== 1) {
      await applyQps(1)
    }
    const burst = 12
    const started = performance.now()
    const responses = await Promise.all(
      Array.from({ length: burst }, () =>
        api.rawRequest('/api/dispatch/orders', {
          method: 'POST',
          body: {
            containerNo: 'BURST0000001',
            driverCode: 'DRV-0001',
            destination: t('burstProbeDestination'),
            consignee: t('burstProbeConsignee'),
            distanceKm: 10,
            priority: 'NORMAL',
            requiredClearance: 1.2
          }
        })
      )
    )
    const elapsedMs = Math.round(performance.now() - started)
    const blocked = responses.filter((response) => response.status === 429).length
    const passed = responses.filter((response) => response.status !== 429).length
    const limited = responses.filter((response) => response.status === 503).length
    burstResult.value = { burst, blocked, passed, limited, elapsedMs }
    pushToast({
      type: blocked > 0 ? 'success' : 'warning',
      title: blocked > 0 ? t('burstBlockedTitle', { blocked, burst }) : t('noRequestBlocked'),
      message: blocked > 0
        ? t('burstBlockedMessage', { elapsed: elapsedMs })
        : t('burstNotBlockedMessage')
    })
    await loadSentinel()
  } catch (ex) {
    pushToast({ type: 'error', title: t('burstProbeFailed'), message: ex.message })
  } finally {
    busy.burst = false
  }
}

async function toggleChaos(enabled) {
  busy.chaos = true
  try {
    chaos.value = await api.toggleChaos(enabled)
    pushToast({
      type: enabled ? 'warning' : 'success',
      title: enabled ? t('chaosArmed') : t('chaosCleared'),
      message: enabled ? t('chaosArmedMessage') : t('chaosClearedMessage')
    })
    if (!enabled) {
      await loadSentinel()
    }
  } catch (ex) {
    pushToast({ type: 'error', title: t('chaosToggleFailed'), message: ex.message })
  } finally {
    busy.chaos = false
  }
}

async function runCacheDemo() {
  if (!cacheContainerNo.value.trim() || busy.cache) return
  busy.cache = true
  cacheResult.value = null
  try {
    cacheResult.value = await api.containerCacheDemo(cacheContainerNo.value.trim().toUpperCase())
    if (cacheResult.value.cacheStats) {
      cacheStats.value = cacheResult.value.cacheStats
    } else {
      cacheStats.value = await api.containerCacheStats()
    }
    pushToast({
      type: 'success',
      title: cacheResult.value.secondCallSource,
      message: t('cacheMessage', { reads: cacheResult.value.probeReads, cold: cacheResult.value.firstCallMs, warm: cacheResult.value.secondCallMs, rate: formatPercent(cacheResult.value.hitRate) })
    })
  } catch (ex) {
    pushToast({ type: 'error', title: t('cacheDemoFailed'), message: ex.message })
  } finally {
    busy.cache = false
  }
}

async function testLlmProvider() {
  if (testingLlm.value) return
  testingLlm.value = true
  agentHealthError.value = ''
  try {
    agentHealth.value = await api.agentHealth()
  } catch (ex) {
    agentHealthError.value = ex.message
  } finally {
    testingLlm.value = false
  }
}

async function translateSentence() {
  if (translating.value) return
  if (!translateForm.text.trim()) return
  translating.value = true
  translateError.value = ''
  try {
    translateResult.value = await api.i18nTranslate({
      text: translateForm.text.trim(),
      targetLang: translateForm.targetLang
    })
    try {
      i18nStats.value = await api.i18nStats()
    } catch {
      /* the result strip already shows the mode */
    }
  } catch (ex) {
    translateError.value = ex.message
  } finally {
    translating.value = false
  }
}

async function publishConfig() {  if (busy.config) return
  busy.config = true
  configPublishResult.value = null
  try {
    const result = await api.publishContainerConfig({
      message: configForm.message,
      announcement: configForm.announcement,
      gateFee: Number(configForm.gateFee),
      minClearance: Number(configForm.minClearance),
      capacity: Number(configForm.capacity)
    })
    configPublishResult.value = result
    pushToast({
      type: result.status === 'published' ? 'success' : 'warning',
      title: result.status === 'published' ? t('publishedToNacos') : t('publishReturned', { status: result.status }),
      message: `dataId ${result.dataId} · group ${result.group}`
    })
    window.setTimeout(async () => {
      await loadConfig()
      pushToast({
        type: 'info',
        title: t('configSnapshotRefreshed'),
        message: t('refreshScopeMessage')
      })
    }, 1800)
  } catch (ex) {
    pushToast({ type: 'error', title: t('nacosPublishFailed'), message: ex.message })
  } finally {
    busy.config = false
  }
}

async function resetDemo() {
  if (busy.reset) return
  busy.reset = true
  try {
    const result = await api.resetDemo()
    pushToast({
      type: 'success',
      title: t('demoStateReset'),
      message: t('demoStateResetMessage', { count: result.deletedOrders })
    })
    configPublishResult.value = null
    burstResult.value = null
    cacheResult.value = null
    await loadCore()
  } catch (ex) {
    pushToast({ type: 'error', title: t('resetFailed'), message: ex.message })
  } finally {
    busy.reset = false
  }
}

onMounted(async () => {
  await loadCore()
  pollTimer = window.setInterval(() => {
    if (document.visibilityState === 'visible') {
      loadSentinel()
      loadCircuitBreaker()
      loadMysql()
    }
  }, 8000)
})
onUnmounted(() => {
  window.clearInterval(pollTimer)
  if (cbWaitTimer) window.clearInterval(cbWaitTimer)
})
</script>

<template>
  <AppShell>
    <div class="page lab">
      <section class="page-head">
        <div class="page-head__copy">
          <p class="eyebrow">{{ $t('springCloudCapabilityLab') }}</p>
          <h2>{{ $t('governanceYouCanActuallySee') }}</h2>
          <p>{{ $t('rateLimitTheRealDispatchFlowTriggerA') }}</p>
        </div>
        <div class="page-head__actions">
          <button class="btn btn--ghost" type="button" @click="loadCore">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M20 11a8 8 0 1 0-2.3 5.7M20 5v6h-6" /></svg>
            {{ $t('reProbeStack') }}
          </button>
          <button class="btn btn--danger" type="button" :class="{ 'is-loading': busy.reset }" @click="resetDemo">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M4 7h16M9 7V5h6v2m-8 0 1 13h8l1-13" /></svg>
            {{ $t('resetDemoData') }}
          </button>
        </div>
      </section>

      <div v-if="errors.load" class="error-banner">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><path d="M12 8v5m0 3h.01M10.3 3.9 2.6 17.2A2 2 0 0 0 4.3 20h15.4a2 2 0 0 0 1.7-2.8L13.7 3.9a2 2 0 0 0-3.4 0Z" /></svg>
        <div><strong>{{ $t('partialGovernanceTelemetry') }}</strong><p>{{ errors.load }}</p></div>
      </div>

      <div v-if="loading && !governance" class="panel">
        <div class="panel__body">
          <div v-for="n in 4" :key="n" class="skeleton-line"></div>
        </div>
      </div>

      <EmptyState
        v-if="!loading && !governance && !errors.load"
        :title="$t('noGovernanceSnapshot')"
        :message="$t('theServicesAnsweredWithAnEmptyPayloadProbe')"
      />

      <div class="kpi-grid gov-kpis">
        <KpiCard :label="$t('registeredInstances')" :value="formatNumber(totalInstances)" :hint="$t('serviceRegistryGatewayRoutes')" tone="teal" icon="network" :loading="loading" />
        <KpiCard :label="$t('gatewayRoutes')" :value="formatNumber(routes.length)" :hint="$t('lbRoutesCount', { count: routes.length })" tone="blue" icon="network" :loading="loading" />
        <KpiCard :label="$t('passQps')" :value="formatNumber(metrics.passQps, 2)" :hint="$t('createdispatchorderQpsGate')" tone="teal" icon="pulse" :loading="loading" />
        <KpiCard :label="$t('blockedQps')" :value="formatNumber(metrics.blockQps, 2)" :hint="$t('blockhandler') + ' HTTP 429'" tone="amber" icon="shield" :loading="loading" />
        <KpiCard :label="$t('mysqlTables')" :value="formatNumber(mysql?.tableCount || 0)" :hint="mysql?.available ? $t('mysqlSchemas') + ' ' + formatNumber(mysql.schemaCount || 0) : $t('mysqlUnavailable')" tone="coral" icon="database" :loading="loading" />
      </div>

      <div class="lab-grid">
        <LabCard :title="$t('sentinelFlowControl')" :subtitle="$t('createdispatchorderQpsGate')" :tag="$t('tagFlowRule')" icon="pulse" tone="teal">
          <div class="console-head">
            <span class="state-lamp" :class="{ 'state-lamp--off': !sentinel?.enabled }"></span>
            <div class="console-copy">
              <strong>{{ sentinel?.enabled ? $t('activeQps', { qps: sentinel.qps }) : $t('ruleDisabled') }}</strong>
              <small>{{ $t('resource') }} <span class="mono">{{ sentinel?.resource || 'createDispatchOrder' }}</span> · {{ $t('instancePortLabel', { port: sentinel?.instancePort || '—' }) }}</small>
            </div>
            <StatusBadge :status="sentinel?.enabled ? 'IN_YARD' : 'OFF_DUTY'" :label="sentinel?.enabled ? $t('guarded') : $t('open')" />
          </div>

          <div class="inline-form">
            <label class="field">
              <span class="field-label">{{ $t('targetQps') }}</span>
              <input v-model.number="qpsInput" class="input mono" type="number" min="1" max="1000" step="1" />
            </label>
            <button class="btn btn--primary btn--sm" type="button" :class="{ 'is-loading': busy.sentinel }" @click="applyQps(Number(qpsInput))">{{ $t('apply') }}</button>
          </div>

          <div class="metric-grid">
            <div><span>{{ $t('passQps2') }}</span><b>{{ formatNumber(metrics.passQps, 2) }}</b></div>
            <div><span>{{ $t('blockQps') }}</span><b class="text-warn">{{ formatNumber(metrics.blockQps, 2) }}</b></div>
            <div><span>{{ $t('totalRequests') }}</span><b>{{ formatNumber(metrics.totalRequest) }}</b></div>
            <div><span>{{ $t('blocked') }}</span><b class="text-danger">{{ formatNumber(metrics.blockRequest) }}</b></div>
            <div><span>{{ $t('avgRt') }}</span><b>{{ formatNumber(metrics.averageRtMs, 1) }} ms</b></div>
            <div><span>{{ $t('exceptions') }}</span><b>{{ formatNumber(metrics.totalException) }}</b></div>
          </div>

          <div class="console-actions">
            <button class="btn btn--soft btn--sm" type="button" :class="{ 'is-loading': busy.burst }" @click="runBurst">{{ $t('fire12RequestBurst') }}</button>
            <button class="btn btn--ghost btn--sm" type="button" @click="applyQps(1)">{{ $t('throttleTo1Qps') }}</button>
            <button class="btn btn--ghost btn--sm" type="button" @click="disableSentinel">{{ $t('removeRule') }}</button>
          </div>

          <div v-if="burstResult" class="result-strip">
            <div class="result-bar">
              <i class="result-bar__pass" :style="{ width: `${(burstResult.passed / burstResult.burst) * 100}%` }"></i>
              <i class="result-bar__block" :style="{ width: `${(burstResult.blocked / burstResult.burst) * 100}%` }"></i>
            </div>
            <div class="result-legend">
              <span><i class="dot dot--pass"></i>{{ $t('burstReached', { count: burstResult.passed }) }}</span>
              <span><i class="dot dot--block"></i>{{ $t('burstBlocked', { count: burstResult.blocked }) }}</span>
              <b>{{ burstResult.elapsedMs }} ms</b>
            </div>
            <p class="tiny muted">{{ $t('burstRequestsIntentionallyUseUnknownContainer') }} <span class="mono">BURST0000001</span>{{ $t('soNoYardStateIsConsumedWhileThe') }}</p>
          </div>

          <template #footer>
            <p class="lab-foot">{{ $t('blockhandler') }} <span class="mono">HTTP 429</span> · {{ $t('fallback') }} <span class="mono">HTTP 503</span> · {{ $t('ruleChangesAreInMemoryAndInstant') }}</p>
          </template>
        </LabCard>

        <LabCard :title="$t('circuitBreakerStates')" :subtitle="$t('circuitbreakerprobeRtDegradationRule')" :tag="$t('tagDegradeRule')" icon="shield" tone="amber">
          <div class="console-head">
            <span class="state-lamp" :class="`state-lamp--${(circuitBreaker?.state || 'CLOSED').toLowerCase()}`"></span>
            <div class="console-copy">
              <strong>{{ cbBadge.label }}</strong>
              <small>{{ $t('resource') }} <span class="mono">{{ circuitBreaker?.resource || 'circuitBreakerProbe' }}</span> · {{ $t('probeModeLabel', { mode: circuitBreaker?.mode || 'normal' }) }}</small>
            </div>
            <StatusBadge :status="cbBadge.status" :label="stateLabel(circuitBreaker?.state)" />
          </div>

          <div class="cb-states">
            <div v-for="state in cbStates" :key="state" class="cb-state" :class="{ 'is-active': (circuitBreaker?.state || 'CLOSED') === state }">
              <span>{{ stateLabel(state) }}</span>
              <b class="mono">{{ state }}</b>
            </div>
          </div>

          <div class="rule-chips">
            <span>{{ $t('avgRt2') }} <b>{{ circuitBreaker?.rule?.maxRtMs || 150 }} ms</b></span>
            <span>{{ $t('slowRatio') }} <b>{{ formatPercent(circuitBreaker?.rule?.slowRatioThreshold ?? 0.5) }}</b></span>
            <span>{{ $t('min') }} <b>{{ circuitBreaker?.rule?.minRequestAmount || 5 }}</b> {{ $t('calls') }}</span>
            <span>{{ $t('open') }} <b>{{ circuitBreaker?.rule?.timeWindowSeconds || 8 }} s</b></span>
          </div>

          <p class="console-hint">{{ $t('cbGuide') }}</p>

          <div class="segmented" role="group" :aria-label="$t('probeMode')">
            <button type="button" :class="{ 'is-active': (circuitBreaker?.mode || 'normal') === 'normal' }" @click="setCbMode('normal')">{{ $t('normal') }}</button>
            <button type="button" :class="{ 'is-active': circuitBreaker?.mode === 'slow' }" @click="setCbMode('slow')">{{ $t('slow300Ms') }}</button>
            <button type="button" :class="{ 'is-active': circuitBreaker?.mode === 'fail' }" @click="setCbMode('fail')">{{ $t('failFast') }}</button>
          </div>

          <div class="console-actions">
            <button class="btn btn--soft btn--sm" type="button" :class="{ 'is-loading': cbBusy.probe }" @click="probeCb(1)">{{ $t('send1Probe') }}</button>
            <button class="btn btn--primary btn--sm" type="button" :class="{ 'is-loading': cbBusy.probe }" @click="probeCb(6)">{{ $t('send6Probes') }}</button>
            <button class="btn btn--ghost btn--sm" type="button" :disabled="cbWaiting" @click="waitAndProbe">{{ cbWaiting ? `${$t('countdown')} ${cbWait} ${$t('secondsShort')}` : $t('waitAndProbe') }}</button>
            <button class="btn btn--ghost btn--sm" type="button" :class="{ 'is-loading': cbBusy.reset }" @click="resetCb">{{ $t('reset') }}</button>
          </div>

          <div v-if="cbProbeResult" class="result-strip" :class="{ 'result-strip--blocked': cbProbeResult.probe?.blocked }">
            <strong>{{ cbProbeResult.probe?.blocked ? $t('probeRejected') : cbProbeResult.probe?.ok ? $t('probePassed') : $t('probeThrew') }}</strong>
            <span class="mono">{{ cbProbeResult.probe?.rtMs != null ? cbProbeResult.probe.rtMs + ' ms' : (cbProbeResult.probe?.error || '—') }}</span>
            <small>{{ $t('stateBlocked', { state: stateLabel(cbProbeResult.state), blocked: cbProbeResult.blockedInBatch, total: cbProbeResult.batchSize }) }}</small>
          </div>

          <div class="transition-log">
            <span class="field-label">{{ $t('transitionLog') }}</span>
            <p v-if="(circuitBreaker?.transitions || []).length === 0" class="tiny muted">{{ $t('noTransitionsYetChooseSlowThenSend6') }}</p>
            <div v-for="event in circuitBreaker?.transitions || []" :key="event.at + event.to" class="transition-row">
              <i></i>
              <span class="mono">{{ event.from }} â†’ {{ event.to }}</span>
              <small>{{ event.value != null ? event.value : '' }}</small>
            </div>
          </div>

          <template #footer>
            <p class="lab-foot">{{ $t('isolatedFrom') }} <span class="mono">createDispatchOrder</span>{{ $t('soThe429And503DemosKeepTheir') }}</p>
          </template>
        </LabCard>

        <LabCard :title="$t('degradationFallback')" :subtitle="$t('chaosToggleInsideOrchestration')" :tag="$t('tagFallback')" icon="shield" tone="coral">
          <div class="console-head">
            <span class="chaos-mark" :class="{ 'is-armed': chaos?.enabled }">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3 5 6v5c0 4.6 2.9 8 7 10 4.1-2 7-5.4 7-10V6l-7-3Zm-3 9 2 2 4-4" /></svg>
            </span>
            <div class="console-copy">
              <strong>{{ chaos?.enabled ? $t('outageSimulated') : $t('downstreamHealthy') }}</strong>
              <small>{{ chaos?.enabled ? $t('outageSimulatedHint') : $t('downstreamHealthyHint') }}</small>
            </div>
          </div>
          <div class="reason-box">
            <span class="field-label">{{ $t('reasonInjected') }}</span>
            <p class="mono">{{ chaosReason() }}</p>
          </div>
          <div class="console-actions">
            <button class="btn btn--danger btn--sm" type="button" :class="{ 'is-loading': busy.chaos }" :disabled="chaos?.enabled" @click="toggleChaos(true)">{{ $t('armFailure') }}</button>
            <button class="btn btn--ghost btn--sm" type="button" :disabled="!chaos?.enabled" @click="toggleChaos(false)">{{ $t('clearFailure') }}</button>
          </div>
          <p class="tiny muted console-hint">
            {{ $t('open') }} <b>{{ $t('operations') }}</b> {{ $t('andSubmitAnyDispatchOrderWhileArmedThe') }} <span class="mono">503</span>{{ $t('theFallbackMessageConfirmsNoOrderWasCreated') }}
          </p>
          <template #footer>
            <p class="lab-foot">{{ $t('exceptionstoignoreBizexceptionBusinessRejectionsKeep400404409') }}</p>
          </template>
        </LabCard>

        <LabCard :title="$t('caffeineCacheProbe')" :subtitle="$t('cacheHitVsDatabaseRoundTrip')" :tag="$t('tagSpringCache')" icon="database" tone="blue">
          <div class="inline-form">
            <input v-model="cacheContainerNo" class="input mono" :placeholder="$t('containerNumber')" @keyup.enter="runCacheDemo" />
            <button class="btn btn--primary btn--sm" type="button" :class="{ 'is-loading': busy.cache }" @click="runCacheDemo">{{ $t('runProbe') }}</button>
          </div>
          <div v-if="cacheResult" class="result-table">
            <div class="result-row">
              <span><i class="row-index">1</i> {{ $t('coldRead') }}</span>
              <b>{{ cacheResult.firstCallMs }} ms</b>
              <small class="tag tag--amber">{{ cacheResult.firstCallSource }}</small>
            </div>
            <div class="result-row">
              <span><i class="row-index row-index--pass">2</i> {{ $t('warmRead') }}</span>
              <b class="text-pass">{{ cacheResult.secondCallMs }} ms</b>
              <small class="tag tag--teal">{{ cacheResult.secondCallSource }}</small>
            </div>
            <div class="result-row result-row--plain">
              <span>{{ $t('hitRateAcross', { count: cacheResult.probeReads }) }}</span>
              <b>{{ formatPercent(cacheResult.hitRate) }}</b>
              <small class="tiny muted">{{ $t('hitsMisses', { hits: cacheResult.hitCount, misses: cacheResult.missCount }) }}</small>
            </div>
          </div>
          <div v-else class="empty-box">{{ $t('pickAnySeededContainerEG') }} <span class="mono">MSKU1234567</span>{{ $t('andRunTheProbe') }}</div>
          <p class="tiny muted cache-source">{{ $t('cacheStatsInstance', { port: cacheStats?.instancePort || '—' }) }}</p>
          <div class="cache-stats">
            <div v-for="[name, entry] in cacheEntries" :key="name" class="cache-stat">
              <span class="mono">{{ name }}</span>
              <div><b>{{ entry.size }}</b><small>{{ $t('entries') }}</small></div>
              <div><b>{{ entry.reads ? formatPercent(entry.hitRate) : '—' }}</b><small>{{ entry.reads ? $t('hitRate') : $t('cacheNoReads') }}</small></div>
              <div><b>{{ entry.reads }}</b><small>{{ $t('cacheReads') }}</small></div>
              <div><b>{{ entry.evictions }}</b><small>{{ $t('evictions') }}</small></div>
            </div>
          </div>
          <template #footer>
            <p class="lab-foot">{{ $t('caffeineStatsArePerInstance') }} <span class="mono">/api/containers/cache-stats</span></p>
          </template>
        </LabCard>

        <LabCard :title="$t('mysqlMonitoring')" :subtitle="$t('mysqlSubtitle')" :tag="$t('tagMysql')" icon="database" tone="teal">
          <div v-if="mysql?.available" class="mysql-head">
            <div><span class="field-label">{{ $t('mysqlVersion') }}</span><b class="mono">{{ mysql.version }}</b></div>
            <div><span class="field-label">{{ $t('mysqlUptime') }}</span><b class="mono">{{ formatNumber(mysqlStatus.Uptime) }} s</b></div>
          </div>
          <div v-if="mysql?.available" class="metric-grid metric-grid--4">
            <div><span>{{ $t('mysqlConnections') }}</span><b>{{ formatNumber(mysqlStatus.Threads_connected) }}</b></div>
            <div><span>{{ $t('mysqlRunningThreads') }}</span><b>{{ formatNumber(mysqlStatus.Threads_running) }}</b></div>
            <div><span>{{ $t('mysqlQuestions') }}</span><b>{{ formatNumber(mysqlStatus.Questions) }}</b></div>
            <div><span>{{ $t('mysqlSlowQueries') }}</span><b>{{ formatNumber(mysqlStatus.Slow_queries) }}</b></div>
            <div><span>{{ $t('mysqlAbortedConnects') }}</span><b>{{ formatNumber(mysqlStatus.Aborted_connects) }}</b></div>
            <div><span>{{ $t('mysqlTables') }}</span><b>{{ formatNumber(mysql.tableCount) }}</b></div>
            <div><span>{{ $t('mysqlSchemas') }}</span><b>{{ formatNumber(mysql.schemaCount) }}</b></div>
            <div><span>{{ $t('mysqlRows') }}</span><b>{{ formatNumber(mysqlSchemas.reduce((sum, row) => sum + Number(row.rows || 0), 0)) }}</b></div>
          </div>
          <div v-if="mysql?.available" class="schema-table">
            <div class="schema-row schema-row--head">
              <span>{{ $t('schema') }}</span>
              <span>{{ $t('mysqlOwner') }}</span>
              <span>{{ $t('mysqlTables') }}</span>
              <span>{{ $t('mysqlRows') }}</span>
              <span>{{ $t('mysqlDataSize') }}</span>
            </div>
            <div v-for="row in mysqlSchemas" :key="row.schema" class="schema-row">
              <span class="mono">{{ row.schema }}</span>
              <span>{{ ownerLabel(row.schema) }}</span>
              <span class="num">{{ formatNumber(row.tables) }}</span>
              <span class="num">{{ formatNumber(row.rows) }}</span>
              <span class="num">{{ formatBytes(Number(row.dataBytes) + Number(row.indexBytes)) }}</span>
            </div>
          </div>
          <div v-else class="empty-box">{{ $t('mysqlUnavailable') }}</div>
          <p v-if="mysql?.checkedAt" class="tiny muted console-hint">{{ $t('mysqlCheckedAt') }} <span class="mono">{{ mysql.checkedAt }}</span></p>
          <template #footer>
            <p class="lab-foot">{{ $t('mysqlSourceNote') }}</p>
          </template>
        </LabCard>

        <LabCard :title="$t('nacosConfigHotRefresh')" :subtitle="$t('publishToDataidWatchBothInstancesReact')" :tag="$t('tagConfig')" icon="config" tone="amber">
          <div v-if="config" class="config-live">
            <span class="field-label">{{ $t('liveSnapshot', { port: config.instancePort }) }}</span>
            <p>{{ config.message }}</p>
            <small>{{ config.announcement }}</small>
          </div>
          <div class="config-form">
            <label class="field"><span class="field-label">{{ $t('message') }}</span><input v-model="configForm.message" class="input" /></label>
            <label class="field"><span class="field-label">{{ $t('announcement') }}</span><input v-model="configForm.announcement" class="input" /></label>
            <div class="config-form__row">
              <label class="field"><span class="field-label">{{ $t('gateFee') }}</span><input v-model.number="configForm.gateFee" class="input" type="number" step="0.5" /></label>
              <label class="field"><span class="field-label">{{ $t('minClearance') }}</span><input v-model.number="configForm.minClearance" class="input" type="number" step="0.05" /></label>
              <label class="field"><span class="field-label">{{ $t('capacity') }}</span><input v-model.number="configForm.capacity" class="input" type="number" step="10" /></label>
            </div>
          </div>
          <button class="btn btn--primary btn--sm btn--full" type="button" :class="{ 'is-loading': busy.config }" @click="publishConfig">{{ $t('publishToNacosRefresh') }}</button>
          <div v-if="configPublishResult" class="publish-result" :class="{ 'publish-result--warn': configPublishResult.status !== 'published' }">
            <strong>{{ configPublishResult.status }}</strong>
            <span class="mono">{{ configPublishResult.dataId }} · {{ configPublishResult.group }}</span>
            <p class="tiny">{{ configPublishResult.note }}</p>
          </div>
          <template #footer>
            <p class="lab-foot">{{ $t('yardruntimeconfigIs') }} <span class="mono">@RefreshScope</span>{{ $t('both8080And8082SubscribeToTheSame') }}</p>
          </template>
        </LabCard>

        <LabCard :title="$t('translateCardTitle')" :subtitle="$t('translateCardSubtitle')" :tag="$t('translateTag')" icon="config" tone="blue">
          <div class="translate-form">
            <label class="field">
              <span class="field-label">{{ $t('translateInputLabel') }}</span>
              <input v-model="translateForm.text" class="input" :placeholder="$t('translateSampleText')" />
            </label>
            <label class="field">
              <span class="field-label">{{ $t('translateTargetLabel') }}</span>
              <select v-model="translateForm.targetLang" class="select">
                <option v-for="lang in languageOptions" :key="lang.code" :value="lang.code">{{ lang.label }}</option>
              </select>
            </label>
            <button class="btn btn--primary btn--sm" type="button" :class="{ 'is-loading': translating }" @click="translateSentence">{{ $t('translateButton') }}</button>
          </div>

          <div v-if="translateError" class="error-banner">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><path d="M12 8v5m0 3h.01M10.3 3.9 2.6 17.2A2 2 0 0 0 4.3 20h15.4a2 2 0 0 0 1.7-2.8L13.7 3.9a2 2 0 0 0-3.4 0Z" /></svg>
            <div><strong>{{ $t('translateCardTitle') }}</strong><p>{{ $t('translateUnavailable', { message: translateError }) }}</p></div>
          </div>

          <div v-if="translateResult" class="translate-result">
            <div>
              <span class="field-label">{{ $t('translateOriginal') }}</span>
              <p>{{ translateResult.original }}</p>
            </div>
            <div>
              <span class="field-label">{{ $t('translateOutput') }}</span>
              <p class="translate-result__out">{{ translateResult.translation }}</p>
            </div>
            <div class="rule-chips">
              <span>{{ translateResult.translated ? $t('translateLlmMode') : $t('translateFallback') }}</span>
              <span v-if="translateResult.cached">{{ $t('translateCached') }}</span>
              <span class="mono">{{ translateResult.targetLang }} · {{ translateResult.elapsedMs }} ms · {{ translateResult.instancePort }}</span>
            </div>
          </div>

          <p v-if="i18nStats" class="tiny muted console-hint">{{ $t('translateCacheStats', { messages: i18nStats.messages, cached: i18nStats.translationCacheSize }) }}</p>
          <template #footer>
            <p class="lab-foot"><span class="mono">POST /api/i18n/translate</span> · Sentinel QPS {{ i18nStats?.sentinelQps ?? 10 }} · <span class="mono">@RefreshScope</span></p>
          </template>
        </LabCard>

        <LabCard :title="$t('llmCardTitle')" :subtitle="$t('llmCardSubtitle')" :tag="$t('llmTag')" icon="config" tone="amber">
          <button class="btn btn--primary btn--sm" type="button" :class="{ 'is-loading': testingLlm }" @click="testLlmProvider">{{ $t('llmTestButton') }}</button>
          <div v-if="agentHealthError" class="error-banner">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><path d="M12 8v5m0 3h.01M10.3 3.9 2.6 17.2A2 2 0 0 0 4.3 20h15.4a2 2 0 0 0 1.7-2.8L13.7 3.9a2 2 0 0 0-3.4 0Z" /></svg>
            <div><strong>{{ $t('llmCardTitle') }}</strong><p>{{ agentHealthError }}</p></div>
          </div>
          <div v-if="agentHealth" class="translate-result">
            <div class="rule-chips">
              <span>{{ agentHealth.mode === 'llm' ? $t('llmModeLlm') : $t('llmModeRule') }}</span>
              <span class="mono">{{ agentHealth.model }}</span>
              <span>{{ agentHealth.apiKeyConfigured ? $t('llmKeySet') : $t('llmNoKey') }}</span>
            </div>
            <p class="tiny muted">{{ $t('llmProviderHint') }}</p>
          </div>
          <template #footer>
            <p class="lab-foot"><span class="mono">GET /api/agent/health</span> · {{ $t('llmNeverKey') }}</p>
          </template>
        </LabCard>
      </div>

      <section class="panel registry">
        <header class="panel__head">
          <div>
            <h3>{{ $t('serviceRegistryGatewayRoutes') }}</h3>
            <p>{{ $t('liveDiscoveryViewFromNacosThrough') }} <span class="mono">yard-gate-service</span></p>
          </div>
          <div class="panel__head-actions">
            <span class="tag tag--teal">{{ $t('servicesCount', { count: services.length }) }}</span>
            <span class="tag">{{ $t('instancesCount', { count: totalInstances }) }}</span>
            <span class="tag tag--blue">{{ $t('lbRoutesCount', { count: routes.length }) }}</span>
          </div>
        </header>
        <div class="registry-grid">
          <div class="registry-services">
            <article v-for="service in services" :key="service.name" class="service-row">
              <div class="service-row__id">
                <span class="state-lamp" :class="{ 'state-lamp--off': !service.instanceCount }"></span>
                <div>
                  <strong class="mono">{{ service.name }}</strong>
                  <small>{{ service.instanceCount }} {{ $t(service.instanceCount === 1 ? 'instanceWordOne' : 'instanceWordMany') }} {{ $t('registered') }}</small>
                  <div v-if="dependsOn(service.name).length" class="dep-chips">
                    <span class="dep-label">{{ $t('dependsOn') }}</span>
                    <span v-for="dep in dependsOn(service.name)" :key="dep" class="dep-chip mono">{{ dep }}</span>
                  </div>
                </div>
              </div>
              <div class="service-row__instances">
                <span v-for="instance in service.instances" :key="instance.instanceId" class="instance-chip">
                  <i></i>{{ instance.host }}:{{ instance.port }}
                </span>
              </div>
            </article>
            <p v-if="services.length === 0" class="tiny muted pad">{{ $t('discoveryClientReturnedNoServicesConfirmNacosIs') }}</p>
          </div>
          <div class="registry-routes">
            <article v-for="route in routes" :key="route.id" class="route-row">
              <div class="route-row__top">
                <strong>{{ route.id }}</strong>
                <span class="tag tag--blue">{{ route.uri }}</span>
              </div>
              <p class="mono">{{ route.predicate }}</p>
            </article>
          </div>
        </div>
      </section>
    </div>
  </AppShell>
</template>

<style scoped>
.lab { gap: 18px; }
.gov-kpis { grid-template-columns: repeat(5, minmax(0, 1fr)); }
.lab-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; align-items: start; }
.console-head { display: flex; align-items: center; gap: 10px; }
.state-lamp { width: 9px; height: 9px; flex: 0 0 auto; border-radius: 1px; background: var(--yard-green); }
.state-lamp--off { background: var(--yard-muted); }
.state-lamp--open { background: var(--yard-red); }
.state-lamp--half_open { background: var(--yard-orange); }
.console-copy { min-width: 0; flex: 1; }
.console-copy strong { display: block; font-size: var(--text-base); }
.console-copy small { display: block; margin-top: 2px; font-size: var(--text-xs); color: var(--yard-muted); }
.console-copy :deep(.badge) { flex: 0 0 auto; }
.console-head :deep(.badge) { margin-left: auto; }
.inline-form { display: flex; align-items: flex-end; gap: 8px; margin-top: 12px; }
.inline-form .field { flex: 1; }
.translate-form { display: grid; grid-template-columns: minmax(0, 1.6fr) minmax(0, 1fr) auto; align-items: end; gap: 8px; margin: 10px 0; }
.translate-result { display: grid; gap: 8px; margin-top: 10px; padding: 10px 12px; border: 1px solid var(--yard-line); border-radius: var(--radius); background: var(--yard-surface-alt); }
.translate-result p { margin: 2px 0 0; }
.translate-result__out { font-weight: 600; color: var(--yard-ink); }
.field-label { display: block; font-size: 10px; font-weight: 600; letter-spacing: var(--tracking-label); text-transform: uppercase; color: var(--yard-muted); }
.metric-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 1px; margin-top: 12px; border: 1px solid var(--yard-line); background: var(--yard-line); }
.metric-grid > div { display: grid; gap: 2px; padding: 8px 10px; background: var(--yard-surface); }
.metric-grid--4 { grid-template-columns: repeat(4, minmax(0, 1fr)); }
.metric-grid span { font-size: 10px; letter-spacing: .06em; text-transform: uppercase; color: var(--yard-muted); }
.metric-grid b { font-family: var(--font-mono); font-size: var(--text-sm); font-weight: 500; font-variant-numeric: tabular-nums; }
.console-actions { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 12px; }
.console-actions .btn { flex: 0 0 auto; }
.text-warn { color: var(--yard-orange) !important; }
.text-danger { color: var(--yard-red) !important; }
.text-pass { color: var(--yard-green) !important; }
.result-strip { margin-top: 12px; padding: 10px 11px; border: 1px solid var(--yard-line); border-left: 3px solid var(--yard-green); background: var(--yard-surface-alt); }
.result-strip--blocked { border-left-color: var(--yard-orange); }
.result-strip strong { display: block; font-size: var(--text-sm); }
.result-strip span { font-size: var(--text-xs); }
.result-strip small { display: block; margin-top: 2px; font-size: var(--text-xs); color: var(--yard-muted); }
.result-bar { display: flex; height: 6px; overflow: hidden; background: var(--yard-surface-sunk); }
.result-bar__pass { background: var(--yard-green); transition: width .3s ease; }
.result-bar__block { background: var(--yard-orange); transition: width .3s ease; }
.result-legend { display: flex; flex-wrap: wrap; align-items: center; gap: 10px; margin-top: 7px; font-size: var(--text-xs); color: var(--yard-muted); }
.result-legend span { display: inline-flex; align-items: center; gap: 5px; }
.result-legend b { margin-left: auto; font-family: var(--font-mono); color: var(--yard-ink); }
.result-legend .dot { width: 5px; height: 5px; border-radius: 1px; }
.dot--pass { background: var(--yard-green); }
.dot--block { background: var(--yard-orange); }
.cb-states { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 1px; margin-top: 12px; border: 1px solid var(--yard-line); background: var(--yard-line); }
.cb-state { display: grid; gap: 1px; padding: 8px 10px; background: var(--yard-surface); }
.cb-state span { font-size: 10px; font-weight: 600; letter-spacing: .06em; text-transform: uppercase; color: var(--yard-muted); }
.cb-state b { font-size: var(--text-xs); color: var(--yard-faint); }
.cb-state.is-active { background: var(--yard-surface-alt); box-shadow: inset 0 -3px 0 var(--yard-ink); }
.cb-state.is-active span { color: var(--yard-ink); }
.cb-state.is-active b { color: var(--yard-ink); }
.rule-chips { display: flex; flex-wrap: wrap; gap: 5px; margin-top: 10px; }
.rule-chips span { padding: 3px 6px; border: 1px solid var(--yard-line); background: var(--yard-surface); font-size: var(--text-xs); color: var(--yard-muted); }
.rule-chips b { font-family: var(--font-mono); color: var(--yard-ink); font-weight: 500; }
.console-hint { margin: 10px 0 0; font-size: var(--text-xs); line-height: 1.5; color: var(--yard-muted); }
.segmented { display: flex; margin-top: 10px; border: 1px solid var(--yard-line-strong); }
.segmented button { flex: 1; min-height: 30px; border: 0; border-right: 1px solid var(--yard-line); background: var(--yard-surface); color: var(--yard-ink-soft); font-size: var(--text-xs); font-weight: 600; letter-spacing: .04em; text-transform: uppercase; cursor: pointer; }
.segmented button:last-child { border-right: 0; }
.segmented button.is-active { background: var(--yard-yellow); color: var(--yard-ink); }
.transition-log { margin-top: 10px; padding-top: 9px; border-top: 1px solid var(--yard-line); }
.transition-row { display: flex; align-items: center; gap: 8px; padding: 4px 0; font-size: var(--text-xs); }
.transition-row i { width: 5px; height: 5px; background: var(--yard-teal); }
.transition-row small { color: var(--yard-muted); font-family: var(--font-mono); }
.chaos-mark { display: grid; place-items: center; width: 34px; height: 34px; flex: 0 0 auto; border: 1px solid var(--yard-line-strong); background: var(--yard-surface-alt); color: var(--yard-muted); }
.chaos-mark svg { width: 18px; height: 18px; }
.chaos-mark.is-armed { border-color: var(--yard-red); background: var(--yard-red-soft); color: var(--yard-red); }
.reason-box { margin-top: 12px; padding: 9px 10px; border: 1px dashed var(--yard-line-strong); background: var(--yard-surface); }
.reason-box p { margin: 3px 0 0; font-size: var(--text-xs); line-height: 1.45; color: var(--yard-ink-soft); }
.result-table { margin-top: 12px; display: grid; gap: 1px; border: 1px solid var(--yard-line); background: var(--yard-line); }
.result-row { display: flex; align-items: center; gap: 9px; padding: 8px 10px; background: var(--yard-surface); font-size: var(--text-sm); }
.result-row > span:first-child { display: flex; align-items: center; gap: 7px; }
.result-row b { margin-left: auto; font-family: var(--font-mono); font-size: var(--text-xs); font-weight: 500; }
.result-row--plain { background: var(--yard-surface-alt); }
.row-index { display: grid; place-items: center; width: 17px; height: 15px; background: var(--yard-orange-soft); color: var(--yard-orange); font-family: var(--font-mono); font-style: normal; font-size: 10px; }
.row-index--pass { background: var(--yard-green-soft); color: var(--yard-green); }
.empty-box { margin-top: 12px; padding: 12px; border: 1px dashed var(--yard-line-strong); color: var(--yard-muted); font-size: var(--text-xs); line-height: 1.5; }
.cache-stats { margin-top: 10px; display: grid; gap: 1px; background: var(--yard-line); border: 1px solid var(--yard-line); }
.cache-source { margin: 10px 0 0; }
.cache-stat { display: flex; align-items: center; gap: 10px; padding: 6px 8px; background: var(--yard-surface); }
.cache-stat > span { flex: 1 1 110px; font-size: var(--text-xs); color: var(--yard-muted); overflow: hidden; text-overflow: ellipsis; }
.cache-stat > div { display: grid; text-align: right; }
.cache-stat b { font-family: var(--font-mono); font-size: var(--text-xs); font-weight: 500; }
.cache-stat small { font-size: 9px; color: var(--yard-muted); letter-spacing: .03em; text-transform: uppercase; }
.mysql-head { display: flex; flex-wrap: wrap; gap: 18px; margin-bottom: 10px; }
.mysql-head b { display: block; margin-top: 2px; font-size: var(--text-sm); font-weight: 500; }
.schema-table { margin-top: 10px; border: 1px solid var(--yard-line); }
.schema-row { display: grid; grid-template-columns: minmax(110px, 1.2fr) minmax(110px, 1.4fr) 60px 70px 80px; gap: 8px; align-items: center; padding: 6px 9px; border-bottom: 1px solid var(--yard-line); font-size: var(--text-xs); }
.schema-row:last-child { border-bottom: 0; }
.schema-row--head { background: var(--yard-surface-alt); font-size: 9px; font-weight: 600; letter-spacing: .06em; text-transform: uppercase; color: var(--yard-muted); }
.schema-row .num { text-align: right; font-family: var(--font-mono); }
.config-live { padding: 9px 10px; border: 1px solid var(--yard-line); border-left: 3px solid var(--yard-teal); background: var(--yard-surface-alt); }
.config-live p { margin: 4px 0 2px; font-size: var(--text-sm); line-height: 1.45; }
.config-live small { color: var(--yard-muted); font-size: var(--text-xs); }
.config-form { display: grid; gap: 8px; margin: 10px 0; }
.config-form__row { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 7px; }
.publish-result { margin-top: 9px; padding: 8px 10px; border: 1px solid var(--yard-green); background: var(--yard-green-soft); }
.publish-result--warn { border-color: var(--yard-orange); background: var(--yard-orange-soft); }
.publish-result strong { display: block; font-size: var(--text-xs); color: var(--yard-green); text-transform: uppercase; letter-spacing: .05em; }
.publish-result--warn strong { color: var(--yard-orange); }
.publish-result span { display: block; margin-top: 2px; font-size: 10px; color: var(--yard-muted); }
.publish-result p { margin: 4px 0 0; line-height: 1.45; color: var(--yard-muted); }
.lab-foot { margin: 0; font-family: var(--font-mono); font-size: 10px; line-height: 1.5; color: var(--yard-muted); }
.registry { overflow: hidden; }
.registry-grid { display: grid; grid-template-columns: minmax(0, 1.2fr) minmax(0, 0.8fr); }
.registry-services { padding: 6px 16px 14px; border-right: 1px solid var(--yard-line); }
.registry-routes { padding: 6px 16px 14px; }
.service-row { display: flex; align-items: center; gap: 12px; padding: 9px 2px; border-bottom: 1px solid var(--yard-line); flex-wrap: wrap; }
.service-row:last-child { border-bottom: 0; }
.service-row__id { display: flex; align-items: flex-start; gap: 8px; min-width: 240px; }
.service-row__id strong { display: block; font-size: var(--text-sm); font-weight: 500; }
.service-row__id small { display: block; margin-top: 1px; font-size: var(--text-xs); color: var(--yard-muted); }
.dep-chips { display: flex; flex-wrap: wrap; align-items: center; gap: 4px; margin-top: 4px; }
.dep-label { font-size: 9px; letter-spacing: .05em; text-transform: uppercase; color: var(--yard-muted); }
.dep-chip { padding: 1px 4px; border: 1px solid var(--yard-line); background: var(--yard-surface-alt); font-size: 9px; color: var(--yard-ink-soft); }
.service-row__instances { display: flex; flex-wrap: wrap; gap: 4px; margin-left: auto; }
.instance-chip { display: inline-flex; align-items: center; gap: 4px; padding: 3px 6px; border: 1px solid var(--yard-green); background: var(--yard-green-soft); color: var(--yard-green); font-family: var(--font-mono); font-size: 10px; }
.instance-chip i { width: 4px; height: 4px; background: var(--yard-green); }
.route-row { padding: 8px 0; border-bottom: 1px solid var(--yard-line); }
.route-row:last-child { border-bottom: 0; }
.route-row__top { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.route-row__top strong { font-size: var(--text-xs); font-weight: 600; }
.route-row p { margin: 3px 0 0; font-size: 10px; line-height: 1.45; color: var(--yard-muted); word-break: break-all; }
.pad { padding: 12px 2px; }
@media (max-width: 1240px) {
  .gov-kpis { grid-template-columns: repeat(3, minmax(0, 1fr)); }
  .metric-grid--4 { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 1100px) {
  .lab-grid { grid-template-columns: 1fr; }
  .registry-grid { grid-template-columns: 1fr; }
  .registry-services { border-right: 0; border-bottom: 1px solid var(--yard-line); }
}
@media (max-width: 720px) {
  .gov-kpis { grid-template-columns: 1fr 1fr; }
  .config-form__row { grid-template-columns: 1fr; }
  .translate-form { grid-template-columns: 1fr; }
  .schema-row { grid-template-columns: minmax(90px, 1.2fr) 60px 70px 70px; }
  .schema-row > span:nth-child(2) { display: none; }
  .service-row__instances { margin-left: 0; }
  .segmented { flex-wrap: wrap; }
  .segmented button { flex: 1 1 45%; }
}
</style>
