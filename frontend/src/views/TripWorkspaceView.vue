<template>
  <div class="page ws-page">
    <!-- 加载骨架 -->
    <div v-if="loading" class="ws-loading">
      <div class="skeleton skeleton-text" style="width: 110px"></div>
      <div class="skeleton" style="height: 216px; border-radius: 16px; margin-top: 16px"></div>
      <div class="ws-loading-grid">
        <div class="skeleton" style="height: 330px; border-radius: 16px"></div>
        <div class="skeleton" style="height: 460px; border-radius: 16px"></div>
      </div>
    </div>

    <!-- 加载失败 -->
    <div v-else-if="loadError" class="card" style="margin-top: 40px">
      <EmptyState title="旅行加载失败" :description="loadError" action-text="重新加载" @action="loadAll()">
        <router-link to="/trips" class="btn btn-secondary">返回我的旅行</router-link>
      </EmptyState>
    </div>

    <template v-else-if="trip && summary">
      <!-- 顶部操作 -->
      <div class="ws-topline">
        <router-link to="/trips" class="back-link"><ArrowLeft :size="17" />我的旅行</router-link>
        <div class="ws-top-actions">
          <router-link :to="`/trips/${trip.id}/edit`" class="btn btn-sm btn-secondary">
            <Pencil :size="14" />编辑旅行
          </router-link>
          <button type="button" class="btn btn-sm btn-secondary" :disabled="copying" @click="copyTrip">
            <LoaderCircle v-if="copying" :size="14" class="spin" />
            <Copy v-else :size="14" />复制为新旅行
          </button>
          <template v-if="isCompleted">
            <button type="button" class="btn btn-sm btn-secondary" @click="reopenTrip">
              <RotateCcw :size="14" />重新开启打包
            </button>
          </template>
          <template v-else>
            <button type="button" class="btn btn-sm btn-secondary" @click="showApplyTemplate = true">
              <Files :size="14" />套用模板
            </button>
            <router-link v-if="needsDates" :to="`/trips/${trip.id}/edit?copy=1`" class="btn btn-sm btn-primary">
              <CalendarDays :size="14" />补充行程日期
            </router-link>
            <button v-else type="button" class="btn btn-sm btn-primary" @click="openGenerate">
              <Sparkles :size="14" />生成清单
            </button>
          </template>
        </div>
      </div>

      <!-- 行程头卡 -->
      <section class="card ws-header">
        <div class="ws-header-top">
          <div class="ws-title-block">
            <div class="ws-title-line">
              <h1>{{ trip.title }}</h1>
              <span class="ws-status" :class="trip.status.toLowerCase()"><i></i>{{ statusLabel(trip.status) }}</span>
            </div>
            <p class="ws-meta">
              <MapPin :size="15" />
              <span>{{ trip.destination }}</span>
              <i>·</i>
              <span :class="{ 'date-pending': needsDates }">{{ fmtDateRange(trip.startDate, trip.endDate) }}</span>
              <template v-if="trip.days">
                <i>·</i>
                <span>{{ trip.days }} 天</span>
              </template>
              <i>·</i>
              <span>{{ trip.transport }}</span>
            </p>
            <div class="ws-tags">
              <span v-for="act in trip.activities" :key="act" class="ws-act">{{ act }}</span>
              <span v-if="trip.weatherText" class="ws-weather"><CloudSun :size="14" />最近预报：{{ trip.weatherText }}</span>
            </div>
          </div>

          <div class="ws-countdown">
            <span class="cd-label" :class="countdown.tone">{{ countdown.label }}</span>
            <span class="cd-sub">{{ countdownSub }}</span>
            <router-link v-if="needsDates" :to="`/trips/${trip.id}/edit?copy=1`" class="btn btn-sm btn-primary end-btn">
              <CalendarDays :size="15" />补充行程日期
            </router-link>
            <button
              v-else-if="!isCompleted"
              type="button"
              class="btn btn-sm btn-secondary end-btn"
              @click="finishTrip"
            >
              <CheckCircle2 :size="15" />结束旅行，去复盘
            </button>
            <router-link v-else :to="`/trips/${trip.id}/review`" class="btn btn-sm btn-primary end-btn">
              <CheckCircle2 :size="15" />查看复盘
            </router-link>
          </div>
        </div>

        <div class="ws-stats">
          <div class="ws-stat">
            <div class="stat-head">
              <span>打包进度</span>
              <strong class="num">{{ summary.packedCount }}<small>/{{ summary.totalCount }}</small></strong>
            </div>
            <div class="progress">
              <div class="progress-bar" :style="{ width: summary.progress + '%' }"></div>
            </div>
            <p class="stat-sub">
              {{ summary.totalCount === 0 ? '清单为空，先生成或添加物品' : summary.unpackedCount === 0 ? '已全部打包' : `还有 ${summary.unpackedCount} 件未打包` }}
            </p>
          </div>

          <div class="ws-stat">
            <div class="stat-head">
              <span>总重量 / 预算</span>
              <strong class="num" :class="{ 'text-danger': summary.overweight }">
                {{ fmtWeight(summary.totalWeight) }}<small>/ {{ fmtWeight(summary.budgetWeight) }}</small>
              </strong>
            </div>
            <div class="progress">
              <div
                class="progress-bar"
                :class="{ danger: summary.overweight, warn: !summary.overweight && summary.weightPercent >= 85 }"
                :style="{ width: Math.min(Number(summary.weightPercent), 100) + '%' }"
              ></div>
            </div>
            <p class="stat-sub" :class="{ 'text-danger': summary.overweight }">
              {{ summary.overweight
                ? `已超出预算 ${fmtWeight(summary.overweightAmount)}${summary.heaviestCategory ? `，最重分类：${summary.heaviestCategory} ${fmtWeight(summary.heaviestCategoryWeight)}（占 ${summary.heaviestCategoryPercent}%）` : ''}，建议从最重分类开始减`
                : `距离预算还有 ${fmtWeight(summary.remainingWeight)}，装好后请实际称重` }}
            </p>
          </div>

          <div class="ws-stat essential-stat" :class="{ ok: summary.essentialUnpackedCount === 0 }">
            <div class="stat-head">
              <span>必需品</span>
              <strong v-if="summary.essentialUnpackedCount > 0" class="num warn-text">{{ summary.essentialUnpackedCount }} 件未打包</strong>
              <strong v-else class="num ok-text">{{ summary.essentialCount > 0 ? '全部已打包' : '尚未生成' }}</strong>
            </div>
            <p v-if="summary.essentialUnpackedCount > 0" class="essential-names">
              还有 {{ summary.essentialUnpackedNames.join('、') }} 未打包，出发前请重点检查。
            </p>
            <p v-else-if="summary.essentialCount > 0" class="essential-names">
              证件、药品、充电设备等 {{ summary.essentialCount }} 件必需品都已勾选。
            </p>
            <p v-else class="essential-names">生成清单后，会把身份证、常用药、充电宝等标为必需品。</p>
          </div>
        </div>

        <div v-if="summary.categoryWeights && summary.categoryWeights.length" class="side-cats cat-strip">
          <span class="cat-strip-label">分类重量</span>
          <div class="cat-strip-list">
            <span v-for="cw in summary.categoryWeights" :key="cw.category" class="cat-row" :class="{ heaviest: cw.heaviest }">
              <span class="cat-label"><CategoryIcon :name="cw.category" :size="13" />{{ cw.category }}</span>
              <span class="cat-weight num">{{ fmtWeight(cw.weight) }}</span>
              <span class="cat-pct num">{{ cw.percent }}%</span>
              <em v-if="cw.heaviest" class="cat-heavy">最重</em>
            </span>
          </div>
          <span class="cat-strip-note">按 {{ summary.totalCount }} 项物品汇总，超重时可优先精简最重分类</span>
        </div>
      </section>

      <div v-if="isCompleted" class="banner banner-teal locked-banner">
        <Lock :size="17" />
        <div>
          <strong>行程已结束，清单已锁定</strong>
          <p>现在可以去复盘页标出这次没用上的物品；如需继续修改清单，请点击右上角“重新开启打包”。</p>
        </div>
        <router-link :to="`/trips/${trip.id}/review`" class="btn btn-sm btn-primary">去复盘</router-link>
      </div>

      <!-- 主体两栏 -->
      <div class="ws-body">
        <!-- 左侧筛选 -->
        <aside class="ws-side">
          <div class="card side-card">
            <div class="side-section">
              <p class="side-title">分类</p>
              <button
                type="button"
                class="side-item"
                :class="{ active: filters.category === '' }"
                @click="filters.category = ''"
              >
                <span class="side-name"><Layers :size="15" />全部分类</span>
                <span class="side-count num">{{ allItems.length }}</span>
              </button>
              <button
                v-for="cat in categoryList"
                :key="cat.name"
                type="button"
                class="side-item"
                :class="{ active: filters.category === cat.name }"
                @click="filters.category = cat.name"
              >
                <span class="side-name"><CategoryIcon :name="cat.name" :size="15" />{{ cat.name }}</span>
                <span class="side-count num">{{ cat.count }}</span>
              </button>
            </div>

            <div class="side-divider"></div>

            <div class="side-section">
              <p class="side-title">快速筛选</p>
              <button
                v-for="opt in quickOptions"
                :key="opt.key"
                type="button"
                class="side-item"
                :class="{ active: filters.quick === opt.key }"
                @click="selectQuick(opt.key)"
              >
                <span class="side-name">
                  <span class="side-dot" :class="opt.key"></span>{{ opt.label }}
                </span>
                <span class="side-count num">{{ opt.count }}</span>
              </button>
            </div>
          </div>

          <div class="side-summary">
            <p class="side-summary-title">清单构成</p>
            <div class="source-row">
              <span>规则生成</span>
              <strong class="num">{{ sourceCounts.RULE }}</strong>
            </div>
            <div class="source-row">
              <span>个人必带</span>
              <strong class="num">{{ sourceCounts.USER_DEFAULT }}</strong>
            </div>
            <div class="source-row">
              <span>手动添加</span>
              <strong class="num">{{ sourceCounts.MANUAL }}</strong>
            </div>
            <div class="source-row">
              <span>模板复用</span>
              <strong class="num">{{ sourceCounts.TEMPLATE }}</strong>
            </div>
            <div v-if="sourceCounts.DEPENDENCY > 0" class="source-row">
              <span>套装依赖</span>
              <strong class="num">{{ sourceCounts.DEPENDENCY }}</strong>
            </div>
            <div v-if="sourceCounts.OMISSION > 0" class="source-row">
              <span>遗漏补充</span>
              <strong class="num">{{ sourceCounts.OMISSION }}</strong>
            </div>
            <p class="side-summary-note">重量按“单件 × 数量”估算，是否超重以实际称重为准。</p>
          </div>
        </aside>

        <!-- 右侧清单 -->
        <section class="card ws-list-card">
          <div class="list-head">
            <div class="list-head-left">
              <h2>清单明细</h2>
              <span class="list-count">{{ packingMode ? `打包模式 · 仅显示未打包（剩余 ${summary.unpackedCount} 件）` : `显示 ${displayItems.length} 项 / 共 ${allItems.length} 项` }}</span>
            </div>
            <div class="list-head-tools">
              <button
                type="button"
                class="pack-switch"
                :class="{ on: packingMode }"
                role="switch"
                :aria-checked="packingMode"
                @click="togglePackingMode"
              >
                <span class="pack-track"><span class="pack-thumb"></span></span>
                <PackageCheck :size="15" />打包模式
              </button>
              <div class="list-search">
                <Search :size="15" class="list-search-icon" />
                <input v-model="filters.keyword" type="text" placeholder="搜索物品或备注" maxlength="20" aria-label="搜索清单" />
                <button v-if="filters.keyword" type="button" aria-label="清空搜索" @click="filters.keyword = ''"><X :size="14" /></button>
              </div>
            </div>
          </div>

          <!-- 打包模式下全部打包完成 -->
          <EmptyState
            v-if="packingMode && summary.totalCount > 0 && summary.unpackedCount === 0"
            title="已全部打包"
            description="这份清单里的物品都已勾选打包。关闭打包模式可以继续核对清单，或直接出发。"
          >
            <button type="button" class="btn btn-secondary" @click="togglePackingMode">退出打包模式</button>
          </EmptyState>

          <!-- 空清单 -->
          <EmptyState
            v-else-if="allItems.length === 0"
            title="清单还是空的"
            description="按规则生成一份清单预览，或套用已有模板。预览里确认后才会写进清单，之后可以继续增删、改数量。"
          >
            <template v-if="!isCompleted">
              <button type="button" class="btn btn-primary" @click="openGenerate">
                <Sparkles :size="16" />按规则生成清单
              </button>
              <button type="button" class="btn btn-secondary" @click="showApplyTemplate = true">
                <Files :size="16" />套用模板
              </button>
            </template>
          </EmptyState>

          <!-- 打包模式加载未打包项 -->
          <div v-else-if="packingMode && packingLoading" class="item-list packing-loading" aria-label="正在读取未打包物品">
            <div v-for="n in 3" :key="n" class="skeleton" style="height: 56px; margin: 10px 12px; border-radius: 10px"></div>
          </div>

          <!-- 筛选空 -->
          <EmptyState
            v-else-if="displayItems.length === 0"
            title="没有符合条件的物品"
            :description="packingMode ? '打包模式下只显示未打包的物品，换个条件或关闭打包模式看看。' : '当前分类、筛选条件或搜索词下没有物品，换个条件看看。'"
            action-text="清除筛选"
            @action="clearFilters"
          />

          <!-- 清单项 -->
          <div v-else class="item-list">
            <div
              v-for="item in displayItems"
              :key="item.id"
              class="item-row"
              :class="{ packed: item.packed, locked: isCompleted }"
            >
              <button
                type="button"
                class="item-check"
                :class="{ on: item.packed }"
                :disabled="isCompleted || isPending(item.id)"
                :aria-label="item.packed ? `取消已打包：${item.name}` : `标记已打包：${item.name}`"
                :aria-pressed="item.packed"
                @click="togglePacked(item)"
              >
                <LoaderCircle v-if="isPending(item.id)" :size="14" class="spin" />
                <Check v-else-if="item.packed" :size="14" :stroke-width="2.6" />
              </button>

              <div class="item-main">
                <div class="item-title-line">
                  <strong class="item-name">{{ item.name }}</strong>
                  <span v-if="item.essential" class="tag tag-amber">必需品</span>
                  <span class="item-cat"><CategoryIcon :name="item.category" :size="13" />{{ item.category }}</span>
                  <span class="item-source">{{ SOURCE_LABEL[item.source] || '手动添加' }}</span>
                  <span v-if="item.parentName" class="item-parent">来自「{{ item.parentName }}」套装依赖</span>
                </div>

                <div v-if="editingNoteId === item.id" class="note-editor">
                  <input
                    v-model="noteDraft"
                    class="input note-input"
                    type="text"
                    maxlength="120"
                    placeholder="写一句备注，例如：放在随身包里"
                    @keyup.enter="saveNote(item)"
                    @keyup.esc="cancelEditNote"
                  />
                  <button type="button" class="btn btn-sm btn-primary" :disabled="isPending(item.id)" @click="saveNote(item)">保存</button>
                  <button type="button" class="btn btn-sm btn-ghost" @click="cancelEditNote">取消</button>
                </div>
                <div v-else class="item-note-line">
                  <span v-if="item.note" class="item-note">{{ item.note }}</span>
                  <span v-else class="item-note empty">暂无备注</span>
                  <button
                    v-if="!isCompleted"
                    type="button"
                    class="note-edit-btn"
                    @click="startEditNote(item)"
                  >
                    <PencilLine :size="13" />{{ item.note ? '改备注' : '加备注' }}
                  </button>
                </div>
              </div>

              <div class="item-right">
                <div class="item-weight" :class="{ editing: editingWeightId === item.id }">
                  <div v-if="editingWeightId === item.id" class="weight-editor">
                    <input
                      v-model="weightDraft"
                      class="input weight-input"
                      type="number"
                      min="0.01"
                      max="20"
                      step="0.01"
                      :aria-label="`${item.name}单件重量`"
                      @keyup.enter="saveWeight(item)"
                      @keyup.esc="cancelEditWeight"
                    />
                    <span class="weight-unit">kg</span>
                    <button type="button" class="btn btn-sm btn-primary" :disabled="isPending(item.id)" @click="saveWeight(item)">保存</button>
                    <button type="button" class="btn btn-sm btn-ghost" :disabled="isPending(item.id)" @click="cancelEditWeight">取消</button>
                  </div>
                  <template v-else>
                    <strong class="num">{{ fmtWeight(Number(item.weight) * Number(item.quantity)) }}</strong>
                    <small class="num">{{ fmtWeight(item.weight) }} × {{ item.quantity }}<button v-if="!isCompleted" type="button" class="weight-edit-btn" title="修改单件重量" :disabled="isPending(item.id)" @click="startEditWeight(item)">改重</button></small>
                  </template>
                </div>

                <div v-if="!isCompleted" class="qty-control item-qty">
                  <button
                    type="button"
                    aria-label="减少数量"
                    :disabled="isPending(item.id) || item.quantity <= 1"
                    @click="changeQty(item, -1)"
                  >
                    <Minus :size="14" />
                  </button>
                  <input
                    :value="item.quantity"
                    type="number"
                    min="1"
                    max="99"
                    :aria-label="`${item.name}数量`"
                    @change="onQtyInput(item, $event)"
                  />
                  <button
                    type="button"
                    aria-label="增加数量"
                    :disabled="isPending(item.id) || item.quantity >= 99"
                    @click="changeQty(item, 1)"
                  >
                    <Plus :size="14" />
                  </button>
                </div>
                <div v-else class="qty-readonly num">× {{ item.quantity }}</div>

                <button
                  v-if="!isCompleted"
                  type="button"
                  class="item-del"
                  title="移除物品"
                  aria-label="移除物品"
                  :disabled="isPending(item.id)"
                  @click="deleteItem(item)"
                >
                  <Trash2 :size="16" />
                </button>
              </div>
            </div>
          </div>
        </section>
      </div>

      <!-- 底部固定操作条 -->
      <div class="ws-bottom-bar">
        <div class="bar-info">
          <template v-if="isCompleted">
            <Lock :size="16" />
            <span>行程已结束，清单已锁定。去复盘标记未使用物品，或重新开启打包。</span>
          </template>
          <template v-else>
            <span class="bar-dot"></span>
            <span>
              共 <strong class="num">{{ summary.totalCount }}</strong> 项，还有 <strong class="num">{{ summary.unpackedCount }}</strong> 件未打包
              <template v-if="summary.essentialUnpackedCount > 0">，其中 <strong class="num text-amber">{{ summary.essentialUnpackedCount }}</strong> 件是必需品</template>
            </span>
          </template>
        </div>
        <div class="bar-actions">
          <template v-if="isCompleted">
            <button type="button" class="btn btn-secondary" @click="reopenTrip"><RotateCcw :size="16" />重新开启打包</button>
            <router-link :to="`/trips/${trip.id}/review`" class="btn btn-primary"><CheckCircle2 :size="16" />去复盘</router-link>
          </template>
          <template v-else>
            <button type="button" class="btn btn-secondary" @click="openSaveTemplate">
              <Save :size="16" />保存为模板
            </button>
            <button type="button" class="btn btn-primary" @click="showAdd = true">
              <Plus :size="17" />添加物品
            </button>
          </template>
        </div>
      </div>

      <AddItemModal v-model="showAdd" :trip-id="trip.id" @added="reloadAfterChange" />
      <GeneratePreviewModal v-model="showGenerate" :trip-id="trip.id" @saved="reloadAfterChange" />
      <ApplyTemplateModal v-model="showApplyTemplate" :trip-id="trip.id" @applied="reloadAfterChange" />
      <SaveTemplateModal
        v-model="showSaveTemplate"
        :trip-id="trip.id"
        :default-name="defaultTemplateName"
        :item-count="summary.totalCount"
        :total-weight="summary.totalWeight"
      />
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft, Pencil, Sparkles, Files, Plus, Minus, Trash2, Check, Search, X, Lock,
  MapPin, CloudSun, PencilLine, Save, CheckCircle2, RotateCcw, Layers, LoaderCircle,
  Copy, CalendarDays, PackageCheck,
} from 'lucide-vue-next'
import EmptyState from '../components/EmptyState.vue'
import CategoryIcon from '../components/CategoryIcon.vue'
import AddItemModal from '../components/AddItemModal.vue'
import GeneratePreviewModal from '../components/GeneratePreviewModal.vue'
import ApplyTemplateModal from '../components/ApplyTemplateModal.vue'
import SaveTemplateModal from '../components/SaveTemplateModal.vue'
import { tripsApi, tripItemsApi, categoriesApi } from '../api'
import {
  fmtWeight, fmtDateRange, fmtDateFull, statusLabel, tripCountdown, SOURCE_LABEL,
} from '../utils/format'
import { toast } from '../store/toast'
import { confirmDialog } from '../store/confirm'

