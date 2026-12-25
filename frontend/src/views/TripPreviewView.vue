<template>
  <div class="page tp-page">
    <div class="tp-topline">
      <router-link :to="`/trips/${tripId}`" class="back-link"><ArrowLeft :size="17" />返回清单工作台</router-link>
      <span class="tp-step">清单预览 · 确认后才会写入清单</span>
    </div>

    <!-- 加载 -->
    <div v-if="bootLoading" class="tp-loading">
      <div class="skeleton skeleton-text" style="width: 150px; height: 24px"></div>
      <div class="skeleton" style="height: 150px; border-radius: 16px; margin-top: 16px"></div>
      <div class="tp-loading-row">
        <span class="tp-spinner"><LoaderCircle :size="26" class="spin" /></span>
        <div>
          <strong>正在匹配物品库并获取天气…</strong>
          <p>先带入你启用并设为“默认带入”的个人必带，再按天数、季节与活动匹配公共物品。天气获取失败时会自动降级为季节规则。</p>
        </div>
      </div>
      <div class="skeleton" style="height: 320px; border-radius: 16px; margin-top: 14px"></div>
    </div>

    <!-- 加载失败 -->
    <div v-else-if="loadError" class="card" style="margin-top: 40px">
      <EmptyState title="清单预览生成失败" :description="loadError" action-text="重新生成" @action="generate">
        <router-link v-if="/日期/.test(loadError)" :to="`/trips/${tripId}/edit?copy=1`" class="btn btn-primary">补充行程日期</router-link>
        <router-link :to="`/trips/${tripId}`" class="btn btn-secondary">返回清单工作台</router-link>
      </EmptyState>
    </div>

    <template v-else-if="trip && preview">
      <!-- 行程与预览概览 -->
      <section class="card tp-head">
        <div class="tp-head-main">
          <h1>清单生成预览</h1>
          <p class="tp-meta">
            <MapPin :size="15" />
            <span>{{ trip.title }}</span>
            <i>·</i>
            <span>{{ trip.destination }}</span>
            <i>·</i>
            <span>{{ fmtDateRange(trip.startDate, trip.endDate) }}</span>
            <i>·</i>
            <span>{{ preview.days }} 天</span>
            <i>·</i>
            <span>{{ trip.transport }}</span>
          </p>
          <div class="tp-tags">
            <span v-for="act in preview.activities || []" :key="act" class="tp-act">{{ act }}</span>
          </div>
        </div>
        <div class="tp-stats">
          <div class="tp-stat">
            <span>共建议</span>
            <strong class="num">{{ preview.totalCount }} <small>项</small></strong>
          </div>
          <div class="tp-stat">
            <span>当前已选</span>
            <strong class="num">{{ selectedCount }} <small>项</small></strong>
          </div>
          <div class="tp-stat">
            <span>本次新增</span>
            <strong class="num">{{ fmtWeight(selectedWeight) }}</strong>
          </div>
          <div class="tp-stat" :class="{ over: projectedOverweight }">
            <span>加入后总重 / 预算</span>
            <strong class="num">{{ fmtWeight(projectedWeight) }} <small>/ {{ fmtWeight(preview.budgetWeight) }}</small></strong>
          </div>
        </div>
      </section>

      <!-- 天气提示 -->
      <div class="banner tp-banner" :class="isLiveWeatherSource(preview.weatherSource) ? 'banner-teal' : 'banner-amber'">
        <CloudSun v-if="isLiveWeatherSource(preview.weatherSource)" :size="18" />
        <CloudOff v-else :size="18" />
        <div>
          <strong>{{ isLiveWeatherSource(preview.weatherSource) ? preview.weatherMessage : '未获取到天气，已按季节规则生成' }}</strong>
          <p v-if="preview.weatherSource === 'LIVE'">已根据目的地天气预报调整衣物、雨具或防晒；天气可能变化，出发前请再看一次最新预报。</p>
          <p v-else-if="preview.weatherSource === 'LIVE_BACKUP'">主天气源暂不可用，已切换备用天气预报源（仅覆盖今天起 3 天）调整衣物、雨具或防晒；天气可能变化，出发前请再看一次最新预报。</p>
          <p v-else>没有使用或编造天气数据，已按出发月份（{{ (preview.seasons || []).join('、') }}季）与活动标签匹配。</p>
        </div>
      </div>

      <div v-if="preview.downweightedCount > 0" class="banner banner-amber tp-banner">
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
            <span v-for="act in preview.activities || []" :key="act">{{ act }}</span>
          </div>
        </div>
        <ul class="rule-notes">
          <li v-for="(note, idx) in preview.ruleNotes" :key="idx">{{ note }}</li>
        </ul>
      </div>

      <!-- 高风险遗漏检测 -->
      <section class="risk-panel" :class="{ has: riskItems.length > 0 }" aria-live="polite">
        <div class="risk-head">
          <div class="risk-title">
            <ShieldAlert :size="16" />
            <strong>高风险遗漏检测</strong>
            <span v-if="riskChecking" class="risk-status"><LoaderCircle :size="13" class="spin" />正在按当前勾选重新检测…</span>
            <span v-else-if="riskError" class="risk-status risk-fail">检测暂不可用</span>
            <span v-else-if="riskItems.length" class="risk-status risk-count">发现 {{ riskItems.length }} 条需确认的遗漏</span>
            <span v-else class="risk-status">未发现高风险遗漏</span>
          </div>
          <div v-if="riskItems.length" class="risk-head-actions">
            <button type="button" class="btn btn-sm btn-primary" :disabled="riskApplying || riskChecking" @click="applyAllRisks">
              <LoaderCircle v-if="riskApplying" :size="14" class="spin" />
              {{ riskApplying ? '正在补充…' : `全部补充（${riskItems.length} 项）` }}
            </button>
          </div>
        </div>
        <p class="risk-desc">按交通方式、天数、活动标签与目的地类型匹配已启用的遗漏规则；只提示、不自动插入预览或清单，确认后按“遗漏补充”写入清单（同名同分类不重复）。</p>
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
                <span class="risk-cat">{{ risk.category }}</span>
                <span class="risk-rule">{{ risk.ruleName }} · {{ risk.matchedText }}</span>
              </div>
              <p class="risk-msg">{{ risk.message }}</p>
            </div>
            <button
              type="button"
              class="btn btn-sm btn-secondary risk-apply"
              :disabled="riskApplying || isApplyingRule(risk.ruleId)"
              @click="applyRisk(risk)"
            >
              <LoaderCircle v-if="isApplyingRule(risk.ruleId)" :size="13" class="spin" />
              {{ isApplyingRule(risk.ruleId) ? '补充中…' : '补充' }}
            </button>
          </li>
        </ul>
      </section>

      <div v-if="saveError" class="banner banner-danger tp-banner" role="alert">
        <CircleAlert :size="17" /><span>{{ saveError }}</span>
      </div>

      <!-- 预览列表 -->
      <section class="card tp-list-card">
        <div class="tp-toolbar">
          <span class="tp-list-count">预览明细（未勾选的不会保存，可调整数量、添加或移除物品）</span>
          <div class="tp-tools">
            <template v-if="dependencyRows.length">
              <button type="button" class="pv-filter-btn" :class="{ on: !depOnly }" :aria-pressed="!depOnly" @click="depOnly = false">全部 {{ rows.length }}</button>
              <button type="button" class="pv-filter-btn" :class="{ on: depOnly }" :aria-pressed="depOnly" @click="depOnly = true">依赖带入 {{ dependencyRows.length }}</button>
              <span class="tool-sep">·</span>
            </template>
            <button type="button" class="btn btn-sm btn-primary" @click="openAdd">
              <Plus :size="14" />添加物品
            </button>
            <button type="button" class="link-btn" :disabled="saving" @click="generate">恢复默认建议</button>
            <span class="tool-sep">·</span>
            <button type="button" class="link-btn" :disabled="saving" @click="clearSelection">全部不选</button>
          </div>
        </div>

        <div v-if="dependencyRows.length" class="dep-bar">
          <strong>套装依赖已带入 {{ dependencyRows.length }} 项</strong>
          <span>{{ dependencyRows.map((r) => r.name).join('、') }}（来自 {{ depParents }}，可单独取消或移除）</span>
        </div>
        <div v-if="depTip" class="dep-tip" role="status">
          <span>{{ depTip }}</span>
          <button type="button" class="link-btn" @click="depTip = ''">知道了</button>
        </div>

        <!-- 添加物品表单 -->
        <form v-if="showAdd" class="tp-add-form" novalidate @submit.prevent="submitAdd">
          <div class="tp-add-head">
            <strong>添加预览项</strong>
            <span>预览里新增的物品保存后来源记为“手动添加”</span>
          </div>
          <div class="tp-add-grid">
            <label class="field">
              <span>物品名称<span class="req">*</span></span>
              <input
                id="tp-add-name"
                ref="addNameInput"
                v-model="addForm.name"
                class="input"
                type="text"
                maxlength="30"
                placeholder="例如：折叠拖鞋"
                :class="{ invalid: addError && !addForm.name.trim() }"
                @input="addError = ''"
              />
            </label>
            <label class="field">
              <span>分类<span class="req">*</span></span>
              <select
                id="tp-add-category"
                v-model="addForm.category"
                class="select"
                :class="{ invalid: addError && !addForm.category }"
                @change="addError = ''"
              >
                <option value="">请选择分类</option>
                <option v-for="c in categories" :key="c.id || c.name" :value="c.name">{{ c.name }}</option>
              </select>
            </label>
            <label class="field">
              <span>数量<span class="req">*</span></span>
              <input
                id="tp-add-qty"
                v-model.number="addForm.quantity"
                class="input"
                type="number"
                min="1"
                max="99"
                step="1"
                :class="{ invalid: addError && !qtyValid }"
                @input="addError = ''"
              />
            </label>
            <label class="field">
              <span>单件重量（kg）<span class="req">*</span></span>
              <input
                id="tp-add-weight"
                v-model="addForm.weight"
                class="input"
                type="number"
                min="0.01"
                max="20"
                step="0.01"
                placeholder="0.01~20"
                :class="{ invalid: addError && !weightValid }"
                @input="addError = ''"
              />
            </label>
            <label class="field tp-add-note">
              <span>备注</span>
              <input
                id="tp-add-note"
                v-model="addForm.note"
                class="input"
                type="text"
                maxlength="120"
                placeholder="可不填，例如：放随身包里"
              />
            </label>
            <div class="tp-add-actions">
              <button type="button" class="btn btn-sm btn-ghost" :disabled="false" @click="cancelAdd">取消</button>
              <button type="submit" class="btn btn-sm btn-primary">加入预览</button>
            </div>
          </div>
          <p v-if="addError" class="tp-add-error" role="alert">{{ addError }}</p>
        </form>

        <!-- 空预览 -->
        <EmptyState
          v-if="rows.length === 0"
          title="预览里还没有物品"
          description="可以重新按规则生成默认建议，或手动添加要带的物品；至少保留一项后才能加入清单。"
        >
          <button type="button" class="btn btn-primary" @click="generate">
            <Sparkles :size="16" />恢复默认建议
          </button>
          <button type="button" class="btn btn-secondary" @click="openAdd">
            <Plus :size="16" />添加物品
          </button>
        </EmptyState>

        <div v-else class="preview-list">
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
                  <span v-else-if="row.source === 'MANUAL'" class="pv-badge manual">手动添加</span>
                  <span v-else-if="row.source === 'OMISSION'" class="pv-badge omission">遗漏补充</span>
                  <span v-else-if="row.essential" class="pv-badge essential">必需品</span>
                  <span v-if="row.downweighted" class="pv-badge down">已降权</span>
                  <span v-if="row.exists" class="pv-badge exists">清单已有 {{ row.existingQuantity }} 件</span>
                </div>
                <p class="pv-reason">{{ row.reason }}</p>
                <p v-if="row.parentName" class="pv-from">来自「{{ row.parentName }}」套装依赖</p>
                <p v-if="row.note" class="pv-note">备注：{{ row.note }}</p>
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

              <button
                v-if="!row.persisted"
                type="button"
                class="pv-remove"
                :aria-label="`移除预览项${row.name}`"
                title="从预览中移除"
                @click.stop="removeRow(row.key)"
              >
                <Trash2 :size="15" />
              </button>
            </div>
          </template>
        </div>
      </section>

      <!-- 底部操作条 -->
      <div class="tp-foot card">
        <span class="foot-note">
          已选 <strong class="num">{{ selectedCount }}</strong> 项，预计新增 <strong class="num">{{ fmtWeight(selectedWeight) }}</strong>
          <template v-if="preview.existsCount > 0">；勾选已有物品会合并数量</template>
        </span>
        <div class="tp-foot-actions">
          <router-link :to="`/trips/${tripId}`" class="btn btn-secondary">取消，暂不保存</router-link>
          <button type="button" class="btn btn-primary" :disabled="saving" @click="save">
            <LoaderCircle v-if="saving" :size="17" class="spin" />
            {{ saving ? '正在加入…' : (selectedCount === 0 ? '确认加入清单' : `确认加入清单（${selectedCount} 项）`) }}
          </button>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft, MapPin, LoaderCircle, CloudSun, CloudOff, TrendingDown, Info,
  CircleAlert, Check, Minus, Plus, Trash2, Sparkles, ShieldAlert,
} from 'lucide-vue-next'
import EmptyState from '../components/EmptyState.vue'
import CategoryIcon from '../components/CategoryIcon.vue'
import { tripsApi, categoriesApi } from '../api'
import { fmtWeight, fmtDateRange } from '../utils/format'
import { toast } from '../store/toast'

