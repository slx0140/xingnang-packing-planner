<template>
  <div class="page trips-page">
    <div class="page-head">
      <div>
        <h1>我的旅行</h1>
        <p class="sub">每一次出发前的清单、重量和复盘，都收在这里。</p>
      </div>
      <div class="page-head-actions">
        <router-link to="/trips/new" class="btn btn-primary">
          <Plus :size="17" />新建旅行
        </router-link>
      </div>
    </div>

    <div class="toolbar card">
      <div class="status-tabs" role="tablist" aria-label="按状态筛选">
        <button
          v-for="tab in tabs"
          :key="tab.value"
          type="button"
          role="tab"
          class="status-tab"
          :class="{ active: status === tab.value }"
          :aria-selected="status === tab.value"
          @click="changeStatus(tab.value)"
        >
          {{ tab.label }}
        </button>
      </div>
      <div class="toolbar-right">
        <div class="search-box">
          <Search :size="16" class="search-icon" />
          <input
            v-model="keywordInput"
            type="text"
            class="search-input"
            placeholder="搜索旅行名称或目的地"
            maxlength="30"
            aria-label="搜索旅行"
          />
          <button v-if="keywordInput" type="button" class="search-clear" aria-label="清空搜索" @click="clearKeyword">
            <X :size="15" />
          </button>
        </div>
        <span v-if="!loading && !error" class="total-text">共 <strong class="num">{{ total }}</strong> 个旅行</span>
      </div>
    </div>

    <div v-if="loading" class="trip-list">
      <div v-for="n in 2" :key="n" class="card loading-card">
        <div class="loading-row">
          <div class="skeleton" style="width: 62px; height: 68px; border-radius: 12px"></div>
          <div class="loading-lines">
            <div class="skeleton skeleton-text" style="width: 36%; height: 18px"></div>
            <div class="skeleton skeleton-text" style="width: 58%"></div>
            <div class="skeleton skeleton-text" style="width: 28%"></div>
          </div>
        </div>
        <div class="skeleton" style="height: 40px; margin-top: 18px"></div>
      </div>
    </div>

    <div v-else-if="error" class="card">
      <EmptyState title="旅行列表加载失败" :description="error" action-text="重新加载" @action="load" />
    </div>

    <template v-else-if="list.length">
      <div class="trip-list">
        <TripListCard
          v-for="trip in list"
          :key="trip.id"
          :trip="trip"
          @open="goWorkspace"
          @review="goReview"
          @edit="goEdit"
          @remove="removeTrip"
          @copy="copyTrip"
        />
      </div>
      <div v-if="totalPages > 1" class="pagination">
        <button type="button" :disabled="page <= 1" aria-label="上一页" @click="goPage(page - 1)">
          <ChevronLeft :size="16" />
        </button>
        <button
          v-for="p in totalPages"
          :key="p"
          type="button"
          :class="{ active: p === page }"
          @click="goPage(p)"
        >
          {{ p }}
        </button>
        <button type="button" :disabled="page >= totalPages" aria-label="下一页" @click="goPage(page + 1)">
          <ChevronRight :size="16" />
        </button>
      </div>
    </template>

    <div v-else class="card empty-card">
      <EmptyState
        v-if="isFiltered"
        title="没有找到符合条件的旅行"
        description="换一个关键词，或者切换到其他状态看看。"
        action-text="清除筛选"
        @action="resetFilters"
      />
      <EmptyState
        v-else
        title="还没有旅行，创建第一个旅行"
        description="填好目的地、日期和活动，系统会按规则生成清单预览；确认后才会保存，重量也会一起算清。"
        action-text="新建旅行"
        show-plus
        @action="$router.push('/trips/new')"
      />
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Plus, Search, X, ChevronLeft, ChevronRight } from 'lucide-vue-next'
import TripListCard from '../components/TripListCard.vue'
import EmptyState from '../components/EmptyState.vue'
import { tripsApi } from '../api'
import { toast } from '../store/toast'
import { confirmDialog } from '../store/confirm'

const route = useRoute()
const router = useRouter()

const tabs = [
  { value: '', label: '全部' },
  { value: 'PLANNING', label: '规划中' },
  { value: 'PACKING', label: '打包中' },
  { value: 'COMPLETED', label: '已完成' },
]

const initialStatus = typeof route.query.status === 'string' ? route.query.status : ''
const status = ref(tabs.some((t) => t.value === initialStatus) ? initialStatus : '')
const keywordInput = ref(typeof route.query.keyword === 'string' ? route.query.keyword : '')
const appliedKeyword = ref(keywordInput.value.trim())
const page = ref(1)
const pageSize = 6
const list = ref([])
const total = ref(0)
const loading = ref(true)
const error = ref('')
const copyingId = ref(null)
let searchTimer = null

const totalPages = computed(() => Math.max(Math.ceil(total.value / pageSize), 1))
const isFiltered = computed(() => Boolean(status.value || appliedKeyword.value))

watch(keywordInput, (value) => {
  window.clearTimeout(searchTimer)
  searchTimer = window.setTimeout(() => {
    const next = value.trim()
    if (next === appliedKeyword.value) return
    appliedKeyword.value = next
    page.value = 1
    load()
  }, 320)
})

