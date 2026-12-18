<template>
  <div class="ui-panel">
    <div class="ui-head">
      <div>
        <h2>我的必带物品</h2>
        <p>记下每次都带的物品。开启「默认带入」并保持启用后，生成新旅行清单时会自动加入预览，数量与重量按这里的设置。</p>
      </div>
      <button type="button" class="btn btn-primary ui-add-btn" @click="openCreate">
        <Plus :size="16" />添加物品
      </button>
    </div>

    <div class="ui-filter">
      <select v-model="filters.category" class="select ui-select" aria-label="按分类筛选">
        <option value="">全部分类</option>
        <option v-for="cat in categories" :key="cat.id" :value="cat.name">{{ cat.name }}</option>
      </select>
      <select v-model="filters.enabled" class="select ui-select ui-select-status" aria-label="按启用状态筛选">
        <option value="">全部状态</option>
        <option value="true">启用中</option>
        <option value="false">已停用</option>
      </select>
      <button type="button" class="btn btn-ghost btn-sm ui-reset" :disabled="!hasFilter || loading" @click="resetFilters">
        <RotateCcw :size="14" />重置
      </button>
    </div>

    <div class="ui-summary" role="status" aria-live="polite">
      <template v-if="error">
        <span class="ui-summary-sub">汇总暂不可用</span>
      </template>
      <template v-else-if="loaded">
        <span class="ui-summary-main">
          已启用必带 <strong class="num">{{ summary.autoIncludeCount }}</strong> 件，默认总重
          <strong class="num">{{ fmtWeight(summary.autoIncludeWeight) }}</strong>
        </span>
        <span class="ui-summary-sub">
          按“启用中且默认带入”的物品 × 默认数量统计 · 共 {{ summary.totalCount }} 条，启用 {{ summary.enabledCount }} 条，停用 {{ summary.disabledCount }} 条
        </span>
      </template>
      <span v-else class="ui-summary-sub">正在读取必带物品汇总…</span>
    </div>

    <div class="card ui-list-card">
      <div v-if="loading" class="ui-skeleton" aria-label="正在加载必带物品">
        <div v-for="n in 5" :key="n" class="sk-row">
          <div class="skeleton skeleton-text" style="width: 24%; height: 16px"></div>
          <div class="skeleton skeleton-text" style="width: 12%"></div>
          <div class="skeleton skeleton-text" style="width: 8%"></div>
          <div class="skeleton skeleton-text" style="width: 11%"></div>
          <div class="skeleton skeleton-text" style="width: 16%"></div>
          <div class="skeleton skeleton-text" style="width: 10%"></div>
        </div>
      </div>

      <div v-else-if="error" class="ui-state">
        <EmptyState title="必带物品加载失败" :description="error" action-text="重新加载" @action="load()" />
      </div>

      <div v-else-if="!items.length" class="ui-state">
        <EmptyState
          v-if="hasFilter"
          title="没有符合条件的必带物品"
          description="当前筛选条件下没有记录，换一个分类或启用状态看看，也可以重置筛选。"
          action-text="重置筛选"
          @action="resetFilters"
        />
        <EmptyState
          v-else
          title="还没有必带物品"
          description="还没有必带物品，添加身份证、充电器等常用物品；设好默认数量和单件重量，生成新清单时就能一键带入。"
          action-text="添加物品"
          show-plus
          @action="openCreate"
        />
      </div>

      <div v-else class="table-wrap">
        <table class="data-table ui-table">
          <thead>
            <tr>
              <th style="min-width: 150px">物品名称</th>
              <th style="width: 104px">分类</th>
              <th style="width: 72px">数量</th>
              <th style="width: 96px">单件重量</th>
              <th style="width: 96px">默认带入</th>
              <th style="width: 92px">启用</th>
              <th style="width: 84px; text-align: right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in items" :key="item.id" :class="{ 'row-off': !item.enabled }">
              <td class="cell-name" data-label="名称">
                <strong class="ui-name">{{ item.name }}</strong>
                <span v-if="item.note" class="ui-note">备注：{{ item.note }}</span>
              </td>
              <td data-label="分类">
                <span class="ui-cat"><CategoryIcon :name="item.category" :size="15" />{{ item.category }}</span>
              </td>
              <td data-label="数量"><span class="num ui-strong">{{ item.defaultQuantity }} 件</span></td>
              <td data-label="单件重量"><span class="num ui-strong">{{ fmtWeight(item.defaultWeight) }}</span></td>
              <td data-label="默认带入">
                <span v-if="item.alwaysInclude" class="tag tag-teal">默认带入</span>
                <span v-else class="ui-muted">不自动带入</span>
              </td>
              <td data-label="启用">
                <div class="ui-switch-cell">
                  <button
                    type="button"
                    role="switch"
                    class="switch"
                    :class="{ on: item.enabled, busy: togglingIds.has(item.id) }"
                    :aria-checked="item.enabled"
                    :aria-label="`${item.name}启用开关`"
                    :title="item.enabled ? '点击停用' : '点击启用'"
                    :disabled="togglingIds.has(item.id)"
                    @click="toggleEnabled(item)"
                  >
                    <span class="switch-knob"></span>
                  </button>
                  <span class="switch-text" :class="{ on: item.enabled }">{{ item.enabled ? '启用' : '停用' }}</span>
                </div>
              </td>
              <td class="cell-actions">
                <div class="row-actions">
                  <button type="button" class="row-btn" title="编辑" aria-label="编辑必带物品" @click="openEdit(item)">
                    <Pencil :size="15" />
                  </button>
                  <button type="button" class="row-btn danger" title="删除" aria-label="删除必带物品" @click="removeItem(item)">
                    <Trash2 :size="15" />
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <UserItemFormModal
      v-model="showForm"
      :item="editingItem"
      :categories="categories"
      @saved="onSaved"
      @edit-existing="onEditExisting"
    />
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { Plus, RotateCcw, Pencil, Trash2 } from 'lucide-vue-next'
import EmptyState from './EmptyState.vue'
import CategoryIcon from './CategoryIcon.vue'
import UserItemFormModal from './UserItemFormModal.vue'
import { categoriesApi, userItemsApi } from '../api'
import { confirmDialog } from '../store/confirm'
import { toast } from '../store/toast'
import { fmtWeight } from '../utils/format'