const isLiveWeatherSource = (source) => source === 'LIVE' || source === 'LIVE_BACKUP'

const route = useRoute()
const router = useRouter()
const tripId = computed(() => route.params.id)

const bootLoading = ref(true)
const loadError = ref('')
const trip = ref(null)
const preview = ref(null)
const rows = ref([])
const categories = ref([])
const saving = ref(false)
const saveError = ref('')
const depOnly = ref(false)
const depTip = ref('')
const riskItems = ref([])
const riskChecking = ref(false)
const riskError = ref('')
const riskApplying = ref(false)
const applyingRuleIds = ref([])
let riskTimer = null
let riskSeq = 0

const showAdd = ref(false)
const addError = ref('')
const addNameInput = ref(null)
const addForm = reactive({ name: '', category: '', quantity: 1, weight: '', note: '' })

const qtyValid = computed(() => {
  const n = Number(addForm.quantity)
  return Number.isInteger(n) && n >= 1 && n <= 99
})
const weightValid = computed(() => {
  if (addForm.weight === '' || addForm.weight === null) return false
  const n = Number(addForm.weight)
  return Number.isFinite(n) && n >= 0.01 && n <= 20.0001
})

const dependencyRows = computed(() => rows.value.filter((r) => r.source === 'DEPENDENCY'))
const depParents = computed(() => {
  const names = []
  for (const row of dependencyRows.value) {
    if (row.parentName && !names.includes(row.parentName)) names.push(row.parentName)
  }
  return names.join('、')
})
const visibleRows = computed(() => (depOnly.value ? dependencyRows.value : rows.value))