onBeforeUnmount(() => window.clearTimeout(searchTimer))

function changeStatus(value) {
  if (status.value === value) return
  status.value = value
  page.value = 1
  load()
}

function clearKeyword() {
  keywordInput.value = ''
}

function resetFilters() {
  status.value = ''
  keywordInput.value = ''
  appliedKeyword.value = ''
  page.value = 1
  load()
}

function goPage(p) {
  if (p < 1 || p > totalPages.value || p === page.value) return
  page.value = p
  load()
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const params = { page: page.value }
    if (status.value) params.status = status.value
    if (appliedKeyword.value) params.keyword = appliedKeyword.value
    const data = await tripsApi.list(params)
    list.value = data.list || []
    total.value = data.total || 0
    if (data.totalPages && page.value > data.totalPages) {
      page.value = data.totalPages
      await load()
    }
  } catch (e) {
    error.value = e.message || '请稍后重试'
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function goWorkspace(trip) {
  router.push(`/trips/${trip.id}`)
}

function goReview(trip) {
  router.push(`/trips/${trip.id}/review`)
}

function goEdit(trip) {
  router.push(`/trips/${trip.id}/edit`)
}

async function copyTrip(trip) {
  if (copyingId.value) return
  copyingId.value = trip.id
  try {
    const copied = await tripsApi.copy(trip.id)
    toast.success('已复制为新旅行，请补充出发和返程日期')
    router.push({ path: `/trips/${copied.id}/edit`, query: { copy: '1' } })
  } catch (e) {
    toast.error(e.message || '复制失败，请稍后重试')
  } finally {
    copyingId.value = null
  }
}

async function removeTrip(trip) {
  const ok = await confirmDialog({
    title: '删除这段旅行？',
    message: `「${trip.title}」的清单和复盘记录会一起删除，且无法恢复。`,
    detail: '已经保存的模板不会受影响。',
    confirmText: '删除旅行',
    tone: 'danger',
  })
  if (!ok) return
  try {
    await tripsApi.remove(trip.id)
    toast.success('旅行已删除')
    if (list.value.length === 1 && page.value > 1) page.value -= 1
    await load()
  } catch (e) {
    toast.error(e.message || '删除失败，请稍后重试')
  }
}

onMounted(load)
</script>

<style scoped>
.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  padding: 6px 16px 6px 10px;
  margin-bottom: 18px;
  border-radius: 14px;
}

.status-tabs {
  display: flex;
  align-items: center;
  gap: 2px;
  overflow-x: auto;
}

.status-tab {
  position: relative;
  height: 46px;
  padding: 0 15px;
  font-size: 14px;
  font-weight: 500;
  color: var(--muted);
  white-space: nowrap;
  transition: color 0.16s ease;
}

.status-tab:hover {
  color: var(--ink);
}

.status-tab.active {
  color: var(--primary);
  font-weight: 600;
}

.status-tab.active::after {
  content: '';
  position: absolute;
  left: 15px;
  right: 15px;
  bottom: 0;
  height: 2.5px;
  border-radius: 2px 2px 0 0;
  background: var(--primary);
}

.toolbar-right {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-shrink: 0;
}

.search-box {
  position: relative;
  display: flex;
  align-items: center;
  width: 228px;
}

.search-icon {
  position: absolute;
  left: 11px;
  color: var(--faint);
  pointer-events: none;
}

.search-input {
  width: 100%;
  height: 36px;
  padding: 0 32px 0 34px;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: var(--surface-soft);
  font-size: 13px;
  transition: all 0.16s ease;
}

.search-input::placeholder {
  color: var(--faint);
}

.search-input:focus {
  outline: none;
  background: #fff;
  border-color: var(--primary);
  box-shadow: 0 0 0 3px rgba(14, 86, 74, 0.08);
}

.search-clear {
  position: absolute;
  right: 7px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  border-radius: 6px;
  color: var(--faint);
}

.search-clear:hover {
  background: #e9eeeb;
  color: var(--ink-2);
}

.total-text {
  font-size: 12.5px;
  color: var(--faint);
  white-space: nowrap;
}

.total-text strong {
  color: var(--ink-2);
  font-weight: 600;
}

.trip-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.loading-card {
  padding: 20px 22px;
}

.loading-row {
  display: flex;
  align-items: flex-start;
  gap: 18px;
}

.loading-lines {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding-top: 3px;
}

.empty-card {
  padding: 10px;
}

@media (max-width: 860px) {
  .toolbar {
    flex-direction: column;
    align-items: stretch;
    gap: 4px;
    padding: 4px 12px 10px;
  }

  .status-tabs {
    margin: 0 -4px;
  }

  .toolbar-right {
    justify-content: space-between;
  }

  .search-box {
    flex: 1 1 auto;
    width: auto;
    max-width: 320px;
  }
}

@media (max-width: 520px) {
  .status-tab {
    padding: 0 11px;
    font-size: 13.5px;
  }

  .status-tab.active::after {
    left: 11px;
    right: 11px;
  }

  .total-text {
    display: none;
  }

  .search-box {
    max-width: none;
  }
}
</style>
