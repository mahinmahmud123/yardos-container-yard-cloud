import { reactive } from 'vue'

let seq = 0
export const toasts = reactive([])

export function pushToast({ type = 'info', title, message = '', timeout = 4600 }) {
  const id = ++seq
  toasts.push({ id, type, title, message })
  if (timeout > 0) {
    window.setTimeout(() => dismissToast(id), timeout)
  }
  return id
}

export function dismissToast(id) {
  const index = toasts.findIndex((toast) => toast.id === id)
  if (index >= 0) toasts.splice(index, 1)
}