const groups = computed(() => {
  const result = []
  const map = new Map()
  for (const row of visibleRows.value) {
    if (!map.has(row.category)) {
      const group = { category: row.category, items: [] }
      map.set(row.category, group)
      result.push(group)
    }
    map.get(row.category).items.push(row)
  }
  return result
})

const selectedRows = computed(() => rows.value.filter((r) => r.checked))
const selectedCount = computed(() => selectedRows.value.length)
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

function applyPreview(data) {
  preview.value = data
  depOnly.value = false
  depTip.value = ''
  riskError.value = ''
  riskApplying.value = false
  applyingRuleIds.value = []
  riskItems.value = (data.riskItems || []).map((r) => ({ ...r }))
  rows.value = (data.items || []).map((item) => ({
    ...item,
    parentName: item.parentName || '',
    note: item.note || '',
    checked: Boolean(item.selected),
    quantity: Number(item.quantity) || 1,
    quantity0: Number(item.quantity) || 1,
  }))
}

function dependentsOf(row) {
  if (!row || row.itemId == null) return []
  return rows.value.filter((r) => r !== row && r.source === 'DEPENDENCY'
    && r.parentItemId != null && Number(r.parentItemId) === Number(row.itemId))
}

function toggleRow(row) {
  if (row.persisted) return
  row.checked = !row.checked
  saveError.value = ''
  if (!row.checked) {
    const deps = dependentsOf(row)
    if (deps.length) {
      depTip.value = `已取消「${row.name}」，它带入的 ${deps.length} 项依赖（${deps.map((d) => d.name).join('、')}）仍保留在预览中，可单独取消或移除。`
    }
  }
  scheduleRecheck()
}

