<script setup>
import { dismissToast, toasts } from '../composables/useToast'

const icons = {
  success: 'M5 12.5l4.2 4.2L19 7',
  error: 'M12 7v6m0 4h.01M10.3 3.9 2.6 17.2A2 2 0 0 0 4.3 20h15.4a2 2 0 0 0 1.7-2.8L13.7 3.9a2 2 0 0 0-3.4 0Z',
  info: 'M12 8h.01M11 12h1v5h1',
  warning: 'M12 8v5m0 3h.01M10.3 3.9 2.6 17.2A2 2 0 0 0 4.3 20h15.4a2 2 0 0 0 1.7-2.8L13.7 3.9a2 2 0 0 0-3.4 0Z'
}
</script>

<template>
  <Teleport to="body">
    <div class="toast-host" aria-live="polite" aria-atomic="true">
      <TransitionGroup name="toast">
        <article v-for="toast in toasts" :key="toast.id" class="toast" :class="`toast--${toast.type}`">
          <span class="toast__icon">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">
              <path :d="icons[toast.type] || icons.info" />
            </svg>
          </span>
          <div class="toast__copy">
            <strong>{{ toast.title }}</strong>
            <p v-if="toast.message">{{ toast.message }}</p>
          </div>
          <button class="toast__close" type="button" :aria-label="$t('dismissNotification')" @click="dismissToast(toast.id)">×</button>
        </article>
      </TransitionGroup>
    </div>
  </Teleport>
</template>

<style scoped>
.toast-host {
  position: fixed;
  top: 22px;
  right: 24px;
  z-index: 1200;
  display: grid;
  gap: 10px;
  width: min(380px, calc(100vw - 32px));
  pointer-events: none;
}
.toast {
  pointer-events: auto;
  display: grid;
  grid-template-columns: 32px 1fr 22px;
  gap: 10px;
  align-items: start;
  padding: 12px 12px 12px 11px;
  border: 1px solid var(--yard-line-strong);
  border-radius: var(--radius);
  background: var(--yard-surface);
  box-shadow: var(--shadow-toast);
  color: var(--yard-ink);
}
.toast__icon {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border-radius: var(--radius);
  background: var(--yard-surface-alt);
}
.toast__icon svg {
  width: 18px;
  height: 18px;
}
.toast__copy strong {
  display: block;
  font-size: 0.84rem;
  letter-spacing: 0.01em;
  line-height: 1.35;
}
.toast__copy p {
  margin: 4px 0 0;
  font-size: 0.76rem;
  line-height: 1.45;
  color: var(--muted);
}
.toast__close {
  border: 0;
  background: none;
  color: var(--muted);
  font-size: 1.15rem;
  line-height: 1;
  cursor: pointer;
  padding: 2px;
}
.toast--success { border-color: var(--yard-green); }
.toast--success .toast__icon { color: var(--yard-green); background: var(--yard-green-soft); }
.toast--error { border-color: var(--yard-red); }
.toast--error .toast__icon { color: var(--yard-red); background: var(--yard-red-soft); }
.toast--warning { border-color: var(--yard-orange); }
.toast--warning .toast__icon { color: var(--yard-orange); background: var(--yard-orange-soft); }
.toast--info .toast__icon { color: var(--yard-blue); background: var(--yard-blue-soft); }
.toast-enter-active, .toast-leave-active { transition: opacity var(--motion-base), transform var(--motion-base); }
.toast-enter-from, .toast-leave-to { opacity: 0; transform: translateX(16px); }
</style>