const route = useRoute()
const router = useRouter()
const tripId = computed(() => route.params.id)

const loading = ref(true)
const loadError = ref('')
const trip = ref(null)
const summary = ref(null)
const allItems = ref([])
const categories = ref([])
const pendingIds = ref(new Set())

const filters = reactive({ category: '', quick: 'all', keyword: '' })
const showAdd = ref(false)
const showGenerate = ref(false)
const showApplyTemplate = ref(false)
const showSaveTemplate = ref(false)
const editingNoteId = ref(null)
const noteDraft = ref('')
const editingWeightId = ref(null)
const weightDraft = ref('')
const copying = ref(false)
const packingMode = ref(false)
const packingItems = ref([])
const packingLoading = ref(false)

const isCompleted = computed(() => trip.value && trip.value.status === 'COMPLETED')
const needsDates = computed(() => Boolean(trip.value && (!trip.value.startDate || !trip.value.endDate)))
const countdown = computed(() => tripCountdown(trip.value))
const countdownSub = computed(() => {
  if (!trip.value) return ''
  if (needsDates.value) return '复制后请先补充出发和返程日期'
  return `${fmtDateFull(trip.value.startDate)}出发 · 共 ${trip.value.days} 天`
})
const defaultTemplateName = computed(() => (trip.value ? `${trip.value.title} · 清单` : '旅行清单'))

