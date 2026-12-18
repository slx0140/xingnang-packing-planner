<template>
  <BaseModal
    :model-value="modelValue"
    :title="loading ? '正在生成清单' : '清单生成预览'"
    :subtitle="subtitle"
    size="xl"
    :close-on-backdrop="!submitting"
    @update:model-value="close"
  >
    <!-- 加载中 -->
    <div v-if="loading" class="gen-loading">
      <span class="gen-spinner"><LoaderCircle :size="28" class="spin" /></span>
      <strong>正在匹配物品库并获取天气…</strong>
      <p>先确认必需品、季节与活动，再按天数和实时天气调整。天气获取失败时会自动降级为季节规则，不会编造数据。</p>
    </div>

    <!-- 失败 -->
    <div v-else-if="error" class="gen-error">
      <EmptyState title="清单预览生成失败" :description="error" action-text="重新生成" @action="generate" />
    </div>

    <template v-else-if="preview">
      <!-- 天气与降权提示 -->
      <div class="banner gen-banner" :class="preview.weatherSource === 'LIVE' ? 'banner-teal' : 'banner-amber'">
        <CloudSun v-if="preview.weatherSource === 'LIVE'" :size="18" />
        <CloudOff v-else :size="18" />
        <div>
          <strong>{{ preview.weatherSource === 'LIVE' ? preview.weatherMessage : '未获取到天气，已按季节规则生成' }}</strong>
          <p v-if="preview.weatherSource === 'LIVE'">
            已根据目的地天气预报调整衣物、雨具或防晒；天气可能变化，出发前请再看一次最新预报。
          </p>
          <p v-else>
            没有使用或编造天气数据，已按出发月份（{{ (preview.seasons || []).join('、') }}季）与活动标签匹配。
          </p>
        </div>
      </div>

      <div v-if="preview.downweightedCount > 0" class="banner banner-amber gen-banner">
        <TrendingDown :size="18" />
        <div>
          <strong>已参考过往复盘，{{ preview.downweightedCount }} 件物品降低了推荐权重</strong>
          <p>这些物品上次同类行程中没有用到，已排在分类末尾并默认不勾选；需要的话仍可手动勾选。证件、药品等必需品不参与降权。</p>
        </div>
      </div>

      <!-- 规则说明 -->
      <div class="rule-box">
        <div class="rule-head">
          <Info :size="15" />
          <span>本次生成依据</span>
          <div class="rule-tags">
            <span>{{ preview.days }} 天</span>
            <span>{{ (preview.seasons || []).join('、') }}季</span>
            <span v-for="act in preview.activities" :key="act">{{ act }}</span>
          </div>
        </div>
        <ul class="rule-notes">
          <li v-for="(note, idx) in preview.ruleNotes" :key="idx">{{ note }}</li>
        </ul>
      </div>

      <!-- 概览数字 -->
      <div class="preview-stats">
        <div class="pstat">
          <span>共建议</span>
          <strong class="num">{{ preview.totalCount }} <small>项</small></strong>
        </div>
        <div class="pstat">
          <span>当前已选</span>
          <strong class="num">{{ selectedCount }} <small>项</small></strong>
        </div>
        <div class="pstat">
          <span>本次新增</span>
          <strong class="num">{{ fmtWeight(selectedWeight) }}</strong>
        </div>
        <div class="pstat" :class="{ 'pstat-over': projectedOverweight }">
          <span>加入后总重 / 预算</span>
          <strong class="num">{{ fmtWeight(projectedWeight) }} <small>/ {{ fmtWeight(preview.budgetWeight) }}</small></strong>
        </div>
      </div>

      <div v-if="saveError" class="banner banner-danger gen-banner" role="alert">
        <CircleAlert :size="17" /><span>{{ saveError }}</span>
      </div>

      <div class="list-toolbar">
        <span class="list-count">清单明细（未勾选的不会保存）</span>
        <div class="list-tools">
          <button type="button" class="link-btn" @click="resetSelection">恢复默认选择</button>
          <span class="tool-sep">·</span>
          <button type="button" class="link-btn" @click="clearSelection">全部不选</button>
        </div>
      </div>

      <div class="preview-list">
        <template v-for="group in groups" :key="group.category">
          <div class="group-head">
            <span class="group-name"><CategoryIcon :name="group.category" :size="15" />{{ group.category }}</span>
            <span class="group-count">{{ group.items.length }} 项</span>
          </div>
          <div
            v-for="row in group.items"
            :key="row.key"
            class="pv-row"
            :class="{ checked: row.checked, down: row.downweighted, existing: row.exists }"
          >
            <button
              type="button"
              class="pv-check"
              :class="{ on: row.checked }"
              :aria-label="row.checked ? `取消选择${row.name}` : `选择${row.name}`"
              :aria-pressed="row.checked"
              @click="row.checked = !row.checked"
            >
              <Check v-if="row.checked" :size="14" :stroke-width="2.6" />
            </button>

            <div class="pv-main" @click="row.checked = !row.checked">
              <div class="pv-title">
                <strong>{{ row.name }}</strong>
                <span v-if="row.source === 'USER_DEFAULT'" class="pv-badge personal">个人必带</span>
                <span v-else-if="row.essential" class="pv-badge essential">必需品</span>
                <span v-if="row.downweighted" class="pv-badge down">已降权</span>
                <span v-if="row.exists" class="pv-badge exists">清单已有 {{ row.existingQuantity }} 件</span>
              </div>
              <p class="pv-reason">{{ row.reason }}</p>
            </div>

            <div class="pv-nums">
              <span class="pv-unit num">{{ fmtWeight(row.weight) }}/件</span>
              <div v-if="row.checked" class="qty-control" @click.stop>
                <button type="button" aria-label="减少数量" :disabled="row.quantity <= 1" @click="changeQty(row, -1)">
                  <Minus :size="14" />
                </button>
                <input
                  v-model.number="row.quantity"
                  type="number"
                  min="1"
                  max="99"
                  :aria-label="`${row.name}数量`"
                  @change="normalizeQty(row)"
                  @click.stop
                />
                <button type="button" aria-label="增加数量" :disabled="row.quantity >= 99" @click="changeQty(row, 1)">
                  <Plus :size="14" />
                </button>
              </div>
              <span v-else class="pv-qty-text num">× {{ row.quantity }}</span>
              <span v-if="row.checked" class="pv-sub num">{{ fmtWeight(Number(row.weight) * Number(row.quantity || 0)) }}</span>
            </div>
          </div>
        </template>
      </div>
    </template>

    <template v-if="!loading && !error && preview" #footer>
      <span class="foot-note">
        已选 <strong class="num">{{ selectedCount }}</strong> 项，预计新增 <strong class="num">{{ fmtWeight(selectedWeight) }}</strong>
        <template v-if="preview.existsCount > 0">；勾选已有物品会合并数量</template>
      </span>
      <button type="button" class="btn btn-secondary" :disabled="submitting" @click="close">取消</button>
      <button type="button" class="btn btn-primary" :disabled="submitting || selectedCount === 0" @click="save">
        <LoaderCircle v-if="submitting" :size="17" class="spin" />
        {{ submitting ? '正在加入…' : selectedCount === 0 ? '请先勾选物品' : `确认加入清单（${selectedCount} 项）` }}
      </button>
    </template>
  </BaseModal>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import {
  CloudSun, CloudOff, TrendingDown, Info, LoaderCircle, CircleAlert, Check, Minus, Plus,
} from 'lucide-vue-next'
import BaseModal from './BaseModal.vue'
import EmptyState from './EmptyState.vue'
import CategoryIcon from './CategoryIcon.vue'
import { tripsApi } from '../api'
import { fmtWeight } from '../utils/format'
import { toast } from '../store/toast'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  tripId: { type: [String, Number], required: true },
})
const emit = defineEmits(['update:modelValue', 'saved'])