const items = ref([])
const categories = ref([])
const filters = reactive({ category: '', enabled: '' })
const loading = ref(true)
const loaded = ref(false)
const error = ref('')
const summary = reactive({
  total: 0,
  totalCount: 0,
  enabledCount: 0,
  disabledCount: 0,
  autoIncludeCount: 0,
  autoIncludeWeight: 0,
})
const showForm = ref(false)
const editingItem = ref(null)
const togglingIds = reactive(new Set())
let requestSeq = 0

const hasFilter = computed(() => Boolean(filters.category || filters.enabled !== ''))

async function load({ silent = false } = {}) {
  const seq = ++requestSeq
  if (!silent) {
    loading.value = true
    error.value = ''
  }
  try {
    const params = {}
    if (filters.category) params.category = filters.category
    if (filters.enabled !== '') params.enabled = filters.enabled === 'true'
    const data = await userItemsApi.list(params)
    if (seq !== requestSeq) return
    items.value = data.items || []
    summary.total = data.total || 0
    summary.totalCount = data.totalCount || 0
    summary.enabledCount = data.enabledCount || 0
    summary.disabledCount = data.disabledCount || 0
    summary.autoIncludeCount = data.autoIncludeCount || 0
    summary.autoIncludeWeight = Number(data.autoIncludeWeight || 0)
    loaded.value = true
    error.value = ''
  } catch (e) {
    if (seq !== requestSeq) return
    if (silent) {
      toast.error(e.message || '列表刷新失败，请稍后重试')
    } else {
      error.value = e.message || '必带物品加载失败，请稍后重试'
      items.value = []
    }
  } finally {
    if (seq === requestSeq) loading.value = false
  }
}

