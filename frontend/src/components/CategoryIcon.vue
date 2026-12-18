<template>
  <component :is="icon" :size="size" :stroke-width="strokeWidth" />
</template>

<script setup>
import { computed } from 'vue'
import {
  CreditCard, Shirt, Footprints, Droplets, Plug, HeartPulse,
  Backpack, Waves, Mountain, Briefcase, Tag,
} from 'lucide-vue-next'

const props = defineProps({
  name: { type: String, default: '' },
  size: { type: [Number, String], default: 18 },
  strokeWidth: { type: [Number, String], default: 1.8 },
})

const MAP = {
  证件票据: CreditCard,
  衣物: Shirt,
  鞋帽配饰: Footprints,
  洗漱个护: Droplets,
  电子设备: Plug,
  药品健康: HeartPulse,
  随身杂物: Backpack,
  海滩游泳: Waves,
  户外登山: Mountain,
  商务出行: Briefcase,
}

const icon = computed(() => MAP[props.name] || Tag)
</script>