function scheduleRecheck() {
  if (riskTimer) clearTimeout(riskTimer)
  riskTimer = setTimeout(() => { recheckOmissions() }, 260)
}

async function recheckOmissions() {
  if (!trip.value) return
  const seq = ++riskSeq
  riskChecking.value = true
  riskError.value = ''
  try {
    const items = rows.value.filter((r) => r.checked).map((r) => ({ name: r.name, category: r.category }))
    const list = await tripsApi.checkOmissions(tripId.value, items)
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
    if (depOnly.value && !dependencyRows.value.length) depOnly.value = false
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
    const result = await tripsApi.applyOmissions(tripId.value, {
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
    const result = await tripsApi.applyOmissions(tripId.value, {
      ruleIds: riskItems.value.map((r) => r.ruleId),
    })
    handleApplyResult(result)
  } catch (e) {
    riskError.value = e.message || '批量补充遗漏项失败，请稍后重试'
    scheduleRecheck()
  } finally {
    riskApplying.value = false
  }
}

async function generate() {
  bootLoading.value = true
  loadError.value = ''
  saveError.value = ''
  showAdd.value = false
  try {
    const data = await tripsApi.generate(tripId.value)
    applyPreview(data)
  } catch (e) {
    loadError.value = e.status === 404 || e.status === 403 || e.status === 400
      ? (e.message || '请稍后重试')
      : (e.message || '生成清单预览失败，请稍后重试')
  } finally {
    bootLoading.value = false
  }
}

function clearSelection() {
  rows.value.forEach((row) => { row.checked = false })
  saveError.value = ''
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

function removeRow(key) {
  const target = rows.value.find((r) => r.key === key)
  const deps = target ? dependentsOf(target) : []
  rows.value = rows.value.filter((r) => r.key !== key)
  saveError.value = ''
  if (depOnly.value && !dependencyRows.value.length) depOnly.value = false
  if (deps.length) {
    depTip.value = `已移除「${target.name}」，它带入的 ${deps.length} 项依赖（${deps.map((d) => d.name).join('、')}）仍保留在预览中，可单独取消或移除。`
  }
  scheduleRecheck()
}

function openAdd() {
  addError.value = ''
  showAdd.value = true
  if (!addForm.category && categories.value.length) {
    addForm.category = ''
  }
  nextTick(() => {
    if (addNameInput.value) addNameInput.value.focus()
  })
}

function cancelAdd() {
  showAdd.value = false
  addError.value = ''
}

function submitAdd() {
  addError.value = ''
  const name = addForm.name.trim()
  const category = addForm.category
  if (!name) {
    addError.value = '请填写物品名称'
    nextTick(() => addNameInput.value && addNameInput.value.focus())
    return
  }
  if (name.length > 30) {
    addError.value = '物品名称不能超过 30 个字'
    return
  }
  if (!category) {
    addError.value = '请选择物品分类'
    return
  }
  if (!qtyValid.value) {
    addError.value = '数量需为 1 到 99 的整数'
    return
  }
  if (!weightValid.value) {
    addError.value = '单件重量需在 0.01kg 到 20kg 之间'
    return
  }
  if (addForm.note && addForm.note.length > 120) {
    addError.value = '备注不能超过 120 个字'
    return
  }
  const key = `${name.trim().toLowerCase()}|${category}`
  const dup = rows.value.find((r) => `${String(r.name || '').trim().toLowerCase()}|${r.category}` === key)
  if (dup) {
    addError.value = `预览中已有「${dup.name}」，可直接调整它的数量`
    return
  }
  const weight = Math.round(Number(addForm.weight) * 100) / 100
  rows.value = [
    ...rows.value,
    {
      key: 'm' + Date.now() + Math.floor(Math.random() * 1000),
      itemId: null,
      name,
      category,
      quantity: Math.round(Number(addForm.quantity)),
      weight,
      essential: false,
      selected: true,
      checked: true,
      reason: '手动添加到本次预览',
      downweighted: false,
      exists: false,
      existingQuantity: 0,
      source: 'MANUAL',
      note: (addForm.note || '').trim(),
    },
  ]
  addForm.name = ''
  addForm.category = ''
  addForm.quantity = 1
  addForm.weight = ''
  addForm.note = ''
  showAdd.value = false
  scheduleRecheck()
}

async function save() {
  if (saving.value) return
  saveError.value = ''
  const chosen = rows.value.filter((r) => r.checked && !r.persisted)
  if (rows.value.length === 0) {
    saveError.value = '预览中没有可加入清单的物品，请先添加物品或恢复默认建议'
    return
  }
  if (chosen.length === 0) {
    saveError.value = '请先勾选至少一项要加入清单的物品；如果都不需要，可点“取消，暂不保存”'
    return
  }
  const ALLOWED = ['USER_DEFAULT', 'RULE', 'TEMPLATE', 'MANUAL', 'DEPENDENCY', 'OMISSION']
  const items = chosen.map((row) => {
    const normalizedQty = Math.max(1, Math.min(99, Math.round(Number(row.quantity) || 1)))
    const normalizedWeight = Math.max(0.01, Math.min(20, Math.round(Number(row.weight || 0.01) * 100) / 100))
    const source = ALLOWED.includes(row.source) ? row.source : (row.itemId == null ? 'MANUAL' : 'RULE')
    let note = (row.note || '').trim()
    if (!note && row.itemId == null && source !== 'MANUAL') note = row.reason || ''
    if (note.length > 120) note = note.slice(0, 120)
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
  saving.value = true
  try {
    const result = await tripsApi.batchSave(tripId.value, items)
    const parts = []
    if (result.createdCount > 0) parts.push(`新增 ${result.createdCount} 项`)
    if (result.mergedCount > 0) parts.push(`合并 ${result.mergedCount} 项`)
    toast.success(`清单已保存：${parts.join('，') || '没有变化'}`)
    router.replace(`/trips/${tripId.value}`)
  } catch (e) {
    saveError.value = e.message || '加入清单失败，请稍后重试'
    window.scrollTo({ top: 0, behavior: 'smooth' })
  } finally {
    saving.value = false
  }
}

onBeforeUnmount(() => {
  if (riskTimer) clearTimeout(riskTimer)
})

onMounted(async () => {
  const catPromise = categoriesApi.list().then((list) => { categories.value = list || [] }).catch(() => { categories.value = [] })
  try {
    trip.value = await tripsApi.get(tripId.value)
  } catch (e) {
    loadError.value = e.status === 404 || e.status === 403 ? (e.message || '无权访问该旅行') : (e.message || '旅行加载失败，请稍后重试')
    bootLoading.value = false
    await catPromise
    return
  }
  await Promise.all([catPromise, generate()])
})
</script>

<style scoped>
.tp-page {
  padding-bottom: 24px;
}

.tp-topline {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.tp-step {
  font-size: 12.5px;
  color: var(--faint);
}

.tp-loading-row {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  margin-top: 14px;
  padding: 16px 18px;
  border: 1px solid var(--line);
  border-radius: var(--radius-l);
  background: var(--surface);
}

.tp-spinner {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 48px;
  height: 48px;
  flex-shrink: 0;
  border-radius: 12px;
  background: var(--primary-soft);
  color: var(--primary);
}

.tp-loading-row strong {
  display: block;
  font-size: 14.5px;
  font-weight: 600;
  color: var(--ink);
}

.tp-loading-row p {
  margin-top: 4px;
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--muted);
}

.tp-head {
  padding: 18px 20px;
}

.tp-head-main h1 {
  font-size: 20px;
  font-weight: 700;
  color: var(--ink);
  letter-spacing: -0.01em;
}

.tp-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 7px;
  font-size: 13px;
  color: var(--muted);
}

.tp-meta svg {
  color: var(--primary);
}

.tp-meta i {
  font-style: normal;
  color: var(--faint);
}

.tp-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 9px;
}

.tp-act {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 8px;
  border-radius: 5px;
  background: var(--primary-softer);
  border: 1px solid var(--line);
  font-size: 12px;
  color: var(--ink-2);
}

.tp-stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 1px;
  margin-top: 16px;
  border: 1px solid var(--line);
  border-radius: 11px;
  background: var(--line);
  overflow: hidden;
}

.tp-stat {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 11px 13px;
  background: #fff;
}

.tp-stat span {
  font-size: 12px;
  color: var(--faint);
}

.tp-stat strong {
  font-size: 18px;
  font-weight: 700;
  color: var(--ink);
  line-height: 1.35;
  white-space: nowrap;
}

.tp-stat strong small {
  font-size: 12px;
  font-weight: 500;
  color: var(--muted);
}

.tp-stat.over {
  background: #fff8f7;
}

.tp-stat.over strong {
  color: var(--danger);
}

.tp-banner {
  margin-top: 12px;
}

.risk-panel {
  margin-top: 12px;
  padding: 13px 16px 14px;
  border: 1px solid var(--line);
  border-radius: var(--radius-l);
  background: var(--surface);
}

.risk-panel.has {
  border-color: var(--amber-line);
  background: var(--surface-warm);
}

.risk-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 12px;
}

.risk-title {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 7px;
  font-size: 13.5px;
  color: var(--ink);
}

.risk-title svg {
  color: var(--muted);
}

.risk-panel.has .risk-title svg {
  color: var(--amber);
}

.risk-title strong {
  font-weight: 600;
}

.risk-status {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12.5px;
  color: var(--muted);
}

.risk-status.risk-count {
  color: var(--danger);
  font-weight: 600;
}

.risk-status.risk-fail {
  color: var(--danger);
}

.risk-desc {
  margin-top: 5px;
  font-size: 12.5px;
  line-height: 1.65;
  color: var(--faint);
}

.risk-error {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: 8px;
  padding: 7px 10px;
  border: 1px solid var(--danger-line);
  border-radius: 8px;
  background: var(--danger-soft);
  font-size: 12.5px;
  color: var(--danger);
}

.risk-error .link-btn {
  flex-shrink: 0;
  color: var(--danger);
}

.risk-list {
  margin: 10px 0 0;
  padding: 0;
  list-style: none;
  border-top: 1px solid var(--line);
}

.risk-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 0;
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
  gap: 5px 8px;
}

