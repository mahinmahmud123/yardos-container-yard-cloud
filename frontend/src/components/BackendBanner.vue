<script setup>
import { useI18n } from 'vue-i18n'
import { backendState, retryBackend } from '../stores/backend'

const { t } = useI18n()
</script>

<template>
  <div v-if="backendState.down" class="backend-banner" role="alert">
    <span>{{ t('backendUnreachable') }}</span>
    <button class="btn btn--ghost btn--sm" type="button" @click="retryBackend">{{ t('retry') }}</button>
  </div>
</template>

<style scoped>
.backend-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 10px 18px;
  border-bottom: 1px solid var(--yard-red);
  background: #fdeceb;
  color: var(--yard-red);
  font-size: 13px;
  font-weight: 600;
}
</style>
