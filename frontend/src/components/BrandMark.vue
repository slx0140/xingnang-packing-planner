<template>
  <span class="brand-mark" :class="{ inverse }" :style="{ width: size + 'px', height: size + 'px', borderRadius: Math.round(size * 0.28) + 'px' }">
    <svg viewBox="0 0 64 64" fill="none" aria-hidden="true">
      <path d="M24 22v-3a5 5 0 0 1 5-5h6a5 5 0 0 1 5 5v3" :stroke="inverse ? '#F3F8F5' : '#F3F8F5'" stroke-width="4.5" stroke-linecap="round" />
      <rect x="14" y="22" width="36" height="27" rx="7" :stroke="inverse ? '#F3F8F5' : '#F3F8F5'" stroke-width="4.5" />
      <path d="M25 36l5 5 9-10" stroke="#EBC17D" stroke-width="4.5" stroke-linecap="round" stroke-linejoin="round" />
    </svg>
  </span>
</template>

<script setup>
defineProps({
  size: { type: Number, default: 34 },
  inverse: { type: Boolean, default: false },
})
</script>

<style scoped>
.brand-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: var(--primary);
  flex-shrink: 0;
}

.brand-mark svg {
  width: 76%;
  height: 76%;
}

.brand-mark.inverse {
  background: rgba(255, 255, 255, 0.12);
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.14);
}
</style>
