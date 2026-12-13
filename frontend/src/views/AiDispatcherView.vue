<script setup>
import { computed, nextTick, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import AppShell from '../components/AppShell.vue'
import KpiCard from '../components/KpiCard.vue'
import StatusBadge from '../components/StatusBadge.vue'
import { api } from '../api/client'
import { pushToast } from '../composables/useToast'
import { formatCurrency, formatNumber } from '../i18n'

const { t } = useI18n()
const stats = ref({})
const tools = ref([])
const messages = ref([])
const draft = ref('')
const sending = ref(false)
const deciding = ref('')
const loading = ref(true)
const error = ref('')
const scrollBox = ref(null)

const toolKeys = {
  get_yard_summary: 'agentToolGetYardSummary',
  list_containers: 'agentToolListContainers',
  list_available_drivers: 'agentToolListDrivers',
  check_customs: 'agentToolCheckCustoms',
  estimate_charge: 'agentToolEstimateCharge',
  propose_dispatch: 'agentToolProposeDispatch',
  get_container_detail: 'agentToolContainerDetail',
  list_customs_declarations: 'agentToolCustomsList',
  list_billing_charges: 'agentToolBillingCharges',
  get_billing_stats: 'agentToolBillingStats',
  get_audit_events: 'agentToolAuditEvents'
}

function toolLabel(name) {
  return t(toolKeys[name] || 'agentToolUnknown')
}

const chargeKeys = {
  baseFee: 'agentChargeBaseFee',
  distanceFee: 'agentChargeDistanceFee',
  weightSurcharge: 'agentChargeWeightSurcharge',
  totalAmount: 'agentChargeTotalAmount',
  currency: 'agentChargeCurrency'
}

function chargeLabel(key) {
  return t(chargeKeys[key] || 'agentChargeTotalAmount')
}

const modeLabel = computed(() => (stats.value.mode === 'llm' ? t('agentModeLlm') : t('agentModeRuleBased')))

const kpis = computed(() => [
  {
    label: t('agentKpiProposals'),
    value: formatNumber(stats.value.total || 0),
    hint: t('agentKpiProposalsHint'),
    tone: 'teal',
    icon: 'spark',
    bars: [32, 46, 40, 58, 52, 68, 61, 76]
  },
  {
    label: t('agentKpiConfirmed'),
    value: formatNumber(stats.value.confirmed || 0),
    hint: t('agentKpiConfirmedHint'),
    tone: 'green',
    icon: 'check',
    bars: [28, 38, 46, 41, 55, 62, 58, 70]
  },
  {
    label: t('agentKpiTools'),
    value: formatNumber(stats.value.tools || 0),
    hint: modeLabel.value,
    tone: 'amber',
    icon: 'tools',
    bars: [44, 52, 48, 61, 57, 66, 63, 74]
  },
  {
    label: t('agentKpiModel'),
    value: stats.value.model || '-',
    hint: modeLabel.value,
    tone: 'coral',
    icon: 'spark',
    bars: [24, 30, 36, 33, 42, 39, 48, 52]
  }
])

const quickPrompts = [
  'agentPromptSummary', 'agentPromptDispatch', 'agentPromptDrivers', 'agentPromptCustoms',
  'agentPromptContainer', 'agentPromptBilling', 'agentPromptAudit', 'agentPromptCustomsList'
]

async function load() {
  error.value = ''
  try {
    const [summary, catalog] = await Promise.all([api.agentStats(), api.agentTools()])
    stats.value = summary || {}
    tools.value = catalog || []
  } catch (ex) {
    error.value = t('agentLoadFailed', { message: ex.message })
  } finally {
    loading.value = false
  }
}

async function scrollToEnd() {
  await nextTick()
  if (scrollBox.value) scrollBox.value.scrollTop = scrollBox.value.scrollHeight
}

async function send(text, displayText) {
  const message = (text ?? draft.value).trim()
  if (!message || sending.value) return
  messages.value.push({ role: 'user', text: (displayText ?? text ?? draft.value).trim() })
  draft.value = ''
  sending.value = true
  error.value = ''
  await scrollToEnd()
  try {
    const data = await api.agentChat(message)
    const reply = data.replyKey ? t(data.replyKey, data.replyArgs || {}) : data.reply
    messages.value.push({
      role: 'agent',
      text: reply,
      mode: data.mode,
      tools: data.tools || [],
      proposal: data.proposal || null
    })
  } catch (ex) {
    messages.value.push({ role: 'agent', text: t('agentChatFailed', { message: ex.message }), failed: true })
  } finally {
    sending.value = false
    await scrollToEnd()
  }
}

async function decide(proposal, decision) {
  if (!proposal || deciding.value) return
  deciding.value = proposal.proposalNo
  error.value = ''
  try {
    const result = await api.agentConfirm(proposal.proposalNo, decision)
    proposal.status = result.status
    proposal.orderNo = result.orderNo || proposal.orderNo
    pushToast(
      result.status === 'CONFIRMED'
        ? t('agentConfirmedToast', { orderNo: result.orderNo || proposal.proposalNo })
        : t('agentRejectedToast'),
      result.status === 'CONFIRMED' ? 'success' : 'info'
    )
    messages.value.push({
      role: 'agent',
      text: result.status === 'CONFIRMED'
        ? t('agentReplyConfirmed', { orderNo: result.orderNo || '-' })
        : t('agentReplyRejected', { proposalNo: proposal.proposalNo })
    })
    await load()
  } catch (ex) {
    pushToast(t('agentDecisionFailed', { message: ex.message }), 'error')
  } finally {
    deciding.value = ''
    await scrollToEnd()
  }
}

onMounted(async () => {
  await load()
  await scrollToEnd()
})
</script>

<template>
  <AppShell>
    <div class="page">
      <section class="page-head">
        <div class="page-head__copy">
          <h2>{{ $t('pageAi') }}</h2>
          <p>{{ $t('agentIntro') }}</p>
        </div>
        <div class="page-head__actions">
          <StatusBadge status="UP" :label="stats.model || modeLabel" />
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

      <section class="agent">
        <div class="panel agent__chat">
          <header class="panel__head">
            <div>
              <h3>{{ $t('agentChatTitle') }}</h3>
              <p>{{ $t('agentChatHint') }}</p>
            </div>
            <span class="agent__badge mono tiny">{{ $t('agentMaxSteps', { steps: stats.maxSteps || 5 }) }}</span>
          </header>

          <div ref="scrollBox" class="agent__log">
            <p v-if="!messages.length" class="agent__empty">{{ $t('agentEmpty') }}</p>
            <article
              v-for="(message, index) in messages"
              :key="index"
              class="agent__msg"
              :class="`agent__msg--${message.role}`"
            >
              <div class="agent__bubble" :class="{ 'agent__bubble--failed': message.failed }">
                <p>{{ message.text }}</p>
                <div v-if="message.tools && message.tools.length" class="agent__chips">
                  <span
                    v-for="trace in message.tools"
                    :key="trace.tool"
                    class="agent__chip"
                    :class="{ 'agent__chip--failed': trace.status !== 'OK' }"
                    :title="trace.detail"
                  >
                    <strong>{{ toolLabel(trace.tool) }}</strong>
                    <span class="agent__chip-detail">{{ trace.detail }}</span>
                  </span>
                </div>

                <div v-if="message.proposal" class="proposal">
                  <div class="proposal__head">
                    <span class="mono cell-main">{{ message.proposal.proposalNo }}</span>
                    <StatusBadge :status="message.proposal.status" />
                  </div>
                  <dl class="proposal__grid">
                    <div><dt>{{ $t('agentFieldContainer') }}</dt><dd class="mono">{{ message.proposal.containerNo }}</dd></div>
                    <div><dt>{{ $t('agentFieldDriver') }}</dt><dd class="mono">{{ message.proposal.driverCode }}</dd></div>
                    <div><dt>{{ $t('agentFieldDestination') }}</dt><dd>{{ message.proposal.destination }}</dd></div>
                    <div><dt>{{ $t('agentFieldDistance') }}</dt><dd class="num">{{ message.proposal.distanceKm }} km</dd></div>
                    <div>
                      <dt>{{ $t('agentFieldEstimate') }}</dt>
                      <dd class="num">{{ formatCurrency(message.proposal.estimatedCharge || 0, message.proposal.currency || 'CNY') }}</dd>
                    </div>
                  </dl>
                  <p v-if="message.proposal.driverReasonKey" class="proposal__why">
                    {{ $t(message.proposal.driverReasonKey, message.proposal.driverReasonArgs || {}) }}
                  </p>
                  <dl v-if="message.proposal.chargeBreakdown" class="proposal__grid">
                    <div class="proposal__breakdown-title">{{ $t('agentChargeBreakdown') }}</div>
                    <div v-for="(amount, key) in message.proposal.chargeBreakdown" :key="key">
                      <dt>{{ chargeLabel(key) }}</dt>
                      <dd class="num">{{ key === 'currency' ? amount : formatCurrency(amount, message.proposal.currency || 'CNY') }}</dd>
                    </div>
                  </dl>
                  <div v-if="message.proposal.status === 'PROPOSED'" class="proposal__actions">
                    <button
                      class="btn btn--primary btn--sm"
                      type="button"
                      :class="{ 'is-loading': deciding === message.proposal.proposalNo }"
                      @click="decide(message.proposal, 'CONFIRM')"
                    >
                      {{ $t('agentConfirm') }}
                    </button>
                    <button
                      class="btn btn--ghost btn--sm"
                      type="button"
                      :disabled="deciding === message.proposal.proposalNo"
                      @click="decide(message.proposal, 'REJECT')"
                    >
                      {{ $t('agentReject') }}
                    </button>
                  </div>
                  <p v-else-if="message.proposal.orderNo" class="tiny muted">
                    {{ $t('agentOrderNo', { orderNo: message.proposal.orderNo }) }}
                  </p>
                </div>
              </div>
            </article>
            <p v-if="sending" class="agent__typing">{{ $t('agentThinking') }}</p>
          </div>

          <div class="agent__prompts">
            <button
              v-for="prompt in quickPrompts"
              :key="prompt"
              class="btn btn--soft btn--sm"
              type="button"
              :disabled="sending"
              @click="send(t(prompt), t(prompt))"
            >
              {{ $t(prompt) }}
            </button>
          </div>

          <form class="agent__form" @submit.prevent="send()">
            <label class="sr-only" for="agent-input">{{ $t('agentPlaceholder') }}</label>
            <input
              id="agent-input"
              v-model="draft"
              class="input"
              type="text"
              autocomplete="off"
              :placeholder="$t('agentPlaceholder')"
              :disabled="sending"
            />
            <button class="btn btn--primary" type="submit" :class="{ 'is-loading': sending }" :disabled="sending || !draft.trim()">
              {{ $t('agentSend') }}
            </button>
          </form>
        </div>

        <aside class="panel agent__tools">
          <header class="panel__head">
            <div>
              <h3>{{ $t('agentToolsTitle') }}</h3>
              <p>{{ $t('agentToolsHint') }}</p>
            </div>
          </header>
          <ul class="agent__catalog">
            <li v-for="tool in tools" :key="tool.name">
              <span class="mono cell-main">{{ tool.name }}</span>
              <p class="tiny muted">{{ $t(tool.descriptionKey) }}</p>
            </li>
          </ul>
        </aside>
      </section>
    </div>
  </AppShell>
</template>

<style scoped>
.agent {
  display: grid;
  grid-template-columns: minmax(0, 2fr) minmax(240px, 1fr);
  gap: 14px;
  align-items: start;
}
.agent__chat {
  display: flex;
  flex-direction: column;
  min-height: 420px;
}
.agent__log {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 14px;
  overflow-y: auto;
  max-height: 420px;
  background: var(--yard-surface-alt);
  border-top: 1px solid var(--yard-line);
  border-bottom: 1px solid var(--yard-line);
}
.agent__empty {
  margin: auto;
  color: var(--yard-muted);
  font-size: 13px;
}
.agent__msg {
  display: flex;
}
.agent__msg--user {
  justify-content: flex-end;
}
.agent__bubble {
  max-width: 86%;
  padding: 10px 12px;
  border: 1px solid var(--yard-line-strong);
  border-radius: var(--radius);
  background: var(--yard-surface);
  font-size: 13px;
}
.agent__msg--user .agent__bubble {
  background: var(--yard-blue-soft);
  border-color: var(--yard-blue);
}
.agent__bubble--failed {
  border-color: var(--yard-red);
  background: var(--yard-red-soft);
}
.agent__bubble p {
  margin: 0;
}
.agent__chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 8px;
}
.agent__chip {
  padding: 2px 7px;
  border: 1px solid var(--yard-line-strong);
  border-radius: var(--radius);
  font-family: var(--font-mono);
  font-size: 10px;
  color: var(--yard-muted);
}
.agent__chip--failed {
  border-color: var(--yard-red);
  color: var(--yard-red);
}
.agent__chip { display: inline-flex; align-items: center; gap: 6px; max-width: 100%; }
.agent__chip strong { font-weight: 600; white-space: nowrap; }
.agent__chip-detail {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 280px;
  color: var(--yard-muted);
}
.agent__badge {
  padding: 3px 8px;
  border: 1px solid var(--yard-line-strong);
  border-radius: var(--radius);
  background: var(--yard-surface-alt);
  white-space: nowrap;
}
.proposal__why { margin: 8px 0; font-size: 12px; line-height: 1.5; color: var(--yard-muted); }
.proposal__breakdown-title {
  grid-column: 1 / -1;
  font-size: 10px;
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--yard-muted);
}
.agent__typing {
  margin: 0;
  font-size: 12px;
  color: var(--yard-muted);
}
.agent__prompts {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  padding: 10px 14px 0;
}
.agent__form {
  display: flex;
  gap: 8px;
  padding: 10px 14px 14px;
}
.agent__form .input {
  flex: 1;
}
.agent__catalog {
  list-style: none;
  margin: 0;
  padding: 12px 14px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.agent__catalog li {
  padding-bottom: 8px;
  border-bottom: 1px dashed var(--yard-line);
}
.agent__catalog li:last-child {
  border-bottom: 0;
  padding-bottom: 0;
}
.agent__catalog p {
  margin: 2px 0 0;
}
.proposal {
  margin-top: 10px;
  padding: 10px;
  border: 1px solid var(--yard-line-strong);
  border-radius: var(--radius);
  background: var(--yard-surface-alt);
}
.proposal__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.proposal__grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
  margin: 10px 0;
}
.proposal__grid dt {
  font-size: 10px;
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--yard-muted);
}
.proposal__grid dd {
  margin: 2px 0 0;
  font-size: 13px;
}
.proposal__actions {
  display: flex;
  gap: 8px;
}
@media (max-width: 900px) {
  .agent {
    grid-template-columns: minmax(0, 1fr);
  }
  .proposal__grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
