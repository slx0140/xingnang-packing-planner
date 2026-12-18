<template>
  <div class="empty-state">
    <div class="empty-art" aria-hidden="true">
      <svg width="132" height="104" viewBox="0 0 132 104" fill="none">
        <ellipse cx="66" cy="93" rx="44" ry="7" fill="#E3EBE6" />
        <path d="M50 25v-6a8 8 0 0 1 8-8h16a8 8 0 0 1 8 8v6" stroke="#8FA99E" stroke-width="3.5" stroke-linecap="round" />
        <rect x="30" y="25" width="72" height="58" rx="13" fill="#F6F9F6" stroke="#5D8174" stroke-width="3.5" />
        <path d="M53 25v58M79 25v58" stroke="#C9D8D1" stroke-width="2.5" stroke-dasharray="4 5" />
        <rect x="43" y="45" width="6" height="13" rx="3" fill="#0E564A" />
        <rect x="83" y="45" width="6" height="13" rx="3" fill="#0E564A" />
        <path d="M88 69h22M100 60l10 9-10 9" stroke="#C9954B" stroke-width="3" stroke-linecap="round" stroke-linejoin="round" transform="translate(-4 2)" />
      </svg>
    </div>
    <h3>{{ title }}</h3>
    <p v-if="description">{{ description }}</p>
    <div v-if="actionText || $slots.default" class="empty-actions">
      <button v-if="actionText" type="button" class="btn btn-primary" @click="$emit('action')">
        <Plus v-if="showPlus" :size="17" />
        {{ actionText }}
      </button>
      <slot />
    </div>
  </div>
</template>

<script setup>
import { Plus } from 'lucide-vue-next'

defineProps({
  title: { type: String, required: true },
  description: { type: String, default: '' },
  actionText: { type: String, default: '' },
  showPlus: { type: Boolean, default: false },
})

defineEmits(['action'])
</script>

<style scoped>
.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  padding: 48px 24px 52px;
}

.empty-art {
  margin-bottom: 12px;
}

.empty-state h3 {
  font-size: 17px;
  font-weight: 700;
  color: var(--ink);
}

.empty-state p {
  max-width: 440px;
  margin-top: 7px;
  font-size: 13.5px;
  line-height: 1.75;
  color: var(--muted);
}

.empty-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 10px;
  margin-top: 20px;
}
</style>