const categoryList = computed(() => {
  const counts = new Map()
  for (const item of allItems.value) {
    counts.set(item.category, (counts.get(item.category) || 0) + 1)
  }
  const baseNames = categories.value.map((c) => c.name)
  const extraNames = [...counts.keys()].filter((name) => !baseNames.includes(name))
  return [...baseNames, ...extraNames]
    .filter((name) => counts.get(name))
    .map((name) => ({ name, count: counts.get(name) }))
})

const quickOptions = computed(() => [
  { key: 'all', label: '全部', count: allItems.value.length },
  { key: 'unpacked', label: '未打包', count: allItems.value.filter((i) => !i.packed).length },
  { key: 'packed', label: '已打包', count: allItems.value.filter((i) => i.packed).length },
  { key: 'essential', label: '必需品', count: allItems.value.filter((i) => i.essential).length },
])

const sourceCounts = computed(() => {
  const counts = { RULE: 0, MANUAL: 0, TEMPLATE: 0, USER_DEFAULT: 0, DEPENDENCY: 0, OMISSION: 0 }
  for (const item of allItems.value) {
    if (counts[item.source] !== undefined) counts[item.source] += 1
    else counts.MANUAL += 1
  }
  return counts
})

const displayItems = computed(() => {
  const kw = filters.keyword.trim().toLowerCase()
  const base = packingMode.value ? packingItems.value : allItems.value
  return base.filter((item) => {
    if (filters.category && item.category !== filters.category) return false
    if (filters.quick === 'unpacked' && item.packed) return false
    if (filters.quick === 'packed' && !item.packed) return false
    if (filters.quick === 'essential' && !item.essential) return false
    if (kw) {
      const haystack = `${item.name || ''} ${item.note || ''}`.toLowerCase()
      if (!haystack.includes(kw)) return false
    }
    return true
  })
})