watch(
  () => [filters.category, filters.enabled],
  () => {
    load()
  }
)

function resetFilters() {
  if (!hasFilter.value) return
  filters.category = ''
  filters.enabled = ''
}

function openCreate() {
  editingItem.value = null
  showForm.value = true
}

function openEdit(item) {
  editingItem.value = item
  showForm.value = true
}

function onSaved() {
  load({ silent: true })
}

async function onEditExisting(item) {
  showForm.value = false
  editingItem.value = item
  await nextTick()
  showForm.value = true
}

async function toggleEnabled(item) {
  if (togglingIds.has(item.id)) return
  togglingIds.add(item.id)
  const target = !item.enabled
  try {
    const updated = await userItemsApi.toggle(item.id, target)
    const index = items.value.findIndex((row) => row.id === item.id)
    if (index > -1) items.value[index] = { ...items.value[index], ...updated }
    toast.success(target ? `已启用「${item.name}」` : `已停用「${item.name}」，不再自动带入新清单`)
    const hiddenByFilter = (filters.enabled === 'true' && !target) || (filters.enabled === 'false' && target)
    if (hiddenByFilter) await load()
    else await load({ silent: true })
  } catch (e) {
    toast.error(e.message || '状态切换失败，请稍后重试')
  } finally {
    togglingIds.delete(item.id)
  }
}

async function removeItem(item) {
  const ok = await confirmDialog({
    title: '删除这件必带物品？',
    message: `「${item.name}」会从我的必带物品中移除，之后生成新旅行清单时不再自动带入。`,
    detail: '已经保存到历史旅行清单里的物品不受影响，不会被一起删除。',
    confirmText: '删除物品',
    tone: 'danger',
  })
  if (!ok) return
  try {
    await userItemsApi.remove(item.id)
    toast.success(`已删除「${item.name}」`)
    await load({ silent: true })
  } catch (e) {
    toast.error(e.message || '删除失败，请稍后重试')
  }
}

onMounted(() => {
  categoriesApi
    .list()
    .then((data) => {
      categories.value = data || []
    })
    .catch(() => {
      toast.error('分类加载失败，请刷新页面后重试')
    })
  load()
})
</script>

<style scoped>
.ui-panel {
  display: flex;
  flex-direction: column;
}

.ui-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.ui-head h2 {
  font-size: 18px;
  font-weight: 700;
  color: var(--ink);
}

.ui-head p {
  max-width: 560px;
  margin-top: 5px;
  font-size: 13px;
  line-height: 1.7;
  color: var(--muted);
}

.ui-add-btn {
  flex-shrink: 0;
  margin-top: 2px;
}

.ui-filter {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 9px;
  margin-top: 18px;
}

.ui-select {
  width: 148px;
  height: 38px;
  font-size: 13px;
}

.ui-select-status {
  width: 120px;
}

.ui-reset {
  flex-shrink: 0;
}

.ui-summary {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: 4px 16px;
  margin-top: 14px;
  padding: 11px 14px;
  border: 1px solid var(--line);
  border-radius: 11px;
  background: var(--surface-soft);
}

.ui-summary-main {
  font-size: 13.5px;
  font-weight: 500;
  color: var(--ink-2);
}

.ui-summary-main strong {
  margin: 0 1px;
  font-size: 16px;
  font-weight: 700;
  color: var(--ink);
}

.ui-summary-sub {
  font-size: 12px;
  line-height: 1.6;
  color: var(--faint);
}

.ui-list-card {
  margin-top: 12px;
  overflow: hidden;
}

.ui-state {
  padding: 8px;
}

.ui-skeleton {
  padding: 8px 16px;
}

.sk-row {
  display: flex;
  align-items: center;
  gap: 24px;
  padding: 16px 0;
  border-bottom: 1px solid #eef1ef;
}

.sk-row:last-child {
  border-bottom: 0;
}

