<script setup>
import { computed, nextTick, onMounted, onUnmounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import AppShell from '../components/AppShell.vue'
import KpiCard from '../components/KpiCard.vue'
import StatusBadge from '../components/StatusBadge.vue'
import Modal from '../components/Modal.vue'
import EmptyState from '../components/EmptyState.vue'
import { api } from '../api/client'
import { pushToast } from '../composables/useToast'
import { formatTime, intlLocale } from '../i18n'
import { specTypeLabel } from '../specs'

const { t } = useI18n()
const dashboard = ref(null)
const containers = ref([])
const drivers = ref([])
const orders = ref([])
const customs = ref([])
const auditEvents = ref([])
const auditError = ref('')
const loading = ref(true)
const refreshing = ref(false)
const error = ref('')
const lastUpdated = ref(null)
const autoRefresh = ref(true)
let refreshTimer

const containerFilter = reactive({ status: 'ALL', keyword: '' })
const driverFilter = ref('ALL')
const orderFilter = ref('ALL')

const dispatchOpen = ref(false)
const dispatchLoading = ref(false)
const dispatchStep = ref('form')
const dispatchError = ref('')
const dispatchResult = ref(null)
const availableContainers = ref([])
const availableDrivers = ref([])
const dispatchForm = reactive({
  containerNo: '',
  driverCode: '',
  destination: '',
  consignee: '',
  distanceKm: 32,
  priority: 'NORMAL',
  requiredClearance: 1.2,
  remarks: ''
})

const detailOpen = ref(false)
const detailLoading = ref(false)
const orderDetail = ref(null)
const selectedOrder = ref(null)

const cancelOpen = ref(false)
const cancelTarget = ref(null)
const cancelReason = ref('')
const cancelling = ref(false)

const containerStats = computed(() => dashboard.value?.containerStats || {})
const driverStats = computed(() => dashboard.value?.driverStats || {})
const dispatchStats = computed(() => dashboard.value?.dispatchStats || {})
const customsByContainer = computed(() => Object.fromEntries((customs.value || []).map((item) => [item.containerNo, item])))

function customsStatus(containerNo) {
  return customsByContainer.value[containerNo]?.status || ''
}

const kpis = computed(() => [
  {
    label: t('kpiYardInventory'),
    value: formatNumber(containerStats.value.total),
    hint: t('kpiInventoryHint', { inYard: formatNumber(containerStats.value.inYard), capacity: formatNumber(containerStats.value.capacity) }),
    tone: 'teal',
    icon: 'box',
    bars: [42, 51, 46, 63, 58, 71, 66, 80]
  },
  {
    label: t('kpiYardUtilization'),
    value: `${Number(containerStats.value.utilizationPct || 0).toFixed(1)}%`,
    hint: t('kpiUtilizationHint', { dispatched: formatNumber(containerStats.value.dispatched), maintenance: formatNumber(containerStats.value.maintenance) }),
    tone: 'amber',
    icon: 'gauge',
    bars: [28, 38, 34, 47, 55, 52, 68, 72]
  },
  {
    label: t('kpiDriversAvailable'),
    value: formatNumber(driverStats.value.available),
    hint: t('kpiDriversHint', { onTrip: formatNumber(driverStats.value.onTrip), expired: formatNumber(driverStats.value.qualificationExpired) }),
    tone: 'blue',
    icon: 'truck',
    bars: [61, 58, 66, 54, 72, 69, 78, 74]
  },
  {
    label: t('kpiActiveDispatch'),
    value: formatNumber(dispatchStats.value.confirmed),
    hint: t('kpiDispatchHint', { today: formatNumber(dispatchStats.value.todayCount), completed: formatNumber(dispatchStats.value.completed) }),
    tone: 'coral',
    icon: 'route',
    bars: [22, 34, 30, 48, 42, 61, 56, 67]
  }
])

const filteredContainers = computed(() => {
  const keyword = containerFilter.keyword.trim().toLowerCase()
  return containers.value.filter((item) => {
    const statusOk = containerFilter.status === 'ALL' || item.status === containerFilter.status
    const keywordOk = !keyword || [item.containerNo, item.yardBay, item.owner, item.bookingNo]
      .filter(Boolean).some((value) => String(value).toLowerCase().includes(keyword))
    return statusOk && keywordOk
  })
})

const filteredDrivers = computed(() =>
  drivers.value.filter((driver) => driverFilter.value === 'ALL' || driver.status === driverFilter.value)
)

const filteredOrders = computed(() =>
  orders.value.filter((order) => orderFilter.value === 'ALL' || order.status === orderFilter.value)
)

const selectedContainer = computed(() =>
  availableContainers.value.find((item) => item.containerNo === dispatchForm.containerNo)
)
const selectedDriver = computed(() =>
  availableDrivers.value.find((item) => item.driverCode === dispatchForm.driverCode)
)

const feePreview = computed(() => {
  const distance = Number(dispatchForm.distanceKm) || 0
  const multiplier = dispatchForm.priority === 'URGENT' ? 1.5 : dispatchForm.priority === 'HIGH' ? 1 : 0
  const fee = 220 + distance * 7.5 + 120 * multiplier
  return formatMoney(fee)
})

const canSubmit = computed(() =>
  dispatchForm.containerNo && dispatchForm.driverCode && dispatchForm.destination.trim()
  && dispatchForm.consignee.trim() && Number(dispatchForm.distanceKm) > 0
)

function formatNumber(value) {
  if (value === null || value === undefined || Number.isNaN(Number(value))) return '—'
  return new Intl.NumberFormat(intlLocale()).format(Number(value))
}
function formatMoney(value) {
  if (value === null || value === undefined) return '—'
  return new Intl.NumberFormat(intlLocale(), { style: 'currency', currency: 'CNY', maximumFractionDigits: 2 }).format(Number(value))
}
function formatWeight(value) {
  if (value === null || value === undefined) return '—'
  return `${(Number(value) / 1000).toFixed(1)} t`
}
function formatDate(value) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return date.toLocaleString(intlLocale(), { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' })
}
function expiryState(driver) {
  if (!driver.qualificationExpiry) return { text: t('noExpiry'), tone: 'warn' }
  const expiry = new Date(`${driver.qualificationExpiry}T00:00:00`)
  const days = Math.ceil((expiry.getTime() - Date.now()) / 86400000)
  if (days < 0) return { text: t('expiredDaysAgo', { days: Math.abs(days) }), tone: 'bad' }
  if (days <= 45) return { text: t('expiresInDays', { days }), tone: 'warn' }
  return { text: t('validUntil', { date: driver.qualificationExpiry }), tone: 'ok' }
}
function loadTone(driver) {
  const pct = driver.maxLoads ? (driver.activeLoads / driver.maxLoads) * 100 : 0
  return pct >= 100 ? 'full' : pct > 0 ? 'partial' : 'empty'
}

async function loadAll({ silent = false } = {}) {
  if (!silent) refreshing.value = true
  const results = await Promise.allSettled([
    api.dashboard(),
    api.containers(),
    api.drivers(),
    api.orders({ page: 1, size: 30 }),
    api.customs(),
    api.auditEvents({ limit: 8 })
  ])
  const [dashboardResult, containerResult, driverResult, orderResult, customsResult, auditResult] = results
  let dashboardFailed = false
  if (dashboardResult.status === 'fulfilled') {
    dashboard.value = dashboardResult.value
  } else {
    dashboardFailed = true
    error.value = dashboardResult.reason?.status === 0
      ? ''
      : dashboardResult.reason?.message || t('dashboardAggregationFailed')
  }
  if (containerResult.status === 'fulfilled') containers.value = containerResult.value || []
  if (driverResult.status === 'fulfilled') drivers.value = driverResult.value || []
  if (orderResult.status === 'fulfilled') orders.value = orderResult.value?.records || []
  if (customsResult.status === 'fulfilled') customs.value = customsResult.value || []
  if (auditResult.status === 'fulfilled') {
    auditEvents.value = auditResult.value || []
    auditError.value = ''
  } else {
    auditError.value = auditResult.reason?.message || t('auditUnavailable')
  }
  if (!dashboardFailed) error.value = ''
  lastUpdated.value = new Date()
  loading.value = false
  refreshing.value = false
  if (silent) return
  const failures = results.filter((result) => result.status === 'rejected')
  if (failures.length > 0 && !dashboardFailed) {
    pushToast({
      type: 'warning',
      title: t('toastPartialRefresh'),
      message: t('toastPartialRefreshMessage', { count: failures.length })
    })
  }
}

async function loadAvailable() {
  const [containerResult, driverResult] = await Promise.allSettled([api.availableContainers(), api.availableDrivers()])
  if (containerResult.status === 'fulfilled') availableContainers.value = containerResult.value || []
  if (driverResult.status === 'fulfilled') availableDrivers.value = driverResult.value || []
}

async function openDispatch(containerNo = '') {
  dispatchStep.value = 'form'
  dispatchResult.value = null
  dispatchError.value = ''
  dispatchForm.containerNo = containerNo || ''
  dispatchForm.driverCode = ''
  dispatchForm.destination = ''
  dispatchForm.consignee = ''
  dispatchForm.distanceKm = 32
  dispatchForm.priority = 'NORMAL'
  dispatchForm.requiredClearance = 1.2
  dispatchForm.remarks = ''
  dispatchOpen.value = true
  await loadAvailable()
  if (availableContainers.value.length === 1) dispatchForm.containerNo = availableContainers.value[0].containerNo
}

async function submitDispatch() {
  if (!canSubmit.value || dispatchLoading.value) return
  dispatchError.value = ''
  dispatchLoading.value = true
  try {
    const result = await api.createDispatch({
      containerNo: dispatchForm.containerNo,
      driverCode: dispatchForm.driverCode,
      destination: dispatchForm.destination.trim(),
      consignee: dispatchForm.consignee.trim(),
      distanceKm: Number(dispatchForm.distanceKm),
      priority: dispatchForm.priority,
      requiredClearance: Number(dispatchForm.requiredClearance),
      remarks: dispatchForm.remarks.trim()
    })
    dispatchResult.value = result
    dispatchStep.value = 'result'
    pushToast({
      type: 'success',
      title: t('toastDispatchConfirmed', { orderNo: result.order.orderNo }),
      message: t('toastDispatchConfirmedMessage', { containerNo: result.container.containerNo, driver: result.driver.name, elapsed: result.elapsedMs })
    })
    await Promise.allSettled([loadAll({ silent: true }), loadAvailable()])
  } catch (ex) {
    dispatchError.value = ex.message || t('dispatchFailed')
    // Keep the rejection visible: the form can be taller than the modal body.
    await nextTick()
    document.querySelector('.modal__body')?.scrollTo({ top: 0, behavior: 'smooth' })
  } finally {
    dispatchLoading.value = false
  }
}

function closeDispatch() {
  dispatchOpen.value = false
}

async function openOrder(order) {
  selectedOrder.value = order
  detailOpen.value = true
  detailLoading.value = true
  orderDetail.value = { order }
  try {
    orderDetail.value = await api.order(order.orderNo)
  } catch (ex) {
    pushToast({ type: 'warning', title: t('toastLiveDetailUnavailable'), message: ex.message })
  } finally {
    detailLoading.value = false
  }
}

async function complete(order) {
  try {
    await api.completeOrder(order.orderNo)
    pushToast({ type: 'success', title: t('toastOrderCompleted', { orderNo: order.orderNo }), message: t('toastOrderCompletedMessage') })
    if (detailOpen.value) detailOpen.value = false
    await loadAll({ silent: true })
  } catch (ex) {
    pushToast({ type: 'error', title: t('toastCompletionRejected'), message: ex.message })
  }
}

function askCancel(order) {
  cancelTarget.value = order
  cancelReason.value = ''
  cancelOpen.value = true
}

async function confirmCancel() {
  if (!cancelTarget.value || cancelling.value) return
  cancelling.value = true
  try {
    await api.cancelOrder(cancelTarget.value.orderNo, cancelReason.value || t('cancelledByOperator'))
    pushToast({ type: 'success', title: t('toastOrderCancelled'), message: t('toastOrderCancelledMessage') })
    cancelOpen.value = false
    detailOpen.value = false
    await loadAll({ silent: true })
  } catch (ex) {
    pushToast({ type: 'error', title: t('toastCancellationRejected'), message: ex.message })
  } finally {
    cancelling.value = false
  }
}

onMounted(async () => {
  await loadAll()
  refreshTimer = window.setInterval(() => {
    if (autoRefresh.value && !dispatchOpen.value && !detailOpen.value && document.visibilityState === 'visible') {
      loadAll({ silent: true })
    }
  }, 30000)
})
onUnmounted(() => window.clearInterval(refreshTimer))
</script>

<template>
  <AppShell>
    <div class="page ops">
      <section class="page-head">
        <div class="page-head__copy">
          <p class="eyebrow">{{ $t('berth7NingboBeilunYard') }}</p>
          <h2>{{ $t('liveYardOperations') }}</h2>
          <p>{{ $t('monitorContainerInventoryDriverReadinessAndTheGate') }}</p>
        </div>
        <div class="page-head__actions">
          <label class="switch">
            <input v-model="autoRefresh" type="checkbox" />
            <span class="switch__track"></span>
            {{ $t('autoRefresh') }}
          </label>
          <button class="btn btn--ghost" type="button" :class="{ 'is-loading': refreshing }" @click="loadAll()">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M20 11a8 8 0 1 0-2.3 5.7M20 5v6h-6" /></svg>
            {{ $t('refresh') }}
          </button>
          <button class="btn btn--primary" type="button" @click="openDispatch()">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M12 5v14M5 12h14" /></svg>
            {{ $t('createDispatchOrder') }}
          </button>
        </div>
      </section>

      <div v-if="error" class="error-banner">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><path d="M12 8v5m0 3h.01M10.3 3.9 2.6 17.2A2 2 0 0 0 4.3 20h15.4a2 2 0 0 0 1.7-2.8L13.7 3.9a2 2 0 0 0-3.4 0Z" /></svg>
        <div><strong>{{ $t('aggregationUnavailable') }}</strong><p>{{ error }}</p></div>
        <button class="btn btn--sm btn--ghost" style="margin-left:auto" type="button" @click="loadAll()">{{ $t('retry') }}</button>
      </div>

      <section class="kpi-grid">
        <KpiCard v-for="kpi in kpis" :key="kpi.label" v-bind="kpi" :loading="loading" />
      </section>

      <section class="ops-strip">
        <div>
          <span class="ops-strip__label">{{ $t('dispatchedBoxes') }}</span>
          <b>{{ formatNumber(containerStats.dispatched) }}</b>
          <small>{{ $t('gateOutCompleted') }}</small>
        </div>
        <div>
          <span class="ops-strip__label">{{ $t('driverCapacity') }}</span>
          <b>{{ formatNumber(driverStats.activeLoads) }} / {{ formatNumber(driverStats.totalCapacity) }}</b>
          <small>{{ $t('activeLoadsClaimed') }}</small>
        </div>
        <div>
          <span class="ops-strip__label">{{ $t('dispatchRevenue') }}</span>
          <b>{{ formatMoney(dispatchStats.totalFee) }}</b>
          <small>{{ $t('acrossOrders', { count: formatNumber(dispatchStats.total) }) }}</small>
        </div>
        <div>
          <span class="ops-strip__label">{{ $t('lastSync') }}</span>
          <b class="ops-strip__time">{{ lastUpdated ? formatTime(lastUpdated) : '—' }}</b>
          <small>{{ $t('dispatchPort') }} <span class="port-chip port-chip--teal">8083</span></small>
        </div>
      </section>

      <div class="ops-layout">
        <section class="panel inventory">
          <header class="panel__head">
            <div>
              <h3>{{ $t('yardInventory') }}</h3>
              <p>{{ $t('containersShown', { shown: filteredContainers.length, total: containers.length }) }}</p>
            </div>
            <div class="panel__head-actions">
              <span class="tag tag--teal">{{ $t('dispatchableCount', { count: formatNumber(containerStats.availableForDispatch) }) }}</span>
            </div>
          </header>
          <div class="table-toolbar">
            <div class="searchbox">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round"><circle cx="11" cy="11" r="7" /><path d="m16.5 16.5 4 4" /></svg>
              <input v-model="containerFilter.keyword" class="input" type="search" :placeholder="$t('searchContainerBayOwner')" />
            </div>
            <select v-model="containerFilter.status" class="select">
              <option value="ALL">{{ $t('allStatuses') }}</option>
              <option value="IN_YARD">{{ $t('inYard') }}</option>
              <option value="RESERVED">{{ $t('reserved') }}</option>
              <option value="DISPATCHED">{{ $t('dispatched') }}</option>
              <option value="MAINTENANCE">{{ $t('maintenance') }}</option>
            </select>
            <div class="table-toolbar__spacer"></div>
            <span class="tiny muted">{{ loading ? $t('loading') : $t('clickRowToDispatch') }}</span>
          </div>
          <div v-if="loading" class="table-skeleton">
            <div v-for="n in 6" :key="n" class="skeleton-line"></div>
          </div>
          <div v-else-if="filteredContainers.length === 0" class="panel__body">
            <EmptyState :title="$t('noContainersMatch')" :message="$t('tryADifferentStatusClearTheSearchOr')" />
          </div>
          <div v-else class="table-wrap">
            <table class="data-table">
              <thead>
                <tr>
                  <th>{{ $t('container') }}</th>
                  <th>{{ $t('spec') }}</th>
                  <th>{{ $t('weight') }}</th>
                  <th>{{ $t('bay') }}</th>
                  <th>{{ $t('clearance') }}</th>
                  <th>{{ $t('customs') }}</th>
                  <th>{{ $t('status') }}</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="item in filteredContainers" :key="item.containerNo" @click="item.status === 'IN_YARD' && openDispatch(item.containerNo)">
                  <td>
                    <span class="cell-main mono">{{ item.containerNo }}</span>
                    <span class="cell-sub">{{ item.owner || '—' }} · {{ item.bookingNo || $t('noBooking') }}</span>
                  </td>
                  <td><span class="cell-main">{{ item.size }}</span><span class="cell-sub">{{ specTypeLabel(item.type) }}</span></td>
                  <td>
                    <span class="num">{{ formatWeight(item.weightKg) }}</span>
                    <span class="cell-sub">{{ $t('maxWeight', { weight: formatWeight(item.maxWeightKg) }) }}</span>
                  </td>
                  <td><span class="tag">{{ item.yardBay }}</span></td>
                  <td><span class="num" :class="{ 'text-coral': Number(item.clearanceMeters) < 1.2 }">{{ Number(item.clearanceMeters || 0).toFixed(2) }} m</span></td>
                  <td>
                    <StatusBadge v-if="customsStatus(item.containerNo)" :status="customsStatus(item.containerNo)" />
                    <span v-else class="tiny muted">{{ $t('customsNotFiled') }}</span>
                  </td>
                  <td><StatusBadge :status="item.status" /></td>
                  <td class="cell-action">
                    <button v-if="item.status === 'IN_YARD'" class="btn btn--sm btn--soft" type="button" @click.stop="openDispatch(item.containerNo)">{{ $t('dispatch') }}</button>
                    <span v-else class="tiny muted">—</span>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </section>

        <aside class="panel roster">
          <header class="panel__head">
            <div><h3>{{ $t('driverRoster') }}</h3><p>{{ $t('driversReadyOnTrip', { ready: formatNumber(driverStats.available), onTrip: formatNumber(driverStats.onTrip) }) }}</p></div>
            <div class="panel__head-actions">
              <select v-model="driverFilter" class="select select--compact">
                <option value="ALL">{{ $t('all') }}</option>
                <option value="AVAILABLE">{{ $t('available') }}</option>
                <option value="ON_TRIP">{{ $t('onTrip') }}</option>
                <option value="OFF_DUTY">{{ $t('offDuty') }}</option>
                <option value="SUSPENDED">{{ $t('suspended') }}</option>
              </select>
            </div>
          </header>
          <div class="roster__list">
            <article v-for="driver in filteredDrivers" :key="driver.driverCode" class="driver-card" :class="`driver-card--${driver.status.toLowerCase()}`">
              <div class="driver-card__top">
                <span class="driver-avatar">{{ driver.name.split(' ').map((p) => p[0]).join('').slice(0, 2) }}</span>
                <div class="driver-card__identity">
                  <strong>{{ driver.name }}</strong>
                  <small>{{ driver.driverCode }} · {{ driver.licenseClass }}</small>
                </div>
                <StatusBadge :status="driver.status" />
              </div>
              <div class="driver-card__truck">
                <span class="mono">{{ driver.truckPlate }}</span>
                <small>{{ driver.truckType }}</small>
              </div>
              <div class="driver-card__load">
                <div class="driver-card__load-head">
                  <span>{{ $t('activeLoads') }}</span>
                  <b>{{ driver.activeLoads }} / {{ driver.maxLoads }}</b>
                </div>
                <div class="progress" :class="`progress--${loadTone(driver) === 'full' ? 'amber' : 'blue'}`">
                  <i :style="{ width: `${driver.maxLoads ? Math.min(100, (driver.activeLoads / driver.maxLoads) * 100) : 0}%` }"></i>
                </div>
              </div>
              <div class="driver-card__foot">
                <span class="driver-expiry" :class="`driver-expiry--${expiryState(driver).tone}`">{{ expiryState(driver).text }}</span>
                <span class="driver-rating">★ {{ driver.rating }}</span>
              </div>
            </article>
            <EmptyState v-if="!loading && filteredDrivers.length === 0" :title="$t('noDriversInThisState')" :message="$t('switchTheRosterFilterToSeeTheFull')" />
          </div>
        </aside>
      </div>

      <section class="panel orders">
        <header class="panel__head">
          <div><h3>{{ $t('dispatchOrders') }}</h3><p>{{ $t('closedLoopGateOutRecordsWithContainerAnd') }}</p></div>
          <div class="panel__head-actions">
            <select v-model="orderFilter" class="select select--compact">
              <option value="ALL">{{ $t('allOrders') }}</option>
              <option value="CONFIRMED">{{ $t('confirmed') }}</option>
              <option value="COMPLETED">{{ $t('completed') }}</option>
              <option value="CANCELLED">{{ $t('cancelled') }}</option>
            </select>
            <button class="btn btn--sm btn--ghost" type="button" @click="openDispatch()">{{ $t('newOrder') }}</button>
          </div>
        </header>
        <div v-if="loading" class="table-skeleton table-skeleton--short">
          <div v-for="n in 4" :key="n" class="skeleton-line"></div>
        </div>
        <div v-else-if="filteredOrders.length === 0" class="panel__body">
          <EmptyState :title="$t('noDispatchOrdersYet')" :message="$t('createAnOrderFromAnInYardContainer')">
            <button class="btn btn--primary btn--sm" type="button" @click="openDispatch()">{{ $t('createTheFirstOrder') }}</button>
          </EmptyState>
        </div>
        <div v-else class="table-wrap">
          <table class="data-table">
            <thead>
              <tr>
                <th>{{ $t('order') }}</th>
                <th>{{ $t('container') }}</th>
                <th>{{ $t('driverTruck') }}</th>
                <th>{{ $t('route') }}</th>
                <th>{{ $t('fee') }}</th>
                <th>{{ $t('ports') }}</th>
                <th>{{ $t('status') }}</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="order in filteredOrders" :key="order.orderNo" @click="openOrder(order)">
                <td>
                  <span class="cell-main mono">{{ order.orderNo }}</span>
                  <span class="cell-sub">{{ formatDate(order.createdAt) }} · {{ order.createdBy }}</span>
                </td>
                <td><span class="cell-main mono">{{ order.containerNo }}</span><span class="cell-sub">{{ $t('prioritySuffix', { priority: order.priority }) }}</span></td>
                <td><span class="cell-main">{{ order.driverCode }}</span><span class="cell-sub mono">{{ order.truckPlate }}</span></td>
                <td><span class="cell-main">{{ order.destination }}</span><span class="cell-sub">{{ $t('routeMeta', { consignee: order.consignee, distance: order.distanceKm }) }}</span></td>
                <td><span class="num">{{ formatMoney(order.fee) }}</span></td>
                <td>
                  <div class="port-stack">
                    <span class="port-chip port-chip--teal">{{ order.containerServicePort }}</span>
                    <span class="port-chip port-chip--amber">{{ order.driverServicePort }}</span>
                  </div>
                </td>
                <td><StatusBadge :status="order.status" /></td>
                <td class="cell-action">
                  <button v-if="order.status === 'CONFIRMED'" class="btn btn--sm btn--ghost" type="button" @click.stop="complete(order)">{{ $t('complete') }}</button>
                  <button v-if="order.status === 'CONFIRMED'" class="btn btn--sm btn--danger" type="button" @click.stop="askCancel(order)">{{ $t('cancel') }}</button>
                  <span v-if="order.status !== 'CONFIRMED'" class="tiny muted">{{ $t('view') }}</span>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>

      <section class="panel audit">
        <header class="panel__head">
          <div>
            <h3>{{ $t('auditTrail') }}</h3>
            <p>{{ $t('auditTrailHint', { count: auditEvents.length }) }}</p>
          </div>
          <div class="panel__head-actions">
            <span class="port-chip port-chip--teal">8088</span>
            <span class="tiny muted">{{ $t('auditAppendOnly') }}</span>
          </div>
        </header>
        <div v-if="auditError" class="panel__body">
          <EmptyState :title="$t('auditUnavailable')" :message="auditError" />
        </div>
        <div v-else-if="auditEvents.length === 0" class="panel__body">
          <EmptyState :title="$t('auditEmptyTitle')" :message="$t('auditEmptyMessage')" />
        </div>
        <div v-else class="table-wrap">
          <table class="data-table">
            <thead>
              <tr>
                <th>{{ $t('auditTime') }}</th>
                <th>{{ $t('auditActor') }}</th>
                <th>{{ $t('auditAction') }}</th>
                <th>{{ $t('auditEntity') }}</th>
                <th>{{ $t('auditResult') }}</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="event in auditEvents" :key="event.eventNo">
                <td>
                  <span class="cell-main mono">{{ formatTime(event.createdAt) }}</span>
                  <span class="cell-sub mono">{{ event.eventNo }}</span>
                </td>
                <td><span class="cell-main">{{ event.actor }}</span><span class="cell-sub">{{ event.source }}</span></td>
                <td><span class="tag">{{ event.action }}</span></td>
                <td>
                  <span class="cell-main mono">{{ event.entityId || '—' }}</span>
                  <span class="cell-sub">{{ event.entityType || '—' }}</span>
                </td>
                <td>
                  <span class="tag" :class="event.result === 'SUCCESS' ? 'tag--teal' : 'tag--coral'">{{ event.result }}</span>
                  <span class="cell-sub">{{ event.detail || '—' }}</span>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
    </div>

    <Modal v-model="dispatchOpen" size="xl" :subtitle="$t('crossServiceClosedLoop')" :title="$t('createDispatchOrder')">
      <template v-if="dispatchStep === 'form'">
        <div class="dispatch-grid">
          <div class="dispatch-form">
            <Transition name="page">
              <div v-if="dispatchError" class="error-banner dispatch-error">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><path d="M12 8v5m0 3h.01M10.3 3.9 2.6 17.2A2 2 0 0 0 4.3 20h15.4a2 2 0 0 0 1.7-2.8L13.7 3.9a2 2 0 0 0-3.4 0Z" /></svg>
                <div><strong>{{ $t('dispatchRejected') }}</strong><p>{{ dispatchError }}</p></div>
              </div>
            </Transition>
            <div class="form-grid">
              <div class="field form-span-2">
                <label for="container-select">{{ $t('container') }} <em>{{ $t('dispatchableCount', { count: availableContainers.length }) }}</em></label>
                <select id="container-select" v-model="dispatchForm.containerNo" class="select">
                  <option value="" disabled>{{ $t('selectAnInYardContainer') }}</option>
                  <option v-for="item in availableContainers" :key="item.containerNo" :value="item.containerNo">
                    {{ item.containerNo }} · {{ item.size }} · {{ formatWeight(item.weightKg) }} · {{ item.yardBay }}
                  </option>
                </select>
                <small v-if="availableContainers.length === 0" class="field-error">{{ $t('noInYardContainersAvailableCompleteOrCancel') }}</small>
              </div>
              <div class="field form-span-2">
                <label for="driver-select">{{ $t('driver') }} <em>{{ $t('qualifiedCount', { count: availableDrivers.length }) }}</em></label>
                <select id="driver-select" v-model="dispatchForm.driverCode" class="select">
                  <option value="" disabled>{{ $t('selectAnAvailableDriver') }}</option>
                  <option v-for="driver in availableDrivers" :key="driver.driverCode" :value="driver.driverCode">
                    {{ $t('driverOption', { name: driver.name, code: driver.driverCode, plate: driver.truckPlate, loads: driver.activeLoads, max: driver.maxLoads }) }}
                  </option>
                </select>
                <small v-if="availableDrivers.length === 0" class="field-error">{{ $t('noQualifiedDriverCurrentlyHasCapacity') }}</small>
              </div>
              <div class="field">
                <label for="destination">{{ $t('destination') }}</label>
                <input id="destination" v-model="dispatchForm.destination" class="input" :placeholder="$t('eGSuzhouIndustrialPark')" />
              </div>
              <div class="field">
                <label for="consignee">{{ $t('consignee') }}</label>
                <input id="consignee" v-model="dispatchForm.consignee" class="input" :placeholder="$t('eGJiangsuLogisticsCo')" />
              </div>
              <div class="field">
                <label for="distance">{{ $t('distance') }} <em>{{ $t('km') }}</em></label>
                <input id="distance" v-model.number="dispatchForm.distanceKm" class="input" type="number" min="1" step="1" />
              </div>
              <div class="field">
                <label for="priority">{{ $t('priority') }}</label>
                <select id="priority" v-model="dispatchForm.priority" class="select">
                  <option value="NORMAL">{{ $t('normal') }}</option>
                  <option value="HIGH">{{ $t('high120') }}</option>
                  <option value="URGENT">{{ $t('urgent180') }}</option>
                </select>
              </div>
              <div class="field">
                <label for="clearance">{{ $t('requiredClearance') }} <em>{{ $t('metres') }}</em></label>
                <input id="clearance" v-model.number="dispatchForm.requiredClearance" class="input" type="number" min="0.1" step="0.1" />
              </div>
              <div class="field">
                <label>{{ $t('serviceFeePreview') }}</label>
                <div class="fee-preview">{{ feePreview }}<small>{{ $t('baseDistancePriority') }}</small></div>
              </div>
              <div class="field form-span-2">
                <label for="remarks">{{ $t('operatorRemarks') }} <em>{{ $t('optional') }}</em></label>
                <textarea id="remarks" v-model="dispatchForm.remarks" class="textarea" :placeholder="$t('sealCheckEscortRequirementGateLane')"></textarea>
              </div>
            </div>
          </div>

          <aside class="dispatch-summary">
            <p class="eyebrow">{{ $t('preFlightSummary') }}</p>
            <div v-if="selectedContainer" class="summary-block">
              <span class="summary-block__label">{{ $t('container') }}</span>
              <strong class="mono">{{ selectedContainer.containerNo }}</strong>
              <span>{{ selectedContainer.size }} · {{ specTypeLabel(selectedContainer.type) }} · {{ formatWeight(selectedContainer.weightKg) }}</span>
              <span>{{ $t('bayClearance', { bay: selectedContainer.yardBay, clearance: selectedContainer.clearanceMeters }) }}</span>
              <StatusBadge :status="selectedContainer.status" />
            </div>
            <div v-else class="summary-empty">{{ $t('selectAContainerToSeeWeightAndClearance') }}</div>
            <div v-if="selectedDriver" class="summary-block">
              <span class="summary-block__label">{{ $t('driver') }}</span>
              <strong>{{ selectedDriver.name }}</strong>
              <span class="mono">{{ selectedDriver.driverCode }} · {{ selectedDriver.truckPlate }}</span>
              <span>{{ selectedDriver.truckType }} · ★ {{ selectedDriver.rating }}</span>
              <StatusBadge :status="selectedDriver.status" />
            </div>
            <div v-else class="summary-empty">{{ $t('selectADriverToSeeQualificationAndLoad') }}</div>
            <div class="summary-flow">
              <p class="eyebrow">{{ $t('runtimeChain') }}</p>
              <ol>
                <li><span>01</span> {{ $t('gatewayJwtCheck') }} <code>8081</code></li>
                <li><span>02</span> {{ $t('driverEligibility') }} <code>8084</code></li>
                <li><span>03</span> {{ $t('containerRules') }} <code>8080/8082</code></li>
                <li><span>04</span> {{ $t('atomicStateTransitions') }} <code>H2</code></li>
                <li><span>05</span> {{ $t('aggregatedResponse') }} <code>8083</code></li>
              </ol>
            </div>
            <p class="summary-note">
              <i class="live-dot"></i>
              {{ $t('sentinelProtects') }} <span class="mono">createDispatchOrder</span>{{ $t('failuresFallBackWithoutChangingState') }}
            </p>
          </aside>
        </div>
      </template>

      <template v-else>
        <div class="dispatch-success">
          <div class="dispatch-success__hero">
            <span class="success-check">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="m5 12.5 4.2 4.2L19 7" /></svg>
            </span>
            <div>
              <p class="eyebrow">{{ $t('gateOutConfirmed') }}</p>
              <h3>{{ dispatchResult.order.orderNo }}</h3>
              <p>{{ dispatchResult.message }}</p>
            </div>
            <span class="tag tag--teal">{{ $t('roundTrip', { elapsed: dispatchResult.elapsedMs }) }}</span>
          </div>

          <div class="result-grid">
            <div class="result-card">
              <span>{{ $t('container') }}</span>
              <strong class="mono">{{ dispatchResult.container.containerNo }}</strong>
              <small>{{ $t('containerResultMeta', { size: dispatchResult.container.size, type: specTypeLabel(dispatchResult.container.type), bay: dispatchResult.container.yardBay }) }}</small>
              <StatusBadge :status="dispatchResult.container.status" />
              <span class="port-chip port-chip--teal">{{ $t('portContainer', { port: dispatchResult.containerServicePort }) }}</span>
            </div>
            <div class="result-card">
              <span>{{ $t('driver') }}</span>
              <strong>{{ dispatchResult.driver.name }}</strong>
              <small class="mono">{{ dispatchResult.driver.driverCode }} · {{ dispatchResult.driver.truckPlate }}</small>
              <StatusBadge :status="dispatchResult.driver.status" />
              <span class="port-chip port-chip--amber">{{ $t('portDriver', { port: dispatchResult.driverServicePort }) }}</span>
            </div>
            <div class="result-card">
              <span>{{ $t('route') }}</span>
              <strong>{{ dispatchResult.order.destination }}</strong>
              <small>{{ $t('routeMeta', { consignee: dispatchResult.order.consignee, distance: dispatchResult.order.distanceKm }) }}</small>
              <span class="result-fee">{{ formatMoney(dispatchResult.order.fee) }}</span>
              <span class="port-chip">{{ $t('portDispatch', { port: dispatchResult.dispatchServicePort }) }}</span>
            </div>
          </div>

          <div class="fee-breakdown">
            <div><span>{{ $t('baseFee') }}</span><b>{{ formatMoney(dispatchResult.order.baseFee) }}</b></div>
            <div><span>{{ $t('distanceKm', { distance: dispatchResult.order.distanceKm }) }}</span><b>{{ formatMoney(dispatchResult.order.distanceFee) }}</b></div>
            <div><span>{{ $t('prioritySurcharge') }}</span><b>{{ formatMoney(dispatchResult.order.prioritySurcharge) }}</b></div>
            <div class="fee-breakdown__total"><span>{{ $t('total') }}</span><b>{{ formatMoney(dispatchResult.order.fee) }}</b></div>
          </div>

          <p class="governance-note"><i class="live-dot"></i> {{ dispatchResult.governance }}</p>
        </div>
      </template>

      <template #footer>
        <template v-if="dispatchStep === 'form'">
          <button class="btn btn--ghost" type="button" @click="closeDispatch">{{ $t('cancel') }}</button>
          <button class="btn btn--primary" type="button" :class="{ 'is-loading': dispatchLoading }" :disabled="!canSubmit || dispatchLoading" @click="submitDispatch">
            {{ $t('confirmGateOut') }}
          </button>
        </template>
        <template v-else>
          <button class="btn btn--ghost" type="button" @click="dispatchStep = 'form'; dispatchResult = null; loadAvailable()">{{ $t('createAnother') }}</button>
          <button class="btn btn--primary" type="button" @click="closeDispatch">{{ $t('backToOperations') }}</button>
        </template>
      </template>
    </Modal>

    <Modal v-model="detailOpen" size="lg" :subtitle="$t('dispatchOrderDetail')" :title="selectedOrder?.orderNo || 'Order detail'">
      <div v-if="detailLoading" class="detail-loading"><span class="spinner spinner--lg"></span><p>{{ $t('aggregatingLiveContainerAndDriverState') }}</p></div>
      <div v-else-if="orderDetail" class="order-detail">
        <div class="order-detail__head">
          <StatusBadge :status="orderDetail.order.status" />
          <span class="tag">{{ $t('prioritySuffix', { priority: orderDetail.order.priority }) }}</span>
          <span class="tag">{{ $t('createdAtLabel', { date: formatDate(orderDetail.order.createdAt) }) }}</span>
          <span class="tag">{{ $t('byLabel', { user: orderDetail.order.createdBy }) }}</span>
        </div>
        <div class="order-detail__grid">
          <div class="detail-block">
            <span>{{ $t('route') }}</span>
            <strong>{{ orderDetail.order.destination }}</strong>
            <small>{{ orderDetail.order.consignee }}</small>
            <b>{{ $t('distanceValue', { distance: orderDetail.order.distanceKm }) }}</b>
          </div>
          <div class="detail-block">
            <span>{{ $t('container') }}</span>
            <strong class="mono">{{ orderDetail.order.containerNo }}</strong>
            <small v-if="orderDetail.container">{{ $t('containerResultMeta', { size: orderDetail.container.size, type: specTypeLabel(orderDetail.container.type), bay: orderDetail.container.yardBay }) }}</small>
            <StatusBadge v-if="orderDetail.container" :status="orderDetail.container.status" />
          </div>
          <div class="detail-block">
            <span>{{ $t('driver') }}</span>
            <strong>{{ orderDetail.driver?.name || orderDetail.order.driverCode }}</strong>
            <small class="mono">{{ orderDetail.order.truckPlate }}</small>
            <StatusBadge v-if="orderDetail.driver" :status="orderDetail.driver.status" />
          </div>
          <div class="detail-block">
            <span>{{ $t('serviceRouting') }}</span>
            <div class="port-stack">
              <span class="port-chip port-chip--teal">{{ $t('portContainer', { port: orderDetail.order.containerServicePort }) }}</span>
              <span class="port-chip port-chip--amber">{{ $t('portDriver', { port: orderDetail.order.driverServicePort }) }}</span>
              <span class="port-chip">{{ $t('portDispatch', { port: orderDetail.dispatchServicePort }) }}</span>
            </div>
          </div>
        </div>
        <div class="fee-breakdown">
          <div><span>{{ $t('baseFee') }}</span><b>{{ formatMoney(orderDetail.order.baseFee) }}</b></div>
          <div><span>{{ $t('distanceFee') }}</span><b>{{ formatMoney(orderDetail.order.distanceFee) }}</b></div>
          <div><span>{{ $t('priority') }}</span><b>{{ formatMoney(orderDetail.order.prioritySurcharge) }}</b></div>
          <div class="fee-breakdown__total"><span>{{ $t('total') }}</span><b>{{ formatMoney(orderDetail.order.fee) }}</b></div>
        </div>
        <div v-if="orderDetail.order.remarks" class="info-banner">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round"><path d="M12 8h.01M11 12h1v5h1" /></svg>
          <div><strong>{{ $t('operatorRemarks') }}</strong><p>{{ orderDetail.order.remarks }}</p></div>
        </div>
        <div v-if="orderDetail.order.cancelReason" class="warn-banner">
          <div><strong>{{ $t('cancellationReason') }}</strong><p>{{ orderDetail.order.cancelReason }}</p></div>
        </div>
      </div>
      <template #footer>
        <button class="btn btn--ghost" type="button" @click="detailOpen = false">{{ $t('close') }}</button>
        <button v-if="selectedOrder?.status === 'CONFIRMED'" class="btn btn--danger" type="button" @click="askCancel(selectedOrder)">{{ $t('cancelOrder') }}</button>
        <button v-if="selectedOrder?.status === 'CONFIRMED'" class="btn btn--primary" type="button" @click="complete(selectedOrder)">{{ $t('completeOrder') }}</button>
      </template>
    </Modal>

    <Modal v-model="cancelOpen" size="sm" :subtitle="$t('compensatingTransaction')" :title="$t('cancelDispatchOrder')">
      <p class="muted tiny">{{ $t('cancellingWillReleaseTheDriversActiveLoadAnd') }} <b>DISPATCHED</b> {{ $t('to') }} <b>IN_YARD</b> {{ $t('throughOpenfeignCompensationCalls') }}</p>
      <div class="field" style="margin-top: 14px">
        <label for="cancel-reason">{{ $t('reason') }} <em>{{ $t('optional') }}</em></label>
        <input id="cancel-reason" v-model="cancelReason" class="input" :placeholder="$t('customerPostponedPickup')" />
      </div>
      <p class="tiny muted" style="margin: 12px 0 0"><span class="mono">{{ cancelTarget?.orderNo }}</span> · {{ cancelTarget?.containerNo }}</p>
      <template #footer>
        <button class="btn btn--ghost" type="button" @click="cancelOpen = false">{{ $t('keepOrder') }}</button>
        <button class="btn btn--danger" type="button" :class="{ 'is-loading': cancelling }" @click="confirmCancel">{{ $t('cancelAndRelease') }}</button>
      </template>
    </Modal>
  </AppShell>
</template>

<style scoped>
.ops { gap: 20px; }
.ops-strip {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 1px;
  border: var(--border);
  border-radius: var(--radius);
  background: var(--yard-line);
  overflow: hidden;
}
.ops-strip > div {
  display: grid;
  gap: 2px;
  padding: 11px 14px;
  background: var(--yard-surface);
}
.ops-strip__label { font-size: 10px; letter-spacing: 0.08em; text-transform: uppercase; color: var(--yard-muted); font-weight: 600; }
.ops-strip b { font-family: var(--font-mono); font-size: 18px; font-weight: 600; letter-spacing: -0.01em; }
.ops-strip small { font-size: 11px; color: var(--yard-muted); }
.ops-strip__time { font-family: var(--font-mono); font-size: 15px !important; }
.ops-layout { display: grid; grid-template-columns: minmax(0, 1.65fr) minmax(300px, 0.85fr); gap: 16px; align-items: start; }
.inventory, .roster, .orders { min-width: 0; }
.text-coral { color: var(--yard-red); }
.cell-action { text-align: right; white-space: nowrap; }
.cell-action .btn + .btn { margin-left: 4px; }
.port-stack { display: flex; flex-wrap: wrap; gap: 4px; }
.table-skeleton { display: grid; gap: 9px; padding: 16px; }
.table-skeleton--short { padding: 14px 16px; }
.table-skeleton .skeleton-line:nth-child(odd) { width: 88%; }
.roster__list { display: grid; gap: 6px; padding: 10px; max-height: 610px; overflow-y: auto; }
.driver-card {
  display: grid;
  gap: 8px;
  padding: 10px;
  border: var(--border);
  border-left: 3px solid var(--yard-line-strong);
  border-radius: var(--radius);
  background: var(--yard-surface);
  transition: background var(--motion-fast), border-color var(--motion-fast);
}
.driver-card:hover { background: var(--yard-surface-alt); border-color: var(--yard-line-strong); }
.driver-card--on_trip { border-left-color: var(--yard-blue); }
.driver-card--available { border-left-color: var(--yard-green); }
.driver-card--off_duty, .driver-card--suspended { border-left-color: var(--yard-muted); }
.driver-card--suspended { border-left-color: var(--yard-red); }
.driver-card__top { display: flex; align-items: center; gap: 7px; }
.driver-avatar {
  display: grid;
  place-items: center;
  flex: 0 0 auto;
  width: 30px;
  height: 30px;
  border-radius: var(--radius);
  background: var(--yard-blue-soft);
  border: 1px solid var(--yard-blue);
  color: var(--yard-blue);
  font-family: var(--font-mono);
  font-size: 9px;
  font-weight: 600;
}
.driver-card__identity { min-width: 0; }
.driver-card__identity strong { display: block; font-size: 12px; }
.driver-card__identity small { display: block; margin-top: 1px; color: var(--yard-muted); font-family: var(--font-mono); font-size: 10px; }
.driver-card__top :deep(.badge) { margin-left: auto; }
.driver-card__truck { display: flex; align-items: center; justify-content: space-between; gap: 8px; padding: 5px 7px; border-radius: 2px; background: var(--yard-surface-alt); }
.driver-card__truck span { font-size: 11px; color: var(--yard-ink-soft); }
.driver-card__truck small { font-size: 10px; color: var(--yard-muted); text-align: right; }
.driver-card__load-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 3px; font-size: 10px; color: var(--yard-muted); }
.driver-card__load-head b { font-family: var(--font-mono); color: var(--yard-ink-soft); font-weight: 500; }
.driver-card__foot { display: flex; justify-content: space-between; gap: 8px; align-items: center; }
.driver-expiry { font-size: 10px; }
.driver-expiry--ok { color: var(--yard-muted); }
.driver-expiry--warn { color: var(--yard-orange); }
.driver-expiry--bad { color: var(--yard-red); }
.driver-rating { font-size: 10px; color: var(--yard-orange); white-space: nowrap; }
.select--compact { min-height: 31px !important; padding-top: 4px !important; padding-bottom: 4px !important; font-size: 11px !important; }
.dispatch-grid { display: grid; grid-template-columns: minmax(0, 1.38fr) minmax(240px, 0.62fr); gap: 20px; }
.dispatch-form { min-width: 0; }
.dispatch-error { margin-top: 14px; }
.summary-block {
  display: grid;
  gap: 3px;
  padding: 10px;
  margin-bottom: 8px;
  border: var(--border);
  border-radius: var(--radius);
  background: var(--yard-surface-alt);
}
.summary-block__label { font-size: 10px; letter-spacing: 0.08em; text-transform: uppercase; color: var(--yard-muted); font-weight: 600; }
.summary-block strong { font-size: 13px; }
.summary-block span:not(.summary-block__label):not(.badge):not(.port-chip) { color: var(--yard-muted); font-size: 11px; }
.summary-block .badge { justify-self: start; margin-top: 3px; }
.summary-empty { padding: 10px; margin-bottom: 8px; border: 1px dashed var(--yard-line-strong); border-radius: var(--radius); color: var(--yard-muted); font-size: 11px; line-height: 1.5; }
.summary-flow { margin-top: 14px; padding-top: 12px; border-top: var(--border); }
.summary-flow ol { display: grid; gap: 6px; padding: 0; margin: 0; list-style: none; }
.summary-flow li { display: flex; align-items: center; gap: 7px; font-size: 11px; color: var(--yard-muted); }
.summary-flow li span { display: grid; place-items: center; width: 20px; height: 18px; border-radius: 2px; background: var(--yard-surface-alt); border: var(--border); color: var(--yard-ink-soft); font-family: var(--font-mono); font-size: 9px; }
.summary-flow code { margin-left: auto; font-family: var(--font-mono); font-size: 10px; color: var(--yard-ink-soft); }
.summary-note { display: flex; gap: 6px; align-items: flex-start; margin: 13px 0 0; color: var(--yard-muted); font-size: 10px; line-height: 1.5; }
.summary-note .live-dot { margin-top: 4px; flex: 0 0 auto; }
.fee-preview { display: flex; align-items: baseline; gap: 7px; min-height: 40px; padding: 8px 10px; border: 1px solid var(--yard-line-strong); border-radius: var(--radius); background: var(--yard-yellow-soft); color: var(--yard-ink); font-family: var(--font-mono); font-size: 17px; font-weight: 600; }
.fee-preview small { color: var(--yard-muted); font-family: var(--font-body); font-size: 10px; font-weight: 400; }
.dispatch-success { display: grid; gap: 16px; }
.dispatch-success__hero { display: flex; align-items: flex-start; gap: 11px; flex-wrap: wrap; }
.success-check { display: grid; place-items: center; width: 40px; height: 40px; border-radius: var(--radius); color: var(--yard-green); background: var(--yard-green-soft); border: 1px solid var(--yard-green); }
.success-check svg { width: 21px; height: 21px; }
.dispatch-success__hero h3 { margin: 0; font-family: var(--font-mono); font-size: 18px; letter-spacing: 0.01em; }
.dispatch-success__hero p:not(.eyebrow) { margin: 3px 0 0; color: var(--yard-muted); font-size: 12px; }
.dispatch-success__hero > .tag { margin-left: auto; align-self: center; }
.result-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 8px; }
.result-card { display: grid; gap: 3px; align-content: start; padding: 11px; border: var(--border); border-radius: var(--radius); background: var(--yard-surface-alt); }
.result-card > span:first-child { font-size: 10px; letter-spacing: 0.08em; text-transform: uppercase; color: var(--yard-muted); font-weight: 600; }
.result-card strong { font-size: 13px; }
.result-card small { color: var(--yard-muted); font-size: 11px; }
.result-card .badge { justify-self: start; margin-top: 3px; }
.result-card .port-chip { justify-self: start; margin-top: 4px; }
.result-fee { color: var(--yard-ink); font-family: var(--font-mono); font-size: 15px; }
.fee-breakdown { display: grid; gap: 6px; padding: 11px 13px; border: var(--border); border-radius: var(--radius); background: var(--yard-surface-alt); }
.fee-breakdown > div { display: flex; align-items: center; justify-content: space-between; gap: 14px; font-size: 12px; color: var(--yard-muted); }
.fee-breakdown b { font-family: var(--font-mono); font-weight: 500; color: var(--yard-ink-soft); }
.fee-breakdown__total { margin-top: 2px; padding-top: 7px; border-top: var(--border); color: var(--yard-ink) !important; font-weight: 600; }
.fee-breakdown__total b { color: var(--yard-ink) !important; font-size: 15px; }
.governance-note { display: flex; align-items: center; gap: 6px; margin: 0; color: var(--yard-muted); font-family: var(--font-mono); font-size: 10px; }
.detail-loading { display: grid; place-items: center; gap: 10px; padding: 34px; color: var(--yard-muted); font-size: 12px; }
.order-detail { display: grid; gap: 14px; }
.order-detail__head { display: flex; flex-wrap: wrap; gap: 5px; }
.order-detail__grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px; }
.detail-block { display: grid; gap: 3px; align-content: start; padding: 10px; border: var(--border); border-radius: var(--radius); background: var(--yard-surface-alt); }
.detail-block > span:first-child { font-size: 10px; letter-spacing: 0.08em; text-transform: uppercase; color: var(--yard-muted); font-weight: 600; }
.detail-block strong { font-size: 13px; }
.detail-block small { color: var(--yard-muted); font-size: 11px; }
.detail-block b { color: var(--yard-ink-soft); font-family: var(--font-mono); font-size: 11px; }
.detail-block .badge { justify-self: start; margin-top: 2px; }
@media (max-width: 1280px) {
  .ops-layout { grid-template-columns: 1fr; }
  .roster__list { max-height: none; grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 1020px) {
  .ops-strip { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .dispatch-grid { grid-template-columns: 1fr; }
  .dispatch-summary { border-top: var(--border); padding-top: 12px; }
  .result-grid { grid-template-columns: 1fr; }
}
@media (max-width: 760px) {
  .roster__list { grid-template-columns: 1fr; }
  .ops-strip { grid-template-columns: 1fr; }
  .order-detail__grid { grid-template-columns: 1fr; }
  .cell-action .btn { min-height: 28px; padding: 0 8px; }
  .data-table th:nth-child(3), .data-table td:nth-child(3),
  .data-table th:nth-child(5), .data-table td:nth-child(5) { display: none; }
}
</style>