function isPending(id) {
  return pendingIds.value.has(id)
}

function setPending(id, pending) {
  const next = new Set(pendingIds.value)
  if (pending) next.add(id)
  else next.delete(id)
  pendingIds.value = next
}

function clearFilters() {
  filters.category = ''
  filters.quick = 'all'
  filters.keyword = ''
}

function selectQuick(key) {
  filters.quick = key
  if (packingMode.value && key !== 'all') {
    packingMode.value = false
    packingItems.value = []
  }
}

function openGenerate() {
  if (needsDates.value) {
    toast.info('请先补充出发和返程日期，再生成清单')
    router.push({ path: `/trips/${trip.value.id}/edit`, query: { copy: '1' } })
    return
  }
  showGenerate.value = true
}

async function copyTrip() {
  if (copying.value || !trip.value) return
  copying.value = true
  try {
    const copied = await tripsApi.copy(trip.value.id)
    toast.success('已复制为新旅行，请补充出发和返程日期')
    router.push({ path: `/trips/${copied.id}/edit`, query: { copy: '1' } })
  } catch (e) {
    toast.error(e.message || '复制失败，请稍后重试')
  } finally {
    copying.value = false
  }
}

async function loadPackingItems() {
  packingLoading.value = true
  try {
    // 打包模式只取未打包项：GET /api/trips/{id}/items?packed=0
    const data = await tripsApi.items(tripId.value, { packed: 0 })
    packingItems.value = data || []
  } catch (e) {
    toast.error(e.message || '未打包物品加载失败')
    throw e
  } finally {
    packingLoading.value = false
  }
}

async function togglePackingMode() {
  if (packingMode.value) {
    packingMode.value = false
    packingItems.value = []
    return
  }
  if (summary.value && summary.value.totalCount === 0) {
    toast.info('清单还是空的，先添加物品再开始打包')
    return
  }
  filters.quick = 'all'
  packingMode.value = true
  try {
    await loadPackingItems()
  } catch (e) {
    packingMode.value = false
  }
}

watch(categoryList, (list) => {
  if (filters.category && !list.some((c) => c.name === filters.category)) {
    filters.category = ''
  }
})

