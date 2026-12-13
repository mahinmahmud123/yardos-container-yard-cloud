<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import AppShell from '../components/AppShell.vue'
import KpiCard from '../components/KpiCard.vue'
import StatusBadge from '../components/StatusBadge.vue'
import EmptyState from '../components/EmptyState.vue'
import { api } from '../api/client'
import { pushToast } from '../composables/useToast'
import { formatCurrency, formatNumber, formatTime } from '../i18n'

const { t } = useI18n()
const charges = ref([])
const stats = ref({})
const loading = ref(true)
const refreshing = ref(false)
const error = ref('')
const lastUpdated = ref(null)
const paying = ref('')
const filter = reactive({ status: 'ALL', keyword: '' })

const statuses = ['ALL', 'PENDING', 'PAID', 'VOID']

const kpis = computed(() => [
  {
    label: t('billingKpiTotal'),
    value: formatNumber(stats.value.total || 0),
    hint: t('billingKpiTotalHint'),
    tone: 'teal',
    icon: 'wallet',
    bars: [34, 48, 41, 59, 55, 72, 64, 80]
  },
  {
    label: t('billingKpiPending'),
    value: formatNumber(stats.value.pending || 0),
    hint: formatCurrency(stats.value.pendingAmount || 0, stats.value.currency || 'CNY'),
    tone: 'amber',
    icon: 'clock',
    bars: [52, 44, 61, 48, 67, 58, 74, 63]
  },
  {
    label: t('billingKpiPaid'),
    value: formatNumber(stats.value.paid || 0),
    hint: formatCurrency(stats.value.paidAmount || 0, stats.value.currency || 'CNY'),
    tone: 'blue',
    icon: 'wallet',
    bars: [28, 39, 35, 51, 47, 63, 57, 71]
  },
  {
    label: t('billingKpiValue'),
    value: formatCurrency(stats.value.totalAmount || 0, stats.value.currency || 'CNY'),
    hint: t('billingKpiValueHint', { voided: formatNumber(stats.value.voided || 0) }),
    tone: 'coral',
    icon: 'gauge',
    bars: [45, 52, 48, 64, 59, 76, 68, 84]
  }
])

const filtered = computed(() => {
  const keyword = filter.keyword.trim().toLowerCase()
  return charges.value.filter((charge) => {
    const statusOk = filter.status === 'ALL' || charge.status === filter.status
    const keywordOk = !keyword || [charge.chargeNo, charge.orderNo, charge.containerNo, charge.driverCode]
      .filter(Boolean).some((value) => String(value).toLowerCase().includes(keyword))
    return statusOk && keywordOk
  })
})

async function load() {
  error.value = ''
  try {
    const [list, summary] = await Promise.all([api.billing(), api.billingStats()])
    charges.value = list
    stats.value = summary || {}
    lastUpdated.value = new Date()
  } catch (ex) {
    error.value = t('billingLoadFailed', { message: ex.message })
  } finally {
    loading.value = false
    refreshing.value = false
  }
}

async function refresh() {
  refreshing.value = true
  await load()
}

async function pay(charge) {
  paying.value = charge.chargeNo
  try {
    await api.payCharge(charge.chargeNo)
    pushToast(t('billingPaySuccess', { chargeNo: charge.chargeNo }), 'success')
    await load()
  } catch (ex) {
    pushToast(t('billingPayFailed', { message: ex.message }), 'error')
  } finally {
    paying.value = ''
  }
}

onMounted(load)
</script>

<template>
  <AppShell>
    <div class="page">
      <section class="page-head">
        <div class="page-head__copy">
          <h2>{{ $t('pageBilling') }}</h2>
          <p>{{ $t('billingIntro') }}</p>
        </div>
        <div class="page-head__actions">
          <span v-if="lastUpdated" class="mono page-head__stamp">{{ formatTime(lastUpdated) }}</span>
          <button class="btn btn--ghost" type="button" :class="{ 'is-loading': refreshing }" @click="refresh">
            {{ $t('billingRefresh') }}
          </button>
        </div>
      </section>

      <p v-if="error" class="alert alert--error">{{ error }}</p>

      <div class="kpi-grid">
        <KpiCard
          v-for="card in kpis"
          :key="card.label"
          :label="card.label"
          :value="card.value"
          :hint="card.hint"
          :tone="card.tone"
          :icon="card.icon"
          :bars="card.bars"
          :loading="loading"
        />
      </div>

      <section class="panel">
        <header class="panel__head">
          <div>
            <h3>{{ $t('billingLedger') }}</h3>
            <p>{{ $t('billingLedgerHint', { port: stats.instancePort || '—' }) }}</p>
          </div>
          <div class="panel__head-actions">
            <label class="field field--inline">
              <span class="sr-only">{{ $t('billingFilter') }}</span>
              <select v-model="filter.status" class="select">
                <option v-for="status in statuses" :key="status" :value="status">
                  {{ status === 'ALL' ? $t('billingFilterAll') : $t(`status${status.charAt(0)}${status.slice(1).toLowerCase()}`) }}
                </option>
              </select>
            </label>
            <label class="field field--inline">
              <span class="sr-only">{{ $t('billingSearch') }}</span>
              <input v-model="filter.keyword" class="input" type="search" :placeholder="$t('billingSearchPlaceholder')" />
            </label>
          </div>
        </header>

        <div class="table-wrap">
          <table class="data-table">
            <thead>
              <tr>
                <th>{{ $t('billingTableCharge') }}</th>
                <th>{{ $t('billingTableOrder') }}</th>
                <th>{{ $t('billingTableContainer') }}</th>
                <th>{{ $t('billingTableDriver') }}</th>
                <th class="num">{{ $t('billingTableDistance') }}</th>
                <th class="num">{{ $t('billingTableTotal') }}</th>
                <th>{{ $t('billingTableStatus') }}</th>
                <th>{{ $t('billingTableCreated') }}</th>
                <th>{{ $t('billingTableActions') }}</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="charge in filtered" :key="charge.chargeNo">
                <td><span class="cell-main mono">{{ charge.chargeNo }}</span></td>
                <td><span class="cell-main mono">{{ charge.orderNo }}</span></td>
                <td><span class="cell-main mono">{{ charge.containerNo }}</span></td>
                <td><span class="cell-main mono">{{ charge.driverCode }}</span></td>
                <td class="num">{{ formatNumber(charge.distanceKm || 0, { maximumFractionDigits: 1 }) }} km</td>
                <td class="num">{{ formatCurrency(charge.totalAmount, charge.currency) }}</td>
                <td><StatusBadge :status="charge.status" /></td>
                <td><span class="num">{{ charge.createdAt ? formatTime(charge.createdAt) : '—' }}</span></td>
                <td>
                  <button
                    v-if="charge.status === 'PENDING'"
                    class="btn btn--soft btn--sm"
                    type="button"
                    :class="{ 'is-loading': paying === charge.chargeNo }"
                    @click="pay(charge)"
                  >
                    {{ $t('billingPay') }}
                  </button>
                  <span v-else class="cell-sub">
                    {{ charge.status === 'PAID' && charge.paidAt ? formatTime(charge.paidAt) : (charge.voidReason || '—') }}
                  </span>
                </td>
              </tr>
            </tbody>
          </table>
          <EmptyState
            v-if="!loading && filtered.length === 0"
            :title="$t('billingEmptyTitle')"
            :message="$t('billingEmptyMessage')"
          />
        </div>
      </section>
    </div>
  </AppShell>
</template>
