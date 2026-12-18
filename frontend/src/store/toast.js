import { reactive } from 'vue'

export const toastState = reactive({ items: [] })
let seq = 0

function push(type, message, duration = 3200) {
  if (!message) return
  const id = ++seq
  toastState.items.push({ id, type, message })
  window.setTimeout(() => removeToast(id), duration)
}

export function removeToast(id) {
  const index = toastState.items.findIndex((item) => item.id === id)
  if (index > -1) toastState.items.splice(index, 1)
}

export const toast = {
  success(message) {
    push('success', message, 3000)
  },
  error(message) {
    push('error', message, 4500)
  },
  info(message) {
    push('info', message, 3600)
  },
}
