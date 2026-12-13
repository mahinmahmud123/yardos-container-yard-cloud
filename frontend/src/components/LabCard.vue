<script setup>
defineProps({
  title: { type: String, required: true },
  subtitle: { type: String, default: '' },
  tag: { type: String, default: '' },
  tone: { type: String, default: 'teal' },
  icon: { type: String, default: 'pulse' }
})

const paths = {
  pulse: 'M3 12h4l2-6 4 12 2-6h6',
  scale: 'M12 3v18M5 8l7-5 7 5M5 8l-2 6h4L5 8Zm14 0-2 6h4l-2-6Z',
  config: 'M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6Zm7-3a7 7 0 0 0-.1-1l2-1.5-2-3.4-2.3 1a7 7 0 0 0-1.7-1L14.5 3h-5l-.4 2.6a7 7 0 0 0-1.7 1l-2.3-1-2 3.4L5.1 11a7 7 0 0 0 0 2l-2 1.5 2 3.4 2.3-1a7 7 0 0 0 1.7 1l.4 2.6h5l.4-2.6a7 7 0 0 0 1.7-1l2.3 1 2-3.4-2-1.5a7 7 0 0 0 .1-1Z',
  shield: 'M12 3 5 6v5c0 4.6 2.9 8 7 10 4.1-2 7-5.4 7-10V6l-7-3Zm-3 9 2 2 4-4',
  database: 'M12 3c4.4 0 8 1.3 8 3s-3.6 3-8 3-8-1.3-8-3 3.6-3 8-3Zm8 3v6c0 1.7-3.6 3-8 3s-8-1.3-8-3V6m16 6v6c0 1.7-3.6 3-8 3s-8-1.3-8-3v-6',
  network: 'M12 4v4m0 8v4M4 12h4m8 0h4M8 8l8 8M16 8l-8 8M8 8a2 2 0 1 0-4 0 2 2 0 0 0 4 0Zm12 0a2 2 0 1 0-4 0 2 2 0 0 0 4 0ZM8 16a2 2 0 1 0-4 0 2 2 0 0 0 4 0Zm12 0a2 2 0 1 0-4 0 2 2 0 0 0 4 0Z'
}
</script>

<template>
  <article class="lab-card" :class="`lab-card--${tone}`">
    <header class="lab-card__head">
      <span class="lab-card__icon">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.65" stroke-linecap="round" stroke-linejoin="round">
          <path :d="paths[icon] || paths.pulse" />
        </svg>
      </span>
      <div class="lab-card__copy">
        <h3>{{ title }}</h3>
        <p v-if="subtitle">{{ subtitle }}</p>
      </div>
      <span v-if="tag" class="lab-card__tag">{{ tag }}</span>
    </header>
    <div class="lab-card__body">
      <slot />
    </div>
    <footer v-if="$slots.footer" class="lab-card__foot">
      <slot name="footer" />
    </footer>
  </article>
</template>

<style scoped>
.lab-card {
  display: flex;
  flex-direction: column;
  border: 1px solid var(--yard-line);
  border-radius: var(--radius);
  background: var(--yard-surface);
  overflow: hidden;
}
.lab-card__head {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 14px 16px 12px;
  border-bottom: 1px solid var(--yard-line);
}
.lab-card__icon {
  display: grid;
  place-items: center;
  flex: 0 0 auto;
  width: 30px;
  height: 30px;
  border-radius: var(--radius);
  color: var(--lab-tone, var(--yard-teal));
  background: var(--yard-surface-alt);
  border: 1px solid var(--yard-line);
}
.lab-card__icon svg { width: 16px; height: 16px; }
.lab-card__copy { min-width: 0; }
.lab-card__head h3 {
  margin: 0;
  font-family: var(--font-display);
  font-size: 1.18rem;
  font-weight: 600;
  line-height: 1.15;
  letter-spacing: .01em;
  text-transform: uppercase;
}
.lab-card__head p {
  margin: 3px 0 0;
  color: var(--yard-muted);
  font-size: var(--text-xs);
  line-height: 1.45;
}
.lab-card__tag {
  margin-left: auto;
  padding: 3px 6px;
  border: 1px solid var(--yard-line);
  border-radius: var(--radius);
  font-family: var(--font-mono);
  font-size: 9px;
  letter-spacing: .06em;
  color: var(--lab-tone, var(--yard-teal));
  background: var(--yard-surface);
  white-space: nowrap;
}
.lab-card__body { padding: 14px 16px; flex: 1; }
.lab-card__foot {
  padding: 10px 16px;
  border-top: 1px solid var(--yard-line);
  background: var(--yard-surface-alt);
}
.lab-card--teal { --lab-tone: var(--yard-teal); }
.lab-card--blue { --lab-tone: var(--yard-blue); }
.lab-card--amber { --lab-tone: var(--yard-orange); }
.lab-card--coral { --lab-tone: var(--yard-red); }
</style>
