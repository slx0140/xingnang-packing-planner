<template>
  <Teleport to="body">
    <div class="toast-host" aria-live="polite">
      <TransitionGroup name="toast-list">
        <div v-for="item in toastState.items" :key="item.id" class="toast-item" :class="item.type" @click="removeToast(item.id)">
          <CheckCircle2 v-if="item.type === 'success'" :size="18" />
          <CircleAlert v-else-if="item.type === 'error'" :size="18" />
          <Info v-else :size="18" />
          <span>{{ item.message }}</span>
        </div>
      </TransitionGroup>
    </div>
  </Teleport>
</template>

<script setup>
import { CheckCircle2, CircleAlert, Info } from 'lucide-vue-next'
import { toastState, removeToast } from '../store/toast'
</script>