async function loadAll(silent = false) {
  if (!silent) {
    loading.value = true
    packingMode.value = false
    packingItems.value = []
  }
  if (!silent) loadError.value = ''
  try {
    const [tripData, summaryData, itemData] = await Promise.all([
      tripsApi.get(tripId.value),
      tripsApi.summary(tripId.value),
      tripsApi.items(tripId.value),
    ])
    trip.value = tripData
    summary.value = summaryData
    allItems.value = itemData || []
    if (silent) {
      // 静默刷新时保持滚动位置与筛选状态
      editingNoteId.value = null
      editingWeightId.value = null
    }
    if (silent && packingMode.value) {
      try {
        await loadPackingItems()
      } catch (e) {
        // 已提示错误，保持当前列表
      }
    }
  } catch (e) {
    if (silent) {
      toast.error(e.message || '刷新清单失败')
    } else {
      loadError.value = e.status === 404 || e.status === 403 ? e.message : (e.message || '请稍后重试')
    }
  } finally {
    if (!silent) loading.value = false
  }
}

async function refreshSummary() {
  try {
    summary.value = await tripsApi.summary(tripId.value)
  } catch (e) {
    toast.error('汇总数据刷新失败，请稍后重试')
  }
}

function replaceItem(updated) {
  if (!updated) return
  const index = allItems.value.findIndex((i) => i.id === updated.id)
  if (index > -1) {
    const next = [...allItems.value]
    next.splice(index, 1, { ...allItems.value[index], ...updated })
    allItems.value = next
  }
}

function replacePackingItem(updated) {
  if (!updated) return
  const index = packingItems.value.findIndex((i) => i.id === updated.id)
  if (index > -1) {
    const next = [...packingItems.value]
    next.splice(index, 1, { ...packingItems.value[index], ...updated })
    packingItems.value = next
  }
}

async function togglePacked(item) {
  if (isCompleted.value || isPending(item.id)) return
  setPending(item.id, true)
  const nextPacked = !item.packed
  try {
    const updated = await tripItemsApi.update(item.id, { packed: nextPacked })
    replaceItem(updated)
    if (packingMode.value && nextPacked) {
      // 打包模式下已勾选的物品立即从未打包列表移除，进度与“已全部打包”状态由汇总驱动
      packingItems.value = packingItems.value.filter((i) => i.id !== item.id)
    } else {
      replacePackingItem(updated)
    }
    if (nextPacked && trip.value.status === 'PLANNING') {
      trip.value = { ...trip.value, status: 'PACKING' }
    }
    await refreshSummary()
  } catch (e) {
    toast.error(e.message || '更新打包状态失败')
  } finally {
    setPending(item.id, false)
  }
}

async function updateQuantity(item, quantity) {
  if (isCompleted.value || isPending(item.id)) return false
  const target = Math.max(1, Math.min(99, Math.round(Number(quantity) || 1)))
  if (target === item.quantity) return true
  setPending(item.id, true)
  try {
    const updated = await tripItemsApi.update(item.id, { quantity: target })
    replaceItem(updated)
    replacePackingItem(updated)
    await refreshSummary()
    return true
  } catch (e) {
    toast.error(e.message || '更新数量失败')
    return false
  } finally {
    setPending(item.id, false)
  }
}

function changeQty(item, delta) {
  updateQuantity(item, item.quantity + delta)
}

async function onQtyInput(item, event) {
  const raw = event.target.value
  const n = Math.round(Number(raw))
  if (!raw || !Number.isFinite(n) || n < 1 || n > 99) {
    event.target.value = item.quantity
    toast.info('数量需为 1 到 99 的整数')
    return
  }
  if (n === item.quantity) {
    event.target.value = item.quantity
    return
  }
  const ok = await updateQuantity(item, n)
  if (!ok) {
    event.target.value = item.quantity
  }
}

function startEditNote(item) {
  editingNoteId.value = item.id
  noteDraft.value = item.note || ''
}

function cancelEditNote() {
  editingNoteId.value = null
  noteDraft.value = ''
}

async function saveNote(item) {
  if (isPending(item.id)) return
  const note = noteDraft.value.trim()
  if (note.length > 120) {
    toast.error('备注不能超过 120 个字')
    return
  }
  if (note === (item.note || '')) {
    cancelEditNote()
    return
  }
  setPending(item.id, true)
  try {
    const updated = await tripItemsApi.update(item.id, { note })
    replaceItem(updated)
    replacePackingItem(updated)
    cancelEditNote()
    toast.success('备注已保存')
  } catch (e) {
    toast.error(e.message || '保存备注失败')
  } finally {
    setPending(item.id, false)
  }
}

function startEditWeight(item) {
  if (isPending(item.id)) return
  editingWeightId.value = item.id
  weightDraft.value = String(item.weight)
}

function cancelEditWeight() {
  editingWeightId.value = null
  weightDraft.value = ''
}

async function saveWeight(item) {
  if (isPending(item.id)) return
  const raw = String(weightDraft.value == null ? '' : weightDraft.value).trim()
  const n = Number(raw)
  if (!raw || !Number.isFinite(n) || n < 0.01 || n > 20) {
    toast.error('单件重量需在 0.01kg 到 20kg 之间')
    return
  }
  const target = Math.round(n * 100) / 100
  if (Math.abs(target - Number(item.weight)) < 0.0001) {
    cancelEditWeight()
    return
  }
  setPending(item.id, true)
  try {
    const updated = await tripItemsApi.update(item.id, { weight: target })
    replaceItem(updated)
    replacePackingItem(updated)
    await refreshSummary()
    cancelEditWeight()
    toast.success('单件重量已更新')
  } catch (e) {
    toast.error(e.message || '更新单件重量失败')
  } finally {
    setPending(item.id, false)
  }
}

async function deleteItem(item) {
  if (isCompleted.value || isPending(item.id)) return
  const ok = await confirmDialog({
    title: '从清单里移除？',
    message: `「${item.name}」将从这份清单中删除，打包进度和总重量会重新统计。`,
    confirmText: '移除物品',
    tone: 'danger',
  })
  if (!ok) return
  setPending(item.id, true)
  try {
    await tripItemsApi.remove(item.id)
    allItems.value = allItems.value.filter((i) => i.id !== item.id)
    packingItems.value = packingItems.value.filter((i) => i.id !== item.id)
    if (editingNoteId.value === item.id) cancelEditNote()
    if (editingWeightId.value === item.id) cancelEditWeight()
    await refreshSummary()
    toast.success(`已移除「${item.name}」`)
  } catch (e) {
    toast.error(e.message || '移除失败，请稍后重试')
  } finally {
    setPending(item.id, false)
  }
}

