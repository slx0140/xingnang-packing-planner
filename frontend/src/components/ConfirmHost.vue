<template>
  <Teleport to="body">
    <Transition name="modal">
      <div v-if="confirmState.open" class="modal-mask confirm-mask" @mousedown.self="resolveConfirm(false)">
        <div class="confirm-panel" role="alertdialog" aria-modal="true" :aria-label="confirmState.options.title">
          <div class="confirm-icon" :class="confirmState.options.tone">
            <TriangleAlert v-if="confirmState.options.tone === 'danger'" :size="22" />
            <CircleHelp v-else :size="22" />
          </div>
          <h3>{{ confirmState.options.title }}</h3>
          <p v-if="confirmState.options.message" class="confirm-message">{{ confirmState.options.message }}</p>
          <p v-if="confirmState.options.detail" class="confirm-detail">{{ confirmState.options.detail }}</p>
          <div class="confirm-actions">
            <button type="button" class="btn btn-secondary" @click="resolveConfirm(false)">
              {{ confirmState.options.cancelText }}
            </button>
            <button
              type="button"
              class="btn"
              :class="confirmState.options.tone === 'danger' ? 'btn-danger' : 'btn-primary'"
              @click="resolveConfirm(true)"
            >
              {{ confirmState.options.confirmText }}
            </button>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<script setup>
import { watch, onBeforeUnmount } from 'vue'
import { TriangleAlert, CircleHelp } from 'lucide-vue-next'
import { confirmState, resolveConfirm } from '../store/confirm'

function onKeydown(event) {
  if (event.key === 'Escape' && confirmState.open) {
    resolveConfirm(false)
  }
}

watch(
  () => confirmState.open,
  (open) => {
    if (open) window.addEventListener('keydown', onKeydown)
    else window.removeEventListener('keydown', onKeydown)
  }
)

onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))
</script>

<style scoped>
.confirm-mask {
  z-index: 1500;
  background: rgba(9, 28, 24, 0.52);
}

.confirm-panel {
  width: 100%;
  max-width: 410px;
  padding: 26px 26px 22px;
  border-radius: 18px;
  background: #fff;
  box-shadow: var(--shadow-l);
  text-align: left;
}

.confirm-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 42px;
  height: 42px;
  border-radius: 11px;
  background: var(--primary-soft);
  color: var(--primary);
  margin-bottom: 14px;
}

.confirm-icon.danger {
  background: var(--danger-soft);
  color: var(--danger);
}

.confirm-panel h3 {
  font-size: 17px;
  font-weight: 700;
  line-height: 1.45;
}

.confirm-message {
  margin-top: 8px;
  font-size: 14px;
  color: var(--ink-2);
  line-height: 1.7;
}

.confirm-detail {
  margin-top: 6px;
  font-size: 13px;
  color: var(--muted);
  line-height: 1.65;
}

.confirm-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 22px;
}
</style>