.risk-level {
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

.risk-level.high {
  background: var(--danger-soft);
  color: var(--danger);
}

.risk-level.medium {
  background: var(--amber-soft);
  color: var(--amber);
}

.risk-row-head strong {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink);
}

.risk-cat,
.risk-rule {
  font-size: 12px;
  color: var(--faint);
}

.risk-msg {
  margin-top: 3px;
  font-size: 12.5px;
  line-height: 1.65;
  color: var(--ink-2);
}

.risk-apply {
  flex-shrink: 0;
}

@media (max-width: 640px) {
  .risk-row {
    flex-wrap: wrap;
  }

  .risk-apply {
    margin-left: auto;
  }
}

.tp-banner strong {
  display: block;
  font-size: 13.5px;
  font-weight: 600;
  line-height: 1.5;
}

.tp-banner p {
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

.tp-list-card {
  margin-top: 14px;
  padding: 0;
  overflow: hidden;
}

.tp-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding: 13px 16px;
  border-bottom: 1px solid var(--line);
}

.tp-list-count {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ink-2);
}

.tp-tools {
  display: flex;
  align-items: center;
  gap: 8px;
}

.tp-tools .link-btn {
  font-size: 12.5px;
  font-weight: 500;
}

.tp-tools .link-btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.tool-sep {
  color: var(--faint);
}