function tripPayload(extra = {}) {
  return {
    title: trip.value.title,
    destination: trip.value.destination,
    startDate: trip.value.startDate,
    endDate: trip.value.endDate,
    transport: trip.value.transport,
    activities: trip.value.activities,
    budgetWeight: Number(trip.value.budgetWeight),
    ...extra,
  }
}

async function finishTrip() {
  const detailParts = []
  if (summary.value.unpackedCount > 0) {
    detailParts.push(`目前还有 ${summary.value.unpackedCount} 件物品未打包。`)
  }
  if (summary.value.essentialUnpackedCount > 0) {
    detailParts.push(`其中 ${summary.value.essentialUnpackedCount} 件是必需品：${summary.value.essentialUnpackedNames.join('、')}。`)
  }
  const ok = await confirmDialog({
    title: '结束旅行并开始复盘？',
    message: '结束后清单会锁定，不能再增删、改数量或勾选打包。',
    detail: `${detailParts.join(' ')}接下来可以标记未使用物品，下次同类行程会降低推荐权重。`,
    confirmText: '结束并去复盘',
  })
  if (!ok) return
  try {
    await tripsApi.update(trip.value.id, tripPayload({ status: 'COMPLETED' }))
    toast.success('行程已结束，开始复盘吧')
    router.push(`/trips/${trip.value.id}/review`)
  } catch (e) {
    toast.error(e.message || '操作失败，请稍后重试')
  }
}

async function reopenTrip() {
  const ok = await confirmDialog({
    title: '重新开启打包？',
    message: '这段旅行会从“已完成”回到“打包中”，清单可以继续增删改。',
    detail: '已经标记的复盘记录会保留，下次重新结束时再重置。',
    confirmText: '重新开启打包',
  })
  if (!ok) return
  try {
    await tripsApi.update(trip.value.id, tripPayload({ status: 'PACKING' }))
    toast.success('已重新开启打包')
    await loadAll(true)
  } catch (e) {
    toast.error(e.message || '操作失败，请稍后重试')
  }
}

function openSaveTemplate() {
  if (summary.value.totalCount === 0) {
    toast.info('清单还是空的，先添加物品再保存为模板')
    return
  }
  showSaveTemplate.value = true
}

async function reloadAfterChange() {
  await loadAll(true)
}

async function loadCategories() {
  try {
    categories.value = await categoriesApi.list()
  } catch (e) {
    categories.value = []
  }
}

onMounted(async () => {
  await loadCategories()
  await loadAll()
  if (!loadError.value && trip.value && trip.value.status !== 'COMPLETED' && route.query.generate === '1') {
    showGenerate.value = true
    router.replace({ path: route.path })
  }
})
</script>

<style scoped>
.ws-page {
  padding-bottom: 22px;
}

.ws-loading {
  padding-top: 8px;
}

.ws-loading-grid {
  display: grid;
  grid-template-columns: 236px minmax(0, 1fr);
  gap: 18px;
  margin-top: 18px;
}

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 13.5px;
  font-weight: 500;
  color: var(--muted);
  transition: color 0.15s ease;
}

.back-link:hover {
  color: var(--primary);
}

.ws-topline {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  margin-bottom: 14px;
}

.ws-top-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 8px;
}

/* ---------- Header card ---------- */
.ws-header {
  padding: 22px 26px 20px;
}

.ws-header-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 24px;
}

.ws-title-block {
  min-width: 0;
}

.ws-title-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 9px;
}

.ws-title-line h1 {
  font-size: 24px;
  font-weight: 700;
  line-height: 1.35;
  letter-spacing: -0.01em;
}

.ws-status {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 22px;
  padding: 0 7px;
  border-radius: 5px;
  font-size: 12px;
  font-weight: 600;
  line-height: 1;
}

.ws-status i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: currentColor;
}

.ws-status.planning {
  background: var(--blue-soft);
  color: var(--blue);
}

.ws-status.packing {
  background: var(--primary-soft);
  color: var(--primary);
}

.ws-status.completed {
  background: #eef1ef;
  color: var(--muted);
}

.ws-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 7px;
  font-size: 13.5px;
  color: var(--muted);
}

.ws-meta i {
  font-style: normal;
  color: #c2ccc7;
}

.ws-meta .date-pending {
  color: var(--amber);
  font-weight: 600;
}

.ws-tags {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 7px;
  margin-top: 10px;
}

.ws-act {
  padding: 1px 8px;
  border-radius: 4px;
  background: #f0f3f1;
  color: var(--ink-2);
  font-size: 12px;
  line-height: 1.7;
}

.ws-weather {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-left: 4px;
  font-size: 12.5px;
  color: var(--muted);
}

.ws-countdown {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  text-align: right;
  flex-shrink: 0;
  max-width: 260px;
}

.cd-label {
  font-size: 18px;
  font-weight: 700;
  line-height: 1.4;
  color: var(--ink);
}

.cd-label.active {
  color: var(--primary);
}

.cd-label.muted {
  color: var(--muted);
}

.cd-sub {
  margin-top: 2px;
  font-size: 12.5px;
  color: var(--faint);
}

.end-btn {
  margin-top: 11px;
}

.ws-stats {
  display: grid;
  grid-template-columns: 1fr 1.05fr 1.15fr;
  gap: 28px;
  margin-top: 19px;
  padding-top: 18px;
  border-top: 1px solid var(--line);
}

.cat-strip {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 12px;
  margin-top: 16px;
  padding-top: 13px;
  border-top: 1px solid var(--line);
}

.cat-strip-label {
  flex-shrink: 0;
  font-size: 12.5px;
  color: var(--faint);
}

.cat-strip-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 8px;
}

.cat-strip .cat-row {
  gap: 5px;
  padding: 3px 8px;
  border-radius: 6px;
  background: #f4f7f5;
}

.cat-strip .cat-row.heaviest {
  background: var(--amber-soft);
}

.cat-strip .cat-label {
  flex: 0 0 auto;
  overflow: visible;
}

.cat-strip .cat-pct {
  width: auto;
}

.cat-strip-note {
  margin-left: auto;
  font-size: 11.5px;
  color: var(--faint);
}

.ws-stat {
  min-width: 0;
}

.stat-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 8px;
}

.stat-head span {
  font-size: 12.5px;
  color: var(--faint);
  white-space: nowrap;
}

.stat-head strong {
  font-size: 20px;
  font-weight: 700;
  line-height: 1.2;
  color: var(--ink);
  white-space: nowrap;
}

.stat-head strong small {
  font-size: 13px;
  font-weight: 500;
  color: var(--muted);
}

.stat-head strong.warn-text {
  font-size: 16px;
  color: var(--amber);
}

.stat-head strong.ok-text {
  font-size: 15px;
  color: var(--success);
}

.ws-stat .progress {
  height: 6px;
}

