<script setup>
import { onMounted, onUnmounted, watch } from 'vue'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  title: { type: String, default: '' },
  subtitle: { type: String, default: '' },
  size: { type: String, default: 'lg' },
  closeOnBackdrop: { type: Boolean, default: true }
})
const emit = defineEmits(['update:modelValue'])

function close() {
  emit('update:modelValue', false)
}

function onKey(event) {
  if (event.key === 'Escape' && props.modelValue) close()
}

watch(
  () => props.modelValue,
  (open) => {
    document.body.style.overflow = open ? 'hidden' : ''
  }
)

onMounted(() => document.addEventListener('keydown', onKey))
onUnmounted(() => {
  document.removeEventListener('keydown', onKey)
  document.body.style.overflow = ''
})
</script>

<template>
  <Teleport to="body">
    <Transition name="modal">
      <div v-if="modelValue" class="modal" role="dialog" aria-modal="true" :aria-label="title">
        <div class="modal__backdrop" @click="closeOnBackdrop && close()"></div>
        <section class="modal__panel" :class="`modal__panel--${size}`">
          <header class="modal__header">
            <div>
              <p v-if="subtitle" class="eyebrow">{{ subtitle }}</p>
              <h2>{{ title }}</h2>
            </div>
            <button type="button" class="icon-btn" :aria-label="$t('closeDialog')" @click="close">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round">
                <path d="m6 6 12 12M18 6 6 18" />
              </svg>
            </button>
          </header>
          <div class="modal__body">
            <slot />
          </div>
          <footer v-if="$slots.footer" class="modal__footer">
            <slot name="footer" />
          </footer>
        </section>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.modal {
  position: fixed;
  inset: 0;
  z-index: 1100;
  display: grid;
  place-items: center;
  padding: 22px;
}
.modal__backdrop {
  position: absolute;
  inset: 0;
  background: rgba(22, 26, 29, 0.42);
}
.modal__panel {
  position: relative;
  display: flex;
  flex-direction: column;
  width: min(720px, 100%);
  max-height: calc(100vh - 44px);
  border: 1px solid var(--yard-line-strong);
  border-radius: var(--radius);
  background: var(--yard-surface);
  box-shadow: var(--shadow-drawer);
  overflow: hidden;
}
.modal__panel--sm { width: min(520px, 100%); }
.modal__panel--lg { width: min(820px, 100%); }
.modal__panel--xl { width: min(1080px, 100%); }
.modal__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding: 18px 20px 14px;
  border-bottom: var(--border);
}
.modal__header h2 {
  margin: 0;
  font-family: var(--font-display);
  font-size: 1.5rem;
  font-weight: 600;
  letter-spacing: var(--tracking-display);
  text-transform: uppercase;
}
.modal__header .eyebrow { margin: 0 0 4px; }
.modal__body {
  padding: 18px 20px;
  overflow-y: auto;
}
.modal__footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  padding: 12px 20px 16px;
  border-top: var(--border);
  background: var(--yard-surface-alt);
}
.modal-enter-active, .modal-leave-active { transition: opacity var(--motion-base); }
.modal-enter-active .modal__panel, .modal-leave-active .modal__panel { transition: transform var(--motion-base), opacity var(--motion-base); }
.modal-enter-from, .modal-leave-to { opacity: 0; }
.modal-enter-from .modal__panel, .modal-leave-to .modal__panel { transform: translateY(8px); opacity: 0; }
@media (max-width: 640px) {
  .modal { padding: 0; place-items: end stretch; }
  .modal__panel { width: 100%; max-height: 92vh; border-radius: var(--radius) var(--radius) 0 0; }
  .modal__header, .modal__body, .modal__footer { padding-left: 14px; padding-right: 14px; }
}
</style>