.ui-table th:first-child,
.ui-table td:first-child {
  padding-left: 16px;
}

.ui-table th:last-child,
.ui-table td:last-child {
  padding-right: 16px;
}

.ui-name {
  display: block;
  font-size: 13.5px;
  font-weight: 600;
  line-height: 1.5;
  color: var(--ink);
  word-break: break-word;
}

.ui-note {
  display: block;
  margin-top: 2px;
  font-size: 12px;
  line-height: 1.55;
  color: var(--faint);
  word-break: break-word;
}

.row-off .ui-name {
  color: var(--muted);
}

.ui-cat {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12.5px;
  color: var(--ink-2);
  white-space: nowrap;
}

.ui-cat svg {
  color: var(--muted);
  flex-shrink: 0;
}

.ui-strong {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink-2);
  white-space: nowrap;
}

.ui-muted {
  font-size: 12.5px;
  color: var(--faint);
  white-space: nowrap;
}

.ui-switch-cell {
  display: inline-flex;
  align-items: center;
  gap: 7px;
}

.switch {
  position: relative;
  width: 36px;
  height: 20px;
  padding: 0;
  border-radius: 10px;
  background: #c7d1cc;
  flex-shrink: 0;
  transition: background 0.16s ease;
}

.switch:hover:not(:disabled) {
  background: #b6c3bd;
}

.switch.on {
  background: var(--primary);
}

.switch.on:hover:not(:disabled) {
  background: var(--primary-hover);
}

.switch:focus-visible {
  outline: 2px solid var(--primary);
  outline-offset: 2px;
}

.switch:disabled {
  opacity: 0.6;
  cursor: wait;
}

.switch-knob {
  position: absolute;
  top: 2px;
  left: 2px;
  width: 16px;
  height: 16px;
  border-radius: 50%;
  background: #fff;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.18);
  transition: transform 0.16s ease;
}

.switch.on .switch-knob {
  transform: translateX(16px);
}

.switch-text {
  min-width: 26px;
  font-size: 12.5px;
  color: var(--faint);
}

.switch-text.on {
  font-weight: 600;
  color: var(--primary);
}

.cell-actions {
  text-align: right;
}

.row-actions {
  display: inline-flex;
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

@media (max-width: 720px) {
  .ui-head {
    flex-direction: column;
    gap: 12px;
  }

  .ui-add-btn {
    width: 100%;
    justify-content: center;
  }

  .ui-select,
  .ui-select-status {
    flex: 1 1 calc(50% - 5px);
    width: auto;
    min-width: 0;
  }

  .ui-reset {
    width: 100%;
  }

  .ui-summary {
    flex-direction: column;
    align-items: flex-start;
  }

  .ui-table,
  .ui-table tbody,
  .ui-table tr,
  .ui-table td {
    display: block;
    width: 100%;
  }

  .ui-table thead {
    display: none;
  }

  .ui-table tbody tr {
    padding: 12px 14px;
    border-bottom: 1px solid var(--line);
  }

  .ui-table tbody tr:last-child {
    border-bottom: 0;
  }

  .ui-table tbody tr:hover {
    background: transparent;
  }

  .ui-table td,
  .ui-table td:first-child,
  .ui-table td:last-child {
    display: flex;
    align-items: flex-start;
    gap: 8px;
    width: 100%;
    padding: 4px 0;
    border-bottom: 0;
    text-align: left;
  }

  .ui-table td::before {
    content: attr(data-label);
    flex: 0 0 68px;
    font-size: 12px;
    line-height: 1.65;
    color: var(--faint);
  }

  .ui-table td.cell-name {
    display: block;
    padding: 0 0 6px;
  }

  .ui-table td.cell-name::before,
  .ui-table td.cell-actions::before {
    content: none;
  }

  .ui-table td.cell-actions {
    justify-content: flex-end;
    padding-top: 6px;
  }

  .ui-table td .ui-muted,
  .ui-table td .ui-strong {
    white-space: normal;
  }
}
</style>
