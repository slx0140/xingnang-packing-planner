<template>
  <div class="page items-page">
    <div class="page-head">
      <div>
        <h1>公共物品库</h1>
        <p class="sub">生成清单时的规则来源。每件物品的默认重量、适用季节和活动标签，都会影响推荐结果。</p>
      </div>
      <div class="page-head-actions">
        <button v-if="isAdmin" type="button" class="btn btn-primary" @click="openCreate">
          <Plus :size="17" />新增物品
        </button>
        <span v-else class="readonly-mark"><Lock :size="14" />只读视图</span>
      </div>
    </div>

    <div v-if="!isAdmin" class="banner banner-teal readonly-banner">
      <Info :size="17" />
      <span>当前账号为普通用户，可以浏览和筛选公共物品库；新增、编辑和删除由管理员维护。需要带库中没有的物品时，可在清单工作台选择“自定义物品”添加。</span>
    </div>
    <div v-else class="banner banner-amber readonly-banner">
      <ShieldCheck :size="17" />
      <span>当前为管理员视图。修改物品名称、默认重量或标签，只会影响之后新生成的清单预览，不会改动已有旅行清单。</span>
    </div>

    <div class="card filter-card">
      <div class="filter-search input-group">
        <Search :size="16" class="prefix-icon" />
        <input
          v-model="keywordInput"
          class="input"
          type="text"
          placeholder="搜索物品名称"
          maxlength="20"
          aria-label="搜索物品名称"
        />
      </div>
      <select v-model="filters.categoryId" class="select filter-select" aria-label="按分类筛选">
        <option value="">全部分类</option>
        <option v-for="cat in categories" :key="cat.id" :value="String(cat.id)">{{ cat.name }}</option>
      </select>
      <select v-model="filters.essential" class="select filter-select filter-small" aria-label="按类型筛选">
        <option value="">全部类型</option>
        <option value="true">必需品</option>
        <option value="false">普通物品</option>
      </select>
      <select v-model="filters.season" class="select filter-select filter-small" aria-label="按适用季节筛选">
        <option value="">全部季节</option>
        <option v-for="s in SEASON_OPTIONS" :key="s" :value="s">{{ s }}季</option>
      </select>
      <select v-model="filters.activity" class="select filter-select" aria-label="按适用活动筛选">
        <option value="">全部活动</option>
        <option v-for="a in ACTIVITY_OPTIONS" :key="a" :value="a">{{ a }}</option>
      </select>
      <button type="button" class="btn btn-ghost btn-sm reset-btn" :disabled="!hasFilter" @click="resetFilters">
        <RotateCcw :size="14" />重置
      </button>
    </div>

    <div class="list-meta">
      <span v-if="!loading && !error">共找到 <strong class="num">{{ total }}</strong> 件物品</span>
      <span v-else-if="loading">正在加载物品库…</span>
      <span v-else>&nbsp;</span>
      <span class="meta-hint">筛选“冬季”或某项活动时，会同时包含标记为“通用”的物品。</span>
    </div>

    <div class="card table-card">
      <div v-if="loading" class="table-skeleton">
        <div v-for="n in 6" :key="n" class="sk-row">
          <div class="skeleton skeleton-text" style="width: 22%; height: 16px"></div>
          <div class="skeleton skeleton-text" style="width: 10%"></div>
          <div class="skeleton skeleton-text" style="width: 8%"></div>
          <div class="skeleton skeleton-text" style="width: 18%"></div>
          <div class="skeleton skeleton-text" style="width: 20%"></div>
        </div>
      </div>

      <div v-else-if="error" class="table-state">
        <EmptyState title="物品库加载失败" :description="error" action-text="重新加载" @action="load" />
      </div>

      <div v-else-if="!items.length" class="table-state">
        <EmptyState
          title="没有找到匹配的物品"
          :description="hasFilter ? '换一个筛选条件或搜索词试试，也可以重置全部条件。' : '物品库目前还是空的，管理员可以新增第一件物品。'"
          :action-text="hasFilter ? '重置筛选' : ''"
          @action="resetFilters"
        >
          <button v-if="isAdmin && !hasFilter" type="button" class="btn btn-primary" @click="openCreate">
            <Plus :size="16" />新增物品
          </button>
        </EmptyState>
      </div>

      <div v-else class="table-wrap">
        <table class="data-table items-table">
          <thead>
            <tr>
              <th style="min-width: 190px">物品名称</th>
              <th style="width: 110px">分类</th>
              <th style="width: 105px">默认单重</th>
              <th style="width: 92px">类型</th>
              <th style="min-width: 140px">适用季节</th>
              <th style="min-width: 190px">适用活动</th>
              <th v-if="isAdmin" style="width: 92px; text-align: right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in items" :key="item.id">
              <td>
                <div class="item-name-cell">
                  <span class="item-ico"><CategoryIcon :name="item.categoryName" :size="16" /></span>
                  <span>
                    <strong>{{ item.name }}</strong>
                    <small v-if="item.createdBy" class="item-code">编号 {{ String(item.id).padStart(2, '0') }}</small>
                  </span>
                </div>
              </td>
              <td>{{ item.categoryName }}</td>
              <td><span class="num weight-cell">{{ fmtWeight(item.defaultWeight) }}</span></td>
              <td>
                <span v-if="item.essential" class="tag tag-amber">必需品</span>
                <span v-else class="normal-text">普通物品</span>
              </td>
              <td class="list-cell">{{ (item.seasonTags || []).join('、') }}</td>
              <td class="list-cell">{{ (item.activityTags || []).join('、') }}</td>
              <td v-if="isAdmin">
                <div class="row-actions">
                  <button type="button" class="row-btn" title="编辑物品" aria-label="编辑物品" @click="openEdit(item)">
                    <Pencil :size="15" />
                  </button>
                  <button type="button" class="row-btn danger" title="删除物品" aria-label="删除物品" @click="removeItem(item)">
                    <Trash2 :size="15" />
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <div v-if="!loading && !error && totalPages > 1" class="pagination">
      <button type="button" :disabled="page <= 1" aria-label="上一页" @click="goPage(page - 1)">
        <ChevronLeft :size="16" />
      </button>
      <button v-for="p in totalPages" :key="p" type="button" :class="{ active: p === page }" @click="goPage(p)">{{ p }}</button>
      <button type="button" :disabled="page >= totalPages" aria-label="下一页" @click="goPage(page + 1)">
        <ChevronRight :size="16" />
      </button>
    </div>

    <ItemFormModal v-model="showForm" :item="editingItem" :categories="categories" @saved="onSaved" />
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import {
  Plus, Search, RotateCcw, Pencil, Trash2, ChevronLeft, ChevronRight, Lock, Info, ShieldCheck,
} from 'lucide-vue-next'
import EmptyState from '../components/EmptyState.vue'
import CategoryIcon from '../components/CategoryIcon.vue'
import ItemFormModal from '../components/ItemFormModal.vue'
import { itemsApi, categoriesApi } from '../api'
import { useAuth } from '../store/auth'
import { toast } from '../store/toast'
import { confirmDialog } from '../store/confirm'
import { fmtWeight, SEASON_OPTIONS, ACTIVITY_OPTIONS } from '../utils/format'

