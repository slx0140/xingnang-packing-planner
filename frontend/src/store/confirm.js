import { reactive } from 'vue'

export const confirmState = reactive({
  open: false,
  options: {},
  resolver: null,
})

export function confirmDialog(options = {}) {
  return new Promise((resolve) => {
    confirmState.options = {
      title: '请确认',
      message: '',
      detail: '',
      confirmText: '确认',
      cancelText: '取消',
      tone: 'primary',
      ...options,
    }
    confirmState.resolver = resolve
    confirmState.open = true
  })
}

export function resolveConfirm(value) {
  const resolver = confirmState.resolver
  confirmState.open = false
  confirmState.resolver = null
  if (resolver) resolver(value)
}
