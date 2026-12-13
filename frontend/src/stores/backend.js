import { reactive } from 'vue'

// One shared flag for transport failures. A reachable API clears it again.
export const backendState = reactive({ down: false })

export function markBackend(down) {
  backendState.down = Boolean(down)
}

export function retryBackend() {
  backendState.down = false
  window.location.reload()
}