.tp-add-form {
  padding: 14px 16px;
  background: var(--surface-soft);
  border-bottom: 1px solid var(--line);
}

.tp-add-head {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-bottom: 10px;
}

.tp-add-head strong {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink);
}

.tp-add-head span {
  font-size: 12px;
  color: var(--faint);
}

.tp-add-grid {
  display: grid;
  grid-template-columns: 1.4fr 1fr 0.7fr 0.9fr;
  gap: 10px 12px;
  align-items: end;
}

.tp-add-grid .field {
  margin: 0;
}

.tp-add-grid .field > span {
  display: block;
  margin-bottom: 5px;
  font-size: 12.5px;
  font-weight: 500;
  color: var(--ink-2);
}

.tp-add-note {
  grid-column: span 2;
}

.tp-add-actions {
  grid-column: span 2;
  display: flex;
  justify-content: flex-end;
  align-items: center;
  gap: 8px;
}

.tp-add-error {
  margin-top: 8px;
  font-size: 12.5px;
  color: var(--danger);
}

.preview-list {
  max-height: none;
}

.group-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 7px 16px;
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
  padding: 11px 14px 11px 16px;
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

.pv-badge.manual {
  background: #ebeff0;
  color: var(--ink-2);
}

.pv-badge.down {
  background: #f7ead9;
  color: #8a531d;
}

