<script setup>
defineProps({
  label: { type: String, required: true },
  value: { type: [String, Number], default: '—' },
  hint: { type: String, default: '' },
  tone: { type: String, default: 'teal' },
  icon: { type: String, default: 'box' },
  loading: { type: Boolean, default: false },
  bars: { type: Array, default: () => [34, 52, 44, 68, 55, 78, 62, 88] }
})
</script>

<template>
  <article class="kpi" :class="[`kpi--${tone}`, { 'is-loading': loading }]">
    <div class="kpi__top">
      <span class="kpi__mark" aria-hidden="true"></span>
      <span class="kpi__label">{{ label }}</span>
    </div>
    <div v-if="loading" class="kpi__skeleton"></div>
    <div v-else class="kpi__value">{{ value }}</div>
    <span class="kpi__hint">{{ hint }}</span>
  </article>
</template>

<style scoped>
.kpi {
  position: relative;
  display: grid;
  gap: 6px;
  padding: 13px 15px 12px;
  background: var(--yard-surface);
  border-left: 3px solid var(--kpi-tone, var(--yard-green));
}
.kpi--teal { --kpi-tone: var(--yard-green); }
.kpi--blue { --kpi-tone: var(--yard-blue); }
.kpi--amber { --kpi-tone: var(--yard-orange); }
.kpi--coral { --kpi-tone: var(--yard-red); }
.kpi__top { display: flex; align-items: center; gap: 6px; }
.kpi__mark { width: 5px; height: 5px; border-radius: 1px; background: var(--kpi-tone); }
.kpi__label {
  font-family: var(--font-body);
  font-size: var(--text-xs);
  font-weight: 600;
  letter-spacing: var(--tracking-label);
  text-transform: uppercase;
  color: var(--yard-muted);
}
.kpi__value {
  font-family: var(--font-mono);
  font-size: clamp(1.55rem, 2.2vw, 2rem);
  line-height: 1;
  letter-spacing: -0.02em;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--yard-ink);
}
.kpi__skeleton {
  height: 30px;
  width: 58%;
  border-radius: 2px;
  background: linear-gradient(90deg, var(--yard-surface-alt), #f2eee4, var(--yard-surface-alt));
  background-size: 200% 100%;
  animation: shimmer 1.4s infinite;
}
.kpi__hint {
  font-size: var(--text-sm);
  line-height: 1.4;
  color: var(--yard-muted);
}
@keyframes shimmer { to { background-position: -200% 0; } }
</style>