const loading = ref(false)
const error = ref('')
const preview = ref(null)
const rows = ref([])
const submitting = ref(false)
const saveError = ref('')

const subtitle = computed(() => {
  if (loading.value) return '天气与规则匹配通常只需要几秒'
  if (!preview.value) return ''
  return `${preview.value.tripTitle} · 先预览，确认后才会写进清单`
})

const groups = computed(() => {
  const result = []
  const map = new Map()
  for (const row of rows.value) {
    if (!map.has(row.category)) {
      const group = { category: row.category, items: [] }
      map.set(row.category, group)
      result.push(group)
    }
    map.get(row.category).items.push(row)
  }
  return result
})

const selectedCount = computed(() => rows.value.filter((r) => r.checked).length)
const selectedWeight = computed(() => {
  let sum = 0
  for (const row of rows.value) {
    if (row.checked) sum += Number(row.weight) * Number(row.quantity || 0)
  }
  return Math.round(sum * 100) / 100
})
const projectedWeight = computed(() => {
  const base = preview.value ? Number(preview.value.existingWeight || 0) : 0
  return Math.round((base + selectedWeight.value) * 100) / 100
})
const projectedOverweight = computed(() => {
  if (!preview.value) return false
  return projectedWeight.value > Number(preview.value.budgetWeight || 0) + 0.0001
})