.pv-badge.exists {
  background: #ebeff0;
  color: var(--muted);
}

.pv-badge.dep {
  background: #e7eef4;
  color: #2f5a7a;
}

.pv-badge.omission {
  background: var(--amber-soft);
  color: var(--amber);
}

.pv-from {
  margin-top: 2px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--muted);
}

.pv-filter-btn {
  height: 26px;
  padding: 0 9px;
  border: 1px solid var(--line);
  border-radius: 6px;
  background: #fff;
  font-size: 12px;
  color: var(--muted);
  cursor: pointer;
}

.pv-filter-btn.on {
  border-color: var(--primary);
  background: var(--primary-soft);
  color: var(--primary);
  font-weight: 600;
}

.dep-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 4px 8px;
  margin: 12px 16px 0;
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
  margin: 8px 16px 0;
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

.pv-note {
  margin-top: 2px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--muted);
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

.pv-remove {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  margin-top: 1px;
  border-radius: 7px;
  border: 1px solid transparent;
  background: transparent;
  color: var(--faint);
  flex-shrink: 0;
  transition: all 0.14s ease;
}

.pv-remove:hover {
  color: var(--danger);
  border-color: var(--danger-line);
  background: var(--danger-soft);
}

.tp-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 14px;
  padding: 12px 16px;
}

.foot-note {
  font-size: 12.5px;
  color: var(--muted);
}

.foot-note strong {
  color: var(--ink-2);
  font-weight: 600;
}

.tp-foot-actions {
  display: flex;
  align-items: center;
  gap: 9px;
}

@media (max-width: 860px) {
  .tp-add-grid {
    grid-template-columns: 1fr 1fr;
  }

  .tp-add-note,
  .tp-add-actions {
    grid-column: span 2;
  }
}

@media (max-width: 720px) {
  .tp-stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .tp-head {
    padding: 15px 14px;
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
    width: calc(100% - 62px);
  }

  .pv-nums .pv-unit {
    margin-right: auto;
  }

  .pv-remove {
    margin-left: auto;
  }

  .tp-foot-actions {
    width: 100%;
    justify-content: flex-end;
  }

  .tp-add-grid {
    grid-template-columns: 1fr;
  }

  .tp-add-note,
  .tp-add-actions {
    grid-column: span 1;
  }
}
</style>
