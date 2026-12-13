<script setup>
import { computed } from 'vue'

const props = defineProps({
  status: { type: String, default: 'UNKNOWN' },
  label: { type: String, default: '' }
})

const meta = {
  IN_YARD: { text: 'statusInYard', tone: 'green' },
  RESERVED: { text: 'statusReserved', tone: 'blue' },
  DISPATCHED: { text: 'statusDispatched', tone: 'orange' },
  MAINTENANCE: { text: 'statusMaintenance', tone: 'red' },
  AVAILABLE: { text: 'statusAvailable', tone: 'green' },
  ON_TRIP: { text: 'statusOnTrip', tone: 'blue' },
  OFF_DUTY: { text: 'statusOffDuty', tone: 'muted' },
  SUSPENDED: { text: 'statusSuspended', tone: 'red' },
  CONFIRMED: { text: 'statusConfirmed', tone: 'orange' },
  COMPLETED: { text: 'statusCompleted', tone: 'green' },
  CANCELLED: { text: 'statusCancelled', tone: 'muted' },
  HOLD: { text: 'statusHold', tone: 'red' },
  CLEARED: { text: 'statusCleared', tone: 'green' },
  INSPECTION: { text: 'statusInspection', tone: 'orange' },
  PENDING: { text: 'statusPending', tone: 'orange' },
  PROPOSED: { text: 'statusProposed', tone: 'blue' },
  REJECTED: { text: 'statusRejected', tone: 'muted' },
  PAID: { text: 'statusPaid', tone: 'green' },
  VOID: { text: 'statusVoid', tone: 'muted' },
  UP: { text: 'statusUp', tone: 'green' },
  DOWN: { text: 'statusDown', tone: 'red' },
  STOPPED: { text: 'statusStopped', tone: 'muted' }
}

const current = computed(() => meta[props.status] || { text: props.status?.replaceAll('_', ' ').toLowerCase() || 'statusUnknown', tone: 'muted' })
</script>

<template>
  <span class="badge" :class="`badge--${current.tone}`">
    <i aria-hidden="true"></i>{{ label || $t(current.text) }}
  </span>
</template>

<style scoped>
.badge {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 3px 7px;
  border-radius: var(--radius);
  font-family: var(--font-body);
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 0.06em;
  text-transform: uppercase;
  border: 1px solid;
  white-space: nowrap;
}
.badge i {
  width: 4px;
  height: 4px;
  border-radius: 1px;
  background: currentColor;
}
.badge--green { color: var(--yard-green); background: var(--yard-green-soft); border-color: var(--yard-green); }
.badge--blue { color: var(--yard-blue); background: var(--yard-blue-soft); border-color: var(--yard-blue); }
.badge--orange { color: var(--yard-orange); background: var(--yard-orange-soft); border-color: var(--yard-orange); }
.badge--red { color: var(--yard-red); background: var(--yard-red-soft); border-color: var(--yard-red); }
.badge--muted { color: var(--yard-muted); background: var(--yard-surface-alt); border-color: var(--yard-line-strong); }
</style>