function close() {
  if (submitting.value) return
  emit('update:modelValue', false)
}

function resetSelection() {
  if (!preview.value) return
  rows.value.forEach((row) => {
    row.checked = row.selected
    row.quantity = row.quantity0
  })
  saveError.value = ''
}

function clearSelection() {
  rows.value.forEach((row) => { row.checked = false })
}

function changeQty(row, delta) {
  const next = Number(row.quantity || 1) + delta
  row.quantity = Math.max(1, Math.min(99, next))
}

function normalizeQty(row) {
  const n = Math.round(Number(row.quantity))
  row.quantity = Number.isFinite(n) ? Math.max(1, Math.min(99, n)) : 1
}

async function generate() {
  loading.value = true
  error.value = ''
  preview.value = null
  rows.value = []
  saveError.value = ''
  try {
    const data = await tripsApi.generate(props.tripId)
    preview.value = data
    rows.value = (data.items || []).map((item) => ({
      ...item,
      checked: Boolean(item.selected),
      quantity: Number(item.quantity) || 1,
      quantity0: Number(item.quantity) || 1,
    }))
  } catch (e) {
    error.value = e.message || '请稍后重试'
  } finally {
    loading.value = false
  }
}

async function save() {
  if (submitting.value || !preview.value) return
  const selected = rows.value.filter((r) => r.checked)
  if (!selected.length) return
  saveError.value = ''
  const items = selected.map((row) => {
    const normalizedQty = Math.max(1, Math.min(99, Math.round(Number(row.quantity) || 1)))
    let note = ''
    if (row.itemId == null) note = row.reason || ''
    return {
      itemId: row.itemId,
      name: row.name,
      category: row.category,
      quantity: normalizedQty,
      weight: Number(row.weight),
      source: row.source === 'USER_DEFAULT' ? 'USER_DEFAULT' : 'RULE',
      note,
    }
  })
  submitting.value = true
  try {
    const result = await tripsApi.batchSave(props.tripId, items)
    const parts = []
    if (result.createdCount > 0) parts.push(`新增 ${result.createdCount} 项`)
    if (result.mergedCount > 0) parts.push(`合并 ${result.mergedCount} 项`)
    toast.success(`清单已更新：${parts.join('，') || '没有变化'}`)
    emit('saved', result)
    emit('update:modelValue', false)
  } catch (e) {
    saveError.value = e.message || '加入清单失败，请稍后重试'
  } finally {
    submitting.value = false
  }
}

watch(
  () => props.modelValue,
  (open) => {
    if (open) generate()
  }
)
</script>

<style scoped>
.gen-loading {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  padding: 46px 24px 52px;
}

.gen-spinner {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 58px;
  height: 58px;
  border-radius: 16px;
  background: var(--primary-soft);
  color: var(--primary);
  margin-bottom: 16px;
}

.gen-loading strong {
  font-size: 15.5px;
  font-weight: 600;
  color: var(--ink);
}

.gen-loading p {
  max-width: 430px;
  margin-top: 8px;
  font-size: 13px;
  line-height: 1.75;
  color: var(--muted);
}

.gen-banner {
  margin-bottom: 11px;
}

.gen-banner strong {
  display: block;
  font-size: 13.5px;
  font-weight: 600;
  line-height: 1.5;
}

.gen-banner p {
  margin-top: 2px;
  font-size: 12.5px;
  line-height: 1.65;
  opacity: 0.86;
}

.rule-box {
  margin-top: 12px;
  padding: 12px 14px;
  border-radius: 11px;
  background: var(--surface-soft);
  border: 1px solid var(--line);
}

.rule-head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ink-2);
}

.rule-head svg {
  color: var(--muted);
}

.rule-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
  margin-left: 4px;
}

.rule-tags span {
  padding: 0 6px;
  border-radius: 4px;
  background: #e9efeb;
  color: var(--ink-2);
  font-size: 11.5px;
  font-weight: 500;
  line-height: 1.7;
}

