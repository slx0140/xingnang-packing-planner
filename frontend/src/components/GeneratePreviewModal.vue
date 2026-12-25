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
      <p>先确认必需品、季节与活动，再按天数和实时天气调整。主天气源不可用时会尝试备用源，仍失败则降级为季节规则，不会编造数据。</p>
    </div>

    <!-- 失败 -->
    <div v-else-if="error" class="gen-error">
      <EmptyState title="清单预览生成失败" :description="error" action-text="重新生成" @action="generate" />
    </div>

    <template v-else-if="preview">
      <!-- 天气与降权提示 -->
      <div class="banner gen-banner" :class="isLiveWeatherSource(preview.weatherSource) ? 'banner-teal' : 'banner-amber'">
        <CloudSun v-if="isLiveWeatherSource(preview.weatherSource)" :size="18" />
        <CloudOff v-else :size="18" />
        <div>
          <strong>{{ isLiveWeatherSource(preview.weatherSource) ? preview.weatherMessage : '未获取到天气，已按季节规则生成' }}</strong>
          <p v-if="preview.weatherSource === 'LIVE'">
            已根据目的地天气预报调整衣物、雨具或防晒；天气可能变化，出发前请再看一次最新预报。
          </p>
          <p v-else-if="preview.weatherSource === 'LIVE_BACKUP'">
            主天气源暂不可用，已切换备用天气预报源（仅覆盖今天起 3 天）调整衣物、雨具或防晒；天气可能变化，出发前请再看一次最新预报。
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

      <!-- 高风险遗漏检测 -->
      <div class="risk-box" :class="{ has: riskItems.length > 0 }" aria-live="polite">
        <div class="risk-head">
          <div class="risk-title">
            <ShieldAlert :size="15" />
            <strong>高风险遗漏检测</strong>
            <span v-if="riskChecking" class="risk-status"><LoaderCircle :size="13" class="spin" />正在检测…</span>
            <span v-else-if="riskError" class="risk-status risk-fail">检测暂不可用</span>
            <span v-else-if="riskItems.length" class="risk-status risk-count">发现 {{ riskItems.length }} 条需确认的遗漏</span>
            <span v-else class="risk-status">未发现高风险遗漏</span>
          </div>
          <button
            v-if="riskItems.length"
            type="button"
            class="btn btn-sm btn-primary"
            :disabled="riskApplying || riskChecking"
            @click="applyAllRisks"
          >
            <LoaderCircle v-if="riskApplying" :size="13" class="spin" />
            {{ riskApplying ? '正在补充…' : `全部补充（${riskItems.length} 项）` }}
          </button>
        </div>
        <div v-if="riskError" class="risk-error" role="alert">
          <span>{{ riskError }}</span>
          <button type="button" class="link-btn" :disabled="riskChecking" @click="recheckOmissions">重试</button>
        </div>
        <ul v-if="riskItems.length" class="risk-list">
          <li v-for="risk in riskItems" :key="risk.ruleId" class="risk-row">
            <div class="risk-main">
              <div class="risk-row-head">
                <span class="risk-level" :class="risk.severity === 'HIGH' ? 'high' : 'medium'">{{ risk.severity === 'HIGH' ? '高风险' : '中风险' }}</span>
                <strong>{{ risk.itemName }}</strong>
                <span class="risk-rule">{{ risk.ruleName }} · {{ risk.matchedText }}</span>
              </div>
              <p class="risk-msg">{{ risk.message }}</p>
            </div>
            <button
              type="button"
              class="btn btn-sm btn-secondary"
              :disabled="riskApplying || isApplyingRule(risk.ruleId)"
              @click="applyRisk(risk)"
            >
              <LoaderCircle v-if="isApplyingRule(risk.ruleId)" :size="13" class="spin" />
              {{ isApplyingRule(risk.ruleId) ? '补充中…' : '补充' }}
            </button>
          </li>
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

      <div v-if="dependencyRows.length" class="dep-bar">
        <strong>套装依赖已带入 {{ dependencyRows.length }} 项</strong>
        <span>{{ dependencyRows.map((r) => r.name).join('、') }}（来自 {{ depParents }}，可单独取消或移除）</span>
      </div>
      <div v-if="depTip" class="dep-tip" role="status">
        <span>{{ depTip }}</span>
        <button type="button" class="link-btn" @click="depTip = ''">知道了</button>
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
              :disabled="row.persisted"
              :aria-label="row.persisted ? `${row.name}已补充到清单` : (row.checked ? `取消选择${row.name}` : `选择${row.name}`)"
              :aria-pressed="row.checked"
              @click="toggleRow(row)"
            >
              <Check v-if="row.checked" :size="14" :stroke-width="2.6" />
            </button>

            <div class="pv-main" @click="toggleRow(row)">
              <div class="pv-title">
                <strong>{{ row.name }}</strong>
                <span v-if="row.source === 'USER_DEFAULT'" class="pv-badge personal">个人必带</span>
                <span v-else-if="row.source === 'DEPENDENCY'" class="pv-badge dep">依赖带入</span>
                <span v-else-if="row.source === 'OMISSION'" class="pv-badge omission">遗漏补充</span>
                <span v-else-if="row.essential" class="pv-badge essential">必需品</span>
                <span v-if="row.downweighted" class="pv-badge down">已降权</span>
                <span v-if="row.exists" class="pv-badge exists">清单已有 {{ row.existingQuantity }} 件</span>
              </div>
              <p class="pv-reason">{{ row.reason }}</p>
              <p v-if="row.parentName" class="pv-from">来自「{{ row.parentName }}」套装依赖</p>
              <p v-if="row.note" class="pv-from">备注：{{ row.note }}</p>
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
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import {
  CloudSun, CloudOff, TrendingDown, Info, LoaderCircle, CircleAlert, Check, Minus, Plus, ShieldAlert,
} from 'lucide-vue-next'
import BaseModal from './BaseModal.vue'
import EmptyState from './EmptyState.vue'
import CategoryIcon from './CategoryIcon.vue'
import { tripsApi } from '../api'
import { fmtWeight } from '../utils/format'
import { toast } from '../store/toast'