const { isAdmin } = useAuth()

const items = ref([])
const categories = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = 10
const loading = ref(true)
const error = ref('')
const keywordInput = ref('')
const appliedKeyword = ref('')
const filters = reactive({ categoryId: '', essential: '', season: '', activity: '' })
const showForm = ref(false)
const editingItem = ref(null)
let searchTimer = null

const totalPages = computed(() => Math.max(Math.ceil(total.value / pageSize), 1))
const hasFilter = computed(() => Boolean(
  appliedKeyword.value || filters.categoryId || filters.essential || filters.season || filters.activity
))

function loadCategories() {
  categoriesApi.list().then((data) => { categories.value = data || [] }).catch(() => {})
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const params = { page: page.value, pageSize }
    if (appliedKeyword.value) params.keyword = appliedKeyword.value
    if (filters.categoryId) params.categoryId = Number(filters.categoryId)
    if (filters.essential) params.essential = filters.essential === 'true'
    if (filters.season) params.season = filters.season
    if (filters.activity) params.activity = filters.activity
    const data = await itemsApi.list(params)
    items.value = data.list || []
    total.value = data.total || 0
    if (data.totalPages && page.value > data.totalPages) {
      page.value = data.totalPages
      await load()
    }
  } catch (e) {
    error.value = e.message || '请稍后重试'
    items.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function applyFilterChange() {
  page.value = 1
  load()
}

watch(
  () => [filters.categoryId, filters.essential, filters.season, filters.activity],
  applyFilterChange
)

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

function resetFilters() {
  keywordInput.value = ''
  appliedKeyword.value = ''
  filters.categoryId = ''
  filters.essential = ''
  filters.season = ''
  filters.activity = ''
  page.value = 1
  load()
}

function goPage(p) {
  if (p < 1 || p > totalPages.value || p === page.value) return
  page.value = p
  load()
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

function openCreate() {
  editingItem.value = null
  showForm.value = true
}

function openEdit(item) {
  editingItem.value = item
  showForm.value = true
}

async function onSaved() {
  await load()
}

async function removeItem(item) {
  const ok = await confirmDialog({
    title: '删除这件物品？',
    message: `「${item.name}」会从公共物品库移除，之后生成清单时不再推荐。`,
    detail: '如果它已经出现在某份旅行清单或模板里，系统会阻止删除，避免历史数据丢失。',
    confirmText: '删除物品',
    tone: 'danger',
  })
  if (!ok) return
  try {
    await itemsApi.remove(item.id)
    toast.success(`已删除「${item.name}」`)
    if (items.value.length === 1 && page.value > 1) page.value -= 1
    await load()
  } catch (e) {
    toast.error(e.message || '删除失败，请稍后重试')
  }
}

onMounted(() => {
  loadCategories()
  load()
})

onBeforeUnmount(() => window.clearTimeout(searchTimer))
</script>

<style scoped>
.readonly-banner {
  margin-bottom: 16px;
}

.readonly-mark {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 32px;
  padding: 0 10px;
  border-radius: 8px;
  background: #e9eeeb;
  color: var(--muted);
  font-size: 12.5px;
  font-weight: 500;
}

.filter-card {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 9px;
  padding: 12px 14px;
  border-radius: 14px;
}

.filter-search {
  width: 218px;
  flex: 1 1 190px;
  max-width: 280px;
}

.filter-search .input {
  height: 38px;
  background: var(--surface-soft);
  border-color: var(--line);
}

.filter-search .input:focus {
  background: #fff;
}

.filter-select {
  width: 132px;
  height: 38px;
  font-size: 13px;
  flex-shrink: 0;
}

.filter-small {
  width: 114px;
}

.reset-btn {
  flex-shrink: 0;
}

.list-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 4px 10px;
  font-size: 12.5px;
  color: var(--muted);
}

.list-meta strong {
  color: var(--ink);
  font-weight: 600;
}

.meta-hint {
  color: var(--faint);
  font-size: 12px;
}

.table-card {
  overflow: hidden;
}

.table-state {
  padding: 8px;
}

.table-skeleton {
  padding: 8px 14px;
}

.sk-row {
  display: flex;
  align-items: center;
  gap: 28px;
  padding: 16px 4px;
  border-bottom: 1px solid #eef1ef;
}

.sk-row:last-child {
  border-bottom: 0;
}

.items-table th:first-child,
.items-table td:first-child {
  padding-left: 18px;
}

.items-table th:last-child,
.items-table td:last-child {
  padding-right: 18px;
}

.item-name-cell {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.item-ico {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 9px;
  background: var(--primary-softer);
  color: var(--primary);
  flex-shrink: 0;
}

.item-name-cell > span:last-child {
  display: flex;
  flex-direction: column;
  min-width: 0;
  line-height: 1.35;
}

.item-name-cell strong {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink);
}

.item-code {
  margin-top: 2px;
  font-size: 11px;
  color: var(--faint);
  font-family: var(--mono);
  letter-spacing: 0.03em;
}

.weight-cell {
  font-weight: 600;
  color: var(--ink-2);
}

.normal-text {
  font-size: 12.5px;
  color: var(--muted);
}

.list-cell {
  font-size: 12.5px;
  color: var(--ink-2);
  line-height: 1.65;
}

.row-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 2px;
}

.row-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  border-radius: 8px;
  color: var(--muted);
  transition: all 0.14s ease;
}

.row-btn:hover {
  background: var(--primary-soft);
  color: var(--primary);
}

.row-btn.danger:hover {
  background: var(--danger-soft);
  color: var(--danger);
}

@media (max-width: 980px) {
  .meta-hint {
    display: none;
  }
}

@media (max-width: 600px) {
  .filter-card {
    padding: 10px;
  }

  .filter-search {
    max-width: none;
    flex-basis: 100%;
  }

  .filter-select,
  .filter-small {
    flex: 1 1 calc(50% - 6px);
    width: auto;
    min-width: 0;
  }

  .reset-btn {
    width: 100%;
  }
}
</style>