.stat-sub {
  margin-top: 7px;
  font-size: 12px;
  line-height: 1.55;
  color: var(--muted);
}

.essential-names {
  font-size: 12px;
  line-height: 1.65;
  color: var(--amber);
}

.essential-stat.ok .essential-names {
  color: var(--muted);
}

.locked-banner {
  align-items: center;
  margin-top: 14px;
}

.locked-banner > div {
  flex: 1 1 auto;
}

.locked-banner strong {
  display: block;
  font-size: 13.5px;
  font-weight: 600;
}

.locked-banner p {
  margin-top: 2px;
  font-size: 12.5px;
  opacity: 0.86;
}

/* ---------- Body ---------- */
.ws-body {
  display: grid;
  grid-template-columns: 226px minmax(0, 1fr);
  gap: 18px;
  align-items: start;
  margin-top: 16px;
}

.ws-side {
  position: sticky;
  top: 76px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-width: 0;
}

.side-card {
  padding: 8px 8px 10px;
}

.side-section {
  display: flex;
  flex-direction: column;
  gap: 1px;
}

.side-title {
  padding: 8px 9px 6px;
  font-size: 11.5px;
  font-weight: 600;
  color: var(--faint);
  letter-spacing: 0.08em;
}

.side-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  width: 100%;
  height: 36px;
  padding: 0 9px;
  border-radius: 8px;
  color: var(--ink-2);
  font-size: 13px;
  font-weight: 500;
  text-align: left;
  transition: background 0.14s ease, color 0.14s ease;
}

.side-item:hover {
  background: var(--surface-soft);
}

.side-item.active {
  background: var(--primary-soft);
  color: var(--primary);
  font-weight: 600;
}

.side-name {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.side-count {
  flex-shrink: 0;
  font-size: 11.5px;
  color: var(--faint);
}

.side-item.active .side-count {
  color: var(--primary);
}

.side-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #b8c5bf;
  flex-shrink: 0;
}

.side-dot.unpacked {
  background: #c48b4d;
}

.side-dot.packed {
  background: #4b9475;
}

.side-dot.essential {
  background: #c85e4f;
}

.side-divider {
  height: 1px;
  background: var(--line);
  margin: 8px 4px;
}

.side-summary {
  padding: 13px 13px 12px;
  border-radius: 12px;
  background: #f8faf8;
  border: 1px solid var(--line);
}

.side-summary-title {
  margin-bottom: 7px;
  font-size: 12px;
  font-weight: 600;
  color: var(--ink-2);
}

.source-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 3px 0;
  font-size: 12.5px;
  color: var(--muted);
}

.source-row strong {
  color: var(--ink-2);
  font-weight: 600;
}

.side-summary-note {
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px solid #e7ece9;
  font-size: 11.5px;
  line-height: 1.65;
  color: var(--faint);
}

.cat-row {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 3px 0;
  font-size: 12px;
  color: var(--muted);
}

.cat-label {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex: 1 1 auto;
  min-width: 0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.cat-label svg {
  color: var(--primary);
  flex-shrink: 0;
}

.cat-heavy {
  flex-shrink: 0;
  padding: 0 4px;
  border-radius: 3px;
  background: var(--amber-soft);
  color: var(--amber);
  font-style: normal;
  font-size: 10.5px;
  font-weight: 600;
  line-height: 1.55;
}

.cat-weight {
  flex-shrink: 0;
  color: var(--ink-2);
  font-weight: 600;
}

.cat-pct {
  flex-shrink: 0;
  width: 38px;
  text-align: right;
  color: var(--faint);
  font-size: 11px;
}

/* ---------- List ---------- */
.ws-list-card {
  min-width: 0;
  overflow: hidden;
}

.list-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 16px 20px 14px;
  border-bottom: 1px solid var(--line);
}

.list-head-left {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 9px;
}

.list-head h2 {
  font-size: 16px;
  font-weight: 700;
}

.list-count {
  font-size: 12.5px;
  color: var(--faint);
}

.list-head-tools {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.pack-switch {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 34px;
  padding: 0 10px;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: #fff;
  color: var(--muted);
  font-size: 12.5px;
  font-weight: 500;
  white-space: nowrap;
  transition: all 0.15s ease;
}

.pack-switch:hover {
  border-color: #b7c9c1;
  color: var(--ink-2);
}

.pack-switch.on {
  border-color: var(--primary);
  background: var(--primary-soft);
  color: var(--primary);
  font-weight: 600;
}

.pack-track {
  position: relative;
  display: inline-block;
  width: 26px;
  height: 15px;
  border-radius: 999px;
  background: #c9d5cf;
  transition: background 0.15s ease;
  flex-shrink: 0;
}

.pack-thumb {
  position: absolute;
  top: 2px;
  left: 2px;
  width: 11px;
  height: 11px;
  border-radius: 50%;
  background: #fff;
  transition: transform 0.15s ease;
}

.pack-switch.on .pack-track {
  background: var(--primary);
}

.pack-switch.on .pack-thumb {
  transform: translateX(11px);
}

.packing-loading {
  padding: 6px 0;
}

.list-search {
  position: relative;
  display: flex;
  align-items: center;
  width: 200px;
  flex-shrink: 0;
}

.list-search-icon {
  position: absolute;
  left: 10px;
  color: var(--faint);
  pointer-events: none;
}

.list-search input {
  width: 100%;
  height: 34px;
  padding: 0 28px 0 32px;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: var(--surface-soft);
  font-size: 12.5px;
  transition: all 0.15s ease;
}

.list-search input:focus {
  outline: none;
  background: #fff;
  border-color: var(--primary);
  box-shadow: 0 0 0 3px rgba(14, 86, 74, 0.08);
}

.list-search input::placeholder {
  color: var(--faint);
}

.list-search button {
  position: absolute;
  right: 6px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  border-radius: 5px;
  color: var(--faint);
}

.list-search button:hover {
  background: #e8eeea;
  color: var(--ink-2);
}

.item-list {
  padding: 0 8px;
}

.item-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 13px 12px;
  border-bottom: 1px solid #eef1ef;
  transition: background 0.15s ease;
}

.item-row:last-child {
  border-bottom: 0;
}

.item-row:hover {
  background: #fcfdfc;
}

.item-row.packed {
  background: #fafcfb;
}

.item-check {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  border-radius: 7px;
  border: 1.5px solid #b5c4bd;
  background: #fff;
  color: #fff;
  flex-shrink: 0;
  transition: all 0.15s ease;
}

.item-check:hover:not(:disabled) {
  border-color: var(--primary);
}

.item-check.on {
  background: var(--primary);
  border-color: var(--primary);
}

.item-check:disabled {
  opacity: 0.7;
}

