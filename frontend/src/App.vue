<script setup>
import { onMounted, onUnmounted } from 'vue'
import { RouterView, useRouter } from 'vue-router'
import ToastHost from './components/ToastHost.vue'
import { clearSession } from './stores/auth'

const router = useRouter()

function onExpired() {
  clearSession()
  router.push({ name: 'login' })
}

function onUnauthorized(event) {
  if (event?.detail?.status === 401) onExpired()
}

onMounted(() => {
  window.addEventListener('auth:expired', onExpired)
  window.addEventListener('yard:unauthorized', onUnauthorized)
})
onUnmounted(() => {
  window.removeEventListener('auth:expired', onExpired)
  window.removeEventListener('yard:unauthorized', onUnauthorized)
})
</script>

<template>
  <RouterView v-slot="{ Component }">
    <Transition name="page" mode="out-in">
      <component :is="Component" />
    </Transition>
  </RouterView>
  <ToastHost />
</template>