.rule-notes {
  margin-top: 7px;
  padding-left: 16px;
  list-style: disc;
  font-size: 12.5px;
  line-height: 1.75;
  color: var(--muted);
}

.preview-stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 1px;
  margin-top: 14px;
  border: 1px solid var(--line);
  border-radius: 11px;
  background: var(--line);
  overflow: hidden;
}

.pstat {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 11px 13px;
  background: #fff;
}

.pstat span {
  font-size: 12px;
  color: var(--faint);
}

.pstat strong {
  font-size: 18px;
  font-weight: 700;
  color: var(--ink);
  line-height: 1.35;
  white-space: nowrap;
}

.pstat strong small {
  font-size: 12px;
  font-weight: 500;
  color: var(--muted);
}

.pstat-over {
  background: #fff8f7;
}

.pstat-over strong {
  color: var(--danger);
}

.list-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin: 16px 0 8px;
}

.list-count {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ink-2);
}

.list-tools {
  display: flex;
  align-items: center;
  gap: 6px;
}

.list-tools .link-btn {
  font-size: 12.5px;
  font-weight: 500;
}

.tool-sep {
  color: var(--faint);
}

.preview-list {
  max-height: 356px;
  overflow-y: auto;
  border: 1px solid var(--line);
  border-radius: 11px;
  background: #fff;
}

.group-head {
  position: sticky;
  top: 0;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 7px 13px;
  background: #f5f8f6;
  border-bottom: 1px solid var(--line);
}

.group-name {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ink-2);
}

.group-name svg {
  color: var(--primary);
}

.group-count {
  font-size: 11.5px;
  color: var(--faint);
}

.pv-row {
  display: flex;
  align-items: flex-start;
  gap: 11px;
  padding: 11px 13px;
  border-bottom: 1px solid #f0f3f1;
  transition: background 0.14s ease;
}

.pv-row:last-child {
  border-bottom: 0;
}

.pv-row.checked {
  background: #fcfdfc;
}

.pv-row.down {
  background: #fffdf9;
}

.pv-row.down.checked {
  background: #fdf9f2;
}

.pv-check {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 19px;
  height: 19px;
  margin-top: 2px;
  border-radius: 6px;
  border: 1.5px solid #b9c7c0;
  background: #fff;
  color: #fff;
  flex-shrink: 0;
  transition: all 0.14s ease;
}

.pv-check:hover {
  border-color: var(--primary);
}

.pv-check.on {
  background: var(--primary);
  border-color: var(--primary);
}

.pv-main {
  flex: 1 1 auto;
  min-width: 0;
  cursor: pointer;
}

.pv-title {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px 7px;
}

.pv-title strong {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink);
}

.pv-row:not(.checked) .pv-title strong {
  color: var(--muted);
}

.pv-badge {
  display: inline-flex;
  align-items: center;
  height: 19px;
  padding: 0 6px;
  border-radius: 4px;
  font-size: 11px;
  font-weight: 600;
  line-height: 1;
  white-space: nowrap;
}

.pv-badge.essential {
  background: var(--amber-soft);
  color: var(--amber);
}

.pv-badge.personal {
  background: var(--primary-soft);
  color: var(--primary);
}

.pv-badge.down {
  background: #f7ead9;
  color: #8a531d;
}

.pv-badge.exists {
  background: #ebeff0;
  color: var(--muted);
}

.pv-reason {
  margin-top: 3px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--faint);
}

.pv-nums {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 3px;
  flex-shrink: 0;
  min-width: 138px;
}

.pv-unit {
  font-size: 11.5px;
  color: var(--faint);
  white-space: nowrap;
}

.pv-qty-text {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--muted);
}

.pv-sub {
  font-size: 12px;
  font-weight: 600;
  color: var(--ink-2);
}

.pv-nums .qty-control {
  height: 30px;
}

.pv-nums .qty-control button {
  width: 27px;
}

.pv-nums .qty-control input {
  width: 32px;
  font-size: 12.5px;
}

.foot-note strong {
  color: var(--ink-2);
  font-weight: 600;
}

@media (max-width: 720px) {
  .preview-stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .preview-list {
    max-height: 44vh;
  }

  .pv-row {
    flex-wrap: wrap;
  }

  .pv-nums {
    flex-direction: row;
    align-items: center;
    gap: 8px;
    margin-left: 30px;
    min-width: 0;
    width: calc(100% - 30px);
  }

  .pv-nums .pv-unit {
    margin-right: auto;
  }
}
</style>