.item-main {
  flex: 1 1 auto;
  min-width: 0;
}

.item-title-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px 8px;
}

.item-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--ink);
  line-height: 1.5;
  word-break: break-word;
}

.item-row.packed .item-name {
  color: var(--muted);
}

.item-cat {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: 12px;
  color: var(--faint);
  white-space: nowrap;
}

.item-parent {
  font-size: 11.5px;
  color: var(--muted);
}

.item-source {
  font-size: 11.5px;
  color: #a6b2ad;
  white-space: nowrap;
}

.item-note-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px 8px;
  margin-top: 3px;
  min-height: 22px;
}

.item-note {
  font-size: 12.5px;
  line-height: 1.55;
  color: var(--muted);
  word-break: break-word;
}

.item-note.empty {
  color: #b6c0bc;
}

.note-edit-btn {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 1px 4px;
  border-radius: 4px;
  font-size: 11.5px;
  color: #9ba8a3;
  transition: all 0.14s ease;
}

.note-edit-btn:hover {
  background: var(--primary-soft);
  color: var(--primary);
}

.note-editor {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 5px;
  max-width: 520px;
}

.note-input {
  height: 32px;
  font-size: 12.5px;
  padding: 0 9px;
}

.note-editor .btn {
  flex-shrink: 0;
}

.item-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.item-weight {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  min-width: 82px;
  line-height: 1.35;
}

.item-weight strong {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink);
  white-space: nowrap;
}

.item-row.packed .item-weight strong {
  color: var(--ink-2);
}

.item-weight small {
  font-size: 11px;
  color: var(--faint);
  white-space: nowrap;
}

.item-weight.editing {
  min-width: 240px;
}

.weight-editor {
  display: flex;
  align-items: center;
  gap: 5px;
}

.weight-editor .btn {
  flex-shrink: 0;
  height: 30px;
  padding: 0 8px;
  font-size: 12px;
}

.weight-input {
  width: 68px;
  height: 30px;
  padding: 0 6px;
  font-size: 12.5px;
  text-align: right;
}

.weight-unit {
  font-size: 11px;
  color: var(--faint);
}

.weight-edit-btn {
  margin-left: 4px;
  padding: 0 3px;
  font-size: 11px;
  color: #9ba8a3;
  border-radius: 3px;
  vertical-align: baseline;
  transition: all 0.14s ease;
}

.weight-edit-btn:hover {
  background: var(--primary-soft);
  color: var(--primary);
}

.item-qty {
  height: 32px;
  border-color: var(--line);
}

.item-qty button {
  width: 27px;
}

.item-qty input {
  width: 32px;
  font-size: 12.5px;
  border-left-color: var(--line);
  border-right-color: var(--line);
}

.qty-readonly {
  min-width: 40px;
  text-align: center;
  font-size: 13px;
  font-weight: 600;
  color: var(--muted);
}

.item-del {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  border-radius: 8px;
  color: #b0bcb7;
  flex-shrink: 0;
  transition: all 0.14s ease;
}

.item-del:hover:not(:disabled) {
  background: var(--danger-soft);
  color: var(--danger);
}

.item-del:disabled {
  opacity: 0.4;
}

/* ---------- Bottom sticky bar ---------- */
.ws-bottom-bar {
  position: sticky;
  bottom: 14px;
  z-index: 25;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-top: 18px;
  padding: 11px 14px 11px 18px;
  border-radius: 14px;
  border: 1px solid #d8e2dd;
  background: #fff;
  box-shadow: 0 8px 24px rgba(14, 42, 35, 0.1);
}

.bar-info {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  line-height: 1.55;
  color: var(--muted);
  min-width: 0;
}

.bar-info strong {
  color: var(--ink);
  font-weight: 600;
}

.bar-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--primary);
  flex-shrink: 0;
}

.bar-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

@media (max-width: 1080px) {
  .ws-body {
    grid-template-columns: 204px minmax(0, 1fr);
    gap: 14px;
  }

  .ws-stats {
    gap: 20px;
  }
}

@media (max-width: 920px) {
  .ws-body {
    grid-template-columns: 1fr;
  }

  .ws-side {
    position: static;
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 12px;
  }

  .side-summary {
    display: none;
  }

  .cat-strip-note {
    margin-left: 0;
    width: 100%;
  }

  .ws-loading-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 760px) {
  .ws-topline {
    align-items: flex-start;
    flex-direction: column;
    gap: 10px;
  }

  .ws-top-actions {
    width: 100%;
    justify-content: flex-start;
  }

  .ws-header {
    padding: 18px 16px 16px;
  }

  .ws-header-top {
    flex-direction: column;
    gap: 14px;
  }

  .ws-countdown {
    align-items: flex-start;
    text-align: left;
    max-width: none;
  }

  .ws-title-line h1 {
    font-size: 21px;
  }

  .ws-stats {
    grid-template-columns: 1fr;
    gap: 16px;
  }

  .ws-stat + .ws-stat {
    padding-top: 15px;
    border-top: 1px solid #edf0ee;
  }

  .ws-side {
    grid-template-columns: 1fr;
  }

  .side-card {
    display: flex;
    gap: 10px;
    overflow-x: auto;
    padding: 8px;
  }

  .side-section {
    flex-direction: row;
    align-items: center;
    gap: 4px;
    flex-shrink: 0;
  }

  .side-title {
    display: none;
  }

  .side-item {
    width: auto;
    white-space: nowrap;
    gap: 6px;
    background: var(--surface-soft);
  }

  .side-divider {
    width: 1px;
    height: 24px;
    margin: 0 2px;
    flex-shrink: 0;
  }

  .list-head {
    flex-direction: column;
    align-items: stretch;
    gap: 10px;
    padding: 14px 14px 12px;
  }

  .list-search {
    width: 100%;
  }

  .list-head-tools {
    width: 100%;
    flex-wrap: wrap;
    gap: 8px;
  }

  .pack-switch {
    flex: 0 0 auto;
  }

  .item-row {
    flex-wrap: wrap;
    align-items: flex-start;
    padding: 12px 10px;
    gap: 8px 10px;
  }

  .item-main {
    flex-basis: calc(100% - 36px);
  }

  .item-right {
    width: 100%;
    padding-left: 32px;
  }

  .item-weight {
    align-items: flex-start;
    margin-right: auto;
  }

  .ws-bottom-bar {
    flex-direction: column;
    align-items: stretch;
    gap: 9px;
    padding: 10px 12px;
    bottom: 8px;
  }

  .bar-actions {
    width: 100%;
  }

  .bar-actions .btn {
    flex: 1 1 0;
  }

  .locked-banner {
    flex-wrap: wrap;
  }

  .locked-banner .btn {
    margin-left: 27px;
  }
}
</style>
