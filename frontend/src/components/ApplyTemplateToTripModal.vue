<template>
  <BaseModal
    :model-value="modelValue"
    :title="`套用「${template ? template.name : '模板'}」`"
    subtitle="选择一段规划中或打包中的旅行，模板里的物品会复制过去，重复物品自动合并数量。"
    size="md"
    :close-on-backdrop="!applying"
    @update:model-value="close"
  >
    <div v-if="error" class="banner banner-danger" style="margin-bottom: 12px" role="alert">
      <CircleAlert :size="16" /><span>{{ error }}</span>
    </div>

    <div v-if="loading" class="apply-loading">
      <div class="skeleton" style="height: 64px; border-radius: 11px"></div>
      <div class="skeleton" style="height: 64px; border-radius: 11px"></div>
      <div class="skeleton" style="height: 64px; border-radius: 11px"></div>
    </div>

    <div v-else-if="!trips.length" class="apply-empty">
      <EmptyState
        title="没有可套用的旅行"
        description="模板需要套用到一段“规划中”或“打包中”的旅行。先创建旅行，再回来套用这份模板。"
      >
        <router-link to="/trips/new" class="btn btn-primary" @click="close">新建旅行</router-link>
      </EmptyState>
    </div>

    <div v-else class="apply-list">
      <button
        v-for="trip in trips"
        :key="trip.id"
        type="button"
        class="apply-option"
        :class="{ active: selectedId === trip.id }"
        @click="selectedId = trip.id; error = ''"
      >
        <span class="apply-radio"><Check v-if="selectedId === trip.id" :size="13" /></span>
        <span class="apply-main">
          <span class="apply-title">
            <strong>{{ trip.title }}</strong>
            <span class="apply-status" :class="trip.status.toLowerCase()">{{ statusLabel(trip.status) }}</span>
          </span>
          <small>{{ trip.destination }} · {{ fmtDateRange(trip.startDate, trip.endDate) }} · 现有 {{ trip.itemCount }} 项 · {{ fmtWeight(trip.totalWeight) }} / 预算 {{ fmtWeight(trip.budgetWeight) }}</small>
        </span>
        <span class="apply-arrow"><ArrowRight :size="16" /></span>
      </button>
    </div>

    <template v-if="!loading && trips.length" #footer>
      <span class="foot-note">
        模板：{{ template ? template.name : '' }} · {{ template ? template.itemCount : 0 }} 项 · {{ fmtWeight(template ? template.totalWeight : 0) }}
      </span>
      <button type="button" class="btn btn-secondary" :disabled="applying" @click="close">取消</button>
      <button type="button" class="btn btn-primary" :disabled="applying || !selectedId" @click="apply">
        <LoaderCircle v-if="applying" :size="17" class="spin" />
        {{ applying ? '正在套用…' : '套用并打开清单' }}
      </button>
    </template>
  </BaseModal>
</template>

<script setup>
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { CircleAlert, Check, ArrowRight, LoaderCircle } from 'lucide-vue-next'
import BaseModal from './BaseModal.vue'
import EmptyState from './EmptyState.vue'
import { tripsApi } from '../api'
import { fmtDateRange, fmtWeight, statusLabel } from '../utils/format'
import { toast } from '../store/toast'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  template: { type: Object, default: null },
})
const emit = defineEmits(['update:modelValue'])

const router = useRouter()
const loading = ref(false)
const error = ref('')
const trips = ref([])
const selectedId = ref(null)
const applying = ref(false)

function close() {
  if (applying.value) return
  emit('update:modelValue', false)
}

async function loadTrips() {
  loading.value = true
  error.value = ''
  trips.value = []
  selectedId.value = null
  try {
    const data = await tripsApi.list({ page: 1, pageSize: 20 })
    trips.value = (data.list || []).filter((t) => t.status === 'PLANNING' || t.status === 'PACKING')
    if (trips.value.length) selectedId.value = trips.value[0].id
  } catch (e) {
    error.value = e.message || '旅行列表加载失败'
  } finally {
    loading.value = false
  }
}

async function apply() {
  if (applying.value || !props.template || !selectedId.value) return
  error.value = ''
  applying.value = true
  const trip = trips.value.find((t) => t.id === selectedId.value)
  try {
    const result = await tripsApi.applyTemplate(selectedId.value, props.template.id)
    const parts = []
    if (result.createdCount > 0) parts.push(`新增 ${result.createdCount} 项`)
    if (result.mergedCount > 0) parts.push(`合并 ${result.mergedCount} 项`)
    toast.success(`已套用到「${trip ? trip.title : '旅行'}」：${parts.join('，') || '没有变化'}`)
    emit('update:modelValue', false)
    router.push(`/trips/${selectedId.value}`)
  } catch (e) {
    error.value = e.message || '套用失败，请稍后重试'
  } finally {
    applying.value = false
  }
}

watch(
  () => props.modelValue,
  (open) => {
    if (open) loadTrips()
  }
)
</script>

<style scoped>
.apply-loading {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.apply-empty {
  padding: 4px 0 10px;
}

.apply-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 380px;
  overflow-y: auto;
  padding: 2px;
}

.apply-option {
  display: flex;
  align-items: center;
  gap: 11px;
  width: 100%;
  padding: 12px 13px;
  border: 1px solid var(--line);
  border-radius: 11px;
  background: #fff;
  text-align: left;
  transition: all 0.15s ease;
}

.apply-option:hover {
  border-color: #b7c9c1;
  background: var(--surface-soft);
}

.apply-option.active {
  border-color: var(--primary);
  background: var(--primary-softer);
  box-shadow: inset 0 0 0 1px var(--primary);
}

.apply-radio {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 19px;
  height: 19px;
  border-radius: 6px;
  border: 1.5px solid #b9c7c0;
  background: #fff;
  color: #fff;
  flex-shrink: 0;
}

.apply-option.active .apply-radio {
  background: var(--primary);
  border-color: var(--primary);
}

.apply-main {
  display: flex;
  flex-direction: column;
  flex: 1 1 auto;
  min-width: 0;
  line-height: 1.45;
}

.apply-title {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.apply-title strong {
  font-size: 14px;
  font-weight: 600;
  color: var(--ink);
}

.apply-status {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 6px;
  border-radius: 4px;
  font-size: 11.5px;
  font-weight: 600;
}

.apply-status.planning {
  background: var(--blue-soft);
  color: var(--blue);
}

.apply-status.packing {
  background: var(--primary-soft);
  color: var(--primary);
}

.apply-main small {
  margin-top: 3px;
  font-size: 12px;
  color: var(--muted);
  line-height: 1.55;
}

.apply-arrow {
  color: var(--faint);
  flex-shrink: 0;
}

.apply-option.active .apply-arrow {
  color: var(--primary);
}
</style>
