<script setup>
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'

const props = defineProps({
  title: { type: String, default: '' },
  message: { type: String, default: '' }
})

const { t } = useI18n()
const displayTitle = computed(() => props.title || t('emptyTitle'))
const displayMessage = computed(() => props.message || t('emptyMessage'))
</script>

<template>
  <div class="empty">
    <span class="empty__icon">
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" stroke-linejoin="round">
        <path d="M4 8.5 12 4l8 4.5v7L12 20l-8-4.5v-7Zm0 0L12 13m8-4.5L12 13m0 7v-7" />
      </svg>
    </span>
    <strong>{{ displayTitle }}</strong>
    <p>{{ displayMessage }}</p>
    <slot />
  </div>
</template>

<style scoped>
.empty {
  display: grid;
  place-items: center;
  gap: 7px;
  padding: 34px 18px;
  text-align: center;
}
.empty__icon {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  border-radius: var(--radius);
  color: var(--yard-muted);
  background: var(--yard-surface-alt);
  border: var(--border);
  margin-bottom: 3px;
}
.empty__icon svg { width: 23px; height: 23px; }
.empty strong { font-size: 0.86rem; }
.empty p { margin: 0; max-width: 280px; font-size: 0.75rem; line-height: 1.5; color: var(--muted); }
</style>