const isLiveWeatherSource = (source) => source === 'LIVE' || source === 'LIVE_BACKUP'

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
const depTip = ref('')
const riskItems = ref([])
const riskChecking = ref(false)
const riskError = ref('')
const riskApplying = ref(false)
const applyingRuleIds = ref([])
let riskTimer = null
let riskSeq = 0

const subtitle = computed(() => {
  if (loading.value) return '天气与规则匹配通常只需要几秒'
  if (!preview.value) return ''
  return `${preview.value.tripTitle} · 先预览，确认后才会写进清单`
})

const dependencyRows = computed(() => rows.value.filter((r) => r.source === 'DEPENDENCY'))
const depParents = computed(() => {
  const names = []
  for (const row of dependencyRows.value) {
    if (row.parentName && !names.includes(row.parentName)) names.push(row.parentName)
  }
  return names.join('、')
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
  scheduleRecheck()
}

function clearSelection() {
  rows.value.forEach((row) => { row.checked = false })
  scheduleRecheck()
}

function scheduleRecheck() {
  if (riskTimer) clearTimeout(riskTimer)
  riskTimer = setTimeout(() => { recheckOmissions() }, 260)
}

async function recheckOmissions() {
  if (!preview.value) return
  const seq = ++riskSeq
  riskChecking.value = true
  riskError.value = ''
  try {
    const items = rows.value.filter((r) => r.checked).map((r) => ({ name: r.name, category: r.category }))
    const list = await tripsApi.checkOmissions(props.tripId, items)
    if (seq !== riskSeq) return
    riskItems.value = (list || []).map((r) => ({ ...r }))
  } catch (e) {
    if (seq !== riskSeq) return
    riskError.value = e.message || '遗漏检测失败，请稍后重试'
  } finally {
    if (seq === riskSeq) riskChecking.value = false
  }
}

function isApplyingRule(ruleId) {
  return applyingRuleIds.value.includes(ruleId)
}

function itemKey(name, category) {
  return `${String(name || '').trim().toLowerCase()}|${String(category || '').trim()}`
}

function handleApplyResult(result) {
  const applied = result.appliedItems || []
  if (applied.length) {
    // apply-omissions 已直接写入 trip_item：在预览列表中补上/更新为“遗漏补充 + 清单已有”，避免重复保存时再次合并数量
    const risks = riskItems.value.slice()
    const next = rows.value.slice()
    for (const a of applied) {
      const risk = risks.find((r) => r.ruleId === a.ruleId) || {}
      const key = itemKey(a.itemName, a.category)
      const idx = next.findIndex((r) => itemKey(r.name, r.category) === key)
      if (idx > -1) {
        const old = next[idx]
        next[idx] = {
          ...old,
          source: 'OMISSION',
          checked: false,
          exists: true,
          existingQuantity: a.created ? 1 : (Number(old.existingQuantity) || 1),
          persisted: true,
        }
      } else {
        next.push({
          key: 'omission-' + a.ruleId,
          itemId: risk.itemId == null ? null : risk.itemId,
          name: a.itemName,
          category: a.category,
          quantity: 1,
          quantity0: 1,
          weight: Number(risk.weight || 0),
          essential: false,
          selected: false,
          checked: false,
          downweighted: false,
          exists: true,
          existingQuantity: 1,
          source: 'OMISSION',
          parentItemId: null,
          parentName: '',
          parentRef: null,
          depth: 0,
          persisted: true,
          reason: `已按遗漏规则「${risk.ruleName || a.itemName}」补充到清单，可在工作台继续调整`,
          note: risk.message ? `补充原因：${risk.message}` : '',
        })
      }
    }
    rows.value = next
  }
  const appliedIds = new Set(result.appliedRuleIds || [])
  riskItems.value = riskItems.value.filter((r) => !appliedIds.has(r.ruleId))
  const parts = []
  if (result.createdCount > 0) parts.push(`新增 ${result.createdCount} 项`)
  if (result.skippedCount > 0) parts.push(`${result.skippedCount} 项清单中已有`)
  toast.success(`已补充到清单（来源：遗漏补充）：${parts.join('，') || '没有变化'}；可在清单工作台查看`)
}

async function applyRisk(risk) {
  if (riskApplying.value || isApplyingRule(risk.ruleId)) return
  applyingRuleIds.value = [...applyingRuleIds.value, risk.ruleId]
  try {
    const result = await tripsApi.applyOmissions(props.tripId, {
      riskItems: [{ ruleId: risk.ruleId, itemName: risk.itemName, category: risk.category }],
    })
    handleApplyResult(result)
  } catch (e) {
    riskError.value = e.message || '补充遗漏项失败，请稍后重试'
    if (e.status === 400 || e.status === 404 || e.status === 409) scheduleRecheck()
  } finally {
    applyingRuleIds.value = applyingRuleIds.value.filter((id) => id !== risk.ruleId)
  }
}

async function applyAllRisks() {
  if (riskApplying.value || !riskItems.value.length) return
  riskApplying.value = true
  try {
    const result = await tripsApi.applyOmissions(props.tripId, { ruleIds: riskItems.value.map((r) => r.ruleId) })
    handleApplyResult(result)
  } catch (e) {
    riskError.value = e.message || '批量补充遗漏项失败，请稍后重试'
    scheduleRecheck()
  } finally {
    riskApplying.value = false
  }
}

function dependentsOf(row) {
  if (!row || row.itemId == null) return []
  return rows.value.filter((r) => r !== row && r.source === 'DEPENDENCY'
    && r.parentItemId != null && Number(r.parentItemId) === Number(row.itemId))
}

function toggleRow(row) {
  if (row.persisted) return
  row.checked = !row.checked
  if (!row.checked) {
    const deps = dependentsOf(row)
    if (deps.length) {
      depTip.value = `已取消「${row.name}」，它带入的 ${deps.length} 项依赖（${deps.map((d) => d.name).join('、')}）仍保留在预览中，可单独取消或移除。`
    }
  }
  scheduleRecheck()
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
  riskItems.value = []
  riskError.value = ''
  riskApplying.value = false
  applyingRuleIds.value = []
  saveError.value = ''
  try {
    const data = await tripsApi.generate(props.tripId)
    preview.value = data
    depTip.value = ''
    riskItems.value = (data.riskItems || []).map((r) => ({ ...r }))
    rows.value = (data.items || []).map((item) => ({
      ...item,
      parentName: item.parentName || '',
      note: item.note || '',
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
  const selected = rows.value.filter((r) => r.checked && !r.persisted)
  if (!selected.length) { saveError.value = '请至少勾选一项要加入清单的物品（已补充的遗漏项已在清单中）'; return }
  saveError.value = ''
  const ALLOWED = ['USER_DEFAULT', 'RULE', 'TEMPLATE', 'MANUAL', 'DEPENDENCY', 'OMISSION']
  const items = selected.map((row) => {
    const normalizedQty = Math.max(1, Math.min(99, Math.round(Number(row.quantity) || 1)))
    const normalizedWeight = Math.max(0, Math.min(20, Math.round(Number(row.weight || 0) * 100) / 100))
    let note = (row.note || '').trim()
    if (!note && row.itemId == null) note = row.reason || ''
    if (note.length > 120) note = note.slice(0, 120)
    const source = ALLOWED.includes(row.source) ? row.source : (row.itemId == null ? 'MANUAL' : 'RULE')
    return {
      itemId: row.itemId,
      name: row.name,
      category: row.category,
      quantity: normalizedQty,
      weight: normalizedWeight,
      source,
      note,
      parentItemId: source === 'DEPENDENCY' ? row.parentItemId : null,
      parentName: source === 'DEPENDENCY' ? (row.parentName || '') : '',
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

onBeforeUnmount(() => {
  if (riskTimer) clearTimeout(riskTimer)
})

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

.pv-badge.omission { background: #eef4fb; color: #3f6a9a; }

.pv-badge.exists {
  background: #ebeff0;
  color: var(--muted);
}

.pv-badge.dep {
  background: #e7eef4;
  color: #2f5a7a;
}

.pv-from {
  margin-top: 2px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--muted);
}

.risk-box {
  margin-top: 12px;
  padding: 11px 12px;
  border: 1px solid var(--line);
  border-radius: 10px;
  background: var(--surface-soft);
}

.risk-box.has {
  border-color: var(--amber-line);
  background: var(--surface-warm);
}

.risk-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 7px 10px;
}

.risk-title {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  font-size: 13px;
  color: var(--ink);
}

.risk-title svg {
  color: var(--muted);
}

.risk-box.has .risk-title svg {
  color: var(--amber);
}

.risk-title strong {
  font-weight: 600;
}

.risk-status {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: var(--muted);
}

.risk-status.risk-count,
.risk-status.risk-fail {
  color: var(--danger);
}

.risk-error {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: 7px;
  padding: 6px 9px;
  border: 1px solid var(--danger-line);
  border-radius: 7px;
  background: var(--danger-soft);
  font-size: 12px;
  color: var(--danger);
}

.risk-list {
  margin: 8px 0 0;
  padding: 0;
  list-style: none;
  border-top: 1px solid var(--line);
}

.risk-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
  padding: 8px 0;
  border-bottom: 1px solid var(--line);
}

.risk-row:last-child {
  border-bottom: 0;
  padding-bottom: 0;
}

.risk-main {
  min-width: 0;
}

.risk-row-head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px 7px;
}

.risk-level {
  display: inline-flex;
  align-items: center;
  height: 18px;
  padding: 0 6px;
  border-radius: 4px;
  font-size: 11px;
  font-weight: 600;
  line-height: 1;
}

.risk-level.high {
  background: var(--danger-soft);
  color: var(--danger);
}

.risk-level.medium {
  background: var(--amber-soft);
  color: var(--amber);
}

.risk-row-head strong {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink);
}

.risk-rule {
  font-size: 11.5px;
  color: var(--faint);
}

.risk-msg {
  margin-top: 2px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--ink-2);
}

.dep-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 4px 8px;
  margin-top: 12px;
  padding: 9px 12px;
  border: 1px solid var(--line);
  border-radius: 9px;
  background: var(--surface-soft);
  font-size: 12.5px;
  color: var(--muted);
}

.dep-bar strong {
  font-weight: 600;
  color: var(--ink-2);
}

.dep-tip {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: 8px;
  padding: 8px 12px;
  border: 1px solid var(--amber-line);
  border-radius: 9px;
  background: var(--amber-soft);
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--ink-2);
}

.dep-tip .link-btn {
  flex-shrink: 0;
  font-size: 12.5px;
  color: var(--amber);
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
