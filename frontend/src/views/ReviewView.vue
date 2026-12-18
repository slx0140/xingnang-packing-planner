<template>
  <div class="page page-narrow review-page">
    <div class="rv-topline">
      <router-link :to="`/trips/${tripId}`" class="back-link"><ArrowLeft :size="17" />返回清单工作台</router-link>
    </div>

    <div v-if="loading" class="rv-loading">
      <div class="skeleton skeleton-text" style="width: 180px; height: 24px"></div>
      <div class="skeleton" style="height: 176px; border-radius: 16px; margin-top: 16px"></div>
      <div class="skeleton" style="height: 420px; border-radius: 16px; margin-top: 16px"></div>
    </div>

    <div v-else-if="loadError" class="card" style="margin-top: 30px">
      <EmptyState title="复盘内容加载失败" :description="loadError" action-text="重新加载" @action="init">
        <router-link to="/trips" class="btn btn-secondary">返回我的旅行</router-link>
      </EmptyState>
    </div>

    <template v-else-if="trip">
      <div class="page-head">
        <div>
          <h1>旅行复盘</h1>
          <p class="sub">回看这次带的东西，把没用上的记下来，下一次的清单会更贴近你的需要。</p>
        </div>
        <div v-if="isCompleted && review" class="page-head-actions">
          <button type="button" class="btn btn-primary" @click="$router.push({ path: '/templates', query: { tab: 'history' } })">
            完成复盘，查看历史 <ArrowRight :size="16" />
          </button>
        </div>
      </div>

      <!-- 还没结束 -->
      <div v-if="!isCompleted" class="card">
        <EmptyState
          title="这次旅行还没有结束"
          description="复盘标记只对“已完成”的旅行开放。先结束旅行并锁定清单，再把这次没用上的物品标出来。"
        >
          <button type="button" class="btn btn-primary" :disabled="finishing" @click="finishAndReview">
            <LoaderCircle v-if="finishing" :size="17" class="spin" />
            {{ finishing ? '正在结束…' : '结束旅行，开始复盘' }}
          </button>
          <router-link :to="`/trips/${tripId}`" class="btn btn-secondary">返回清单工作台</router-link>
        </EmptyState>
      </div>

      <template v-else-if="review">
        <!-- 复盘概览 -->
        <section class="card rv-head">
          <div class="rv-head-main">
            <div class="rv-trip-line">
              <h2>{{ trip.title }}</h2>
              <span class="tag tag-teal tag-dot">已完成</span>
            </div>
            <p class="rv-trip-meta">
              <MapPin :size="14" />{{ trip.destination }}
              <i>·</i>{{ fmtDateRange(trip.startDate, trip.endDate) }}
              <i>·</i>{{ trip.days }} 天
              <i>·</i>{{ trip.transport }}
            </p>
            <div class="rv-progress-row">
              <span>使用率</span>
              <div class="progress rv-progress">
                <div class="progress-bar" :class="{ warn: usedPercent < 70 }" :style="{ width: usedPercent + '%' }"></div>
              </div>
              <strong class="num">{{ usedPercent }}%</strong>
            </div>
            <p class="rv-head-text">
              <template v-if="stats.unusedCount > 0">
                这次有 <strong>{{ stats.unusedCount }} 件</strong>物品没用上，共 <strong>{{ fmtWeight(stats.unusedWeight) }}</strong>。下次同类行程生成清单时，它们会降低推荐权重并默认不勾选。
              </template>
              <template v-else>
                这次带的东西都用上了，暂时没有需要降低推荐权重的物品。
              </template>
            </p>
          </div>

          <div class="rv-stats">
            <div class="rv-stat">
              <span>带了多少</span>
              <strong class="num">{{ stats.totalCount }}<small> 项</small></strong>
            </div>
            <div class="rv-stat">
              <span>用上了</span>
              <strong class="num ok">{{ stats.usedCount }}<small> 项</small></strong>
            </div>
            <div class="rv-stat">
              <span>没用到</span>
              <strong class="num" :class="{ warn: stats.unusedCount > 0 }">{{ stats.unusedCount }}<small> 项</small></strong>
            </div>
            <div class="rv-stat">
              <span>多带重量</span>
              <strong class="num" :class="{ warn: stats.unusedCount > 0 }">{{ fmtWeight(stats.unusedWeight) }}</strong>
            </div>
          </div>
        </section>

        <div class="banner banner-teal rv-tip">
          <Info :size="17" />
          <span>默认所有物品都是“用上了”。哪件没用到，就点那一行的“未使用”；每次点击都会立即保存，不需要另外提交。证件、药品等必需品可以标记，但不会参与下次降权。</span>
        </div>

        <div v-if="review.items.length === 0" class="card">
          <EmptyState
            title="这次旅行没有记录清单"
            description="没有清单项可以复盘。返回清单工作台重新开启打包后可以补充物品。"
          >
            <router-link :to="`/trips/${tripId}`" class="btn btn-primary">返回清单工作台</router-link>
          </EmptyState>
        </div>

        <div v-else class="rv-layout">
          <section class="card rv-list-card">
            <div class="rv-list-head">
              <h3>逐项回顾</h3>
              <span>共 {{ review.items.length }} 项 · 点击右侧按钮标记</span>
            </div>
            <div class="rv-list">
              <div
                v-for="item in review.items"
                :key="item.id"
                class="rv-row"
                :class="{ unused: !item.usedFlag, essential: item.essential }"
              >
                <span class="rv-cat-icon"><CategoryIcon :name="item.category" :size="18" /></span>
                <div class="rv-row-main">
                  <div class="rv-row-title">
                    <strong>{{ item.name }}</strong>
                    <span v-if="item.essential" class="tag tag-amber">必需品</span>
                    <span class="rv-cat">{{ item.category }}</span>
                    <span v-if="!item.usedFlag" class="rv-unused-tag">{{ item.essential ? '已标未使用 · 不降权' : '这次没用上' }}</span>
                  </div>
                  <p class="rv-row-sub">
                    × {{ item.quantity }} · 单重 {{ fmtWeight(item.weight) }} · 小计 {{ fmtWeight(Number(item.weight) * Number(item.quantity)) }}
                    <template v-if="item.note"> · 备注：{{ item.note }}</template>
                  </p>
                </div>
                <div class="rv-toggle" role="group" :aria-label="`${item.name}是否用上`">
                  <button
                    type="button"
                    class="rv-btn used"
                    :class="{ active: item.usedFlag }"
                    :disabled="isPending(item.id)"
                    :aria-pressed="item.usedFlag"
                    @click="mark(item, true)"
                  >
                    <LoaderCircle v-if="isPending(item.id) && item.usedFlag" :size="13" class="spin" />
                    <Check v-else :size="14" />用上了
                  </button>
                  <button
                    type="button"
                    class="rv-btn unused"
                    :class="{ active: !item.usedFlag }"
                    :disabled="isPending(item.id)"
                    :aria-pressed="!item.usedFlag"
                    @click="mark(item, false)"
                  >
                    <LoaderCircle v-if="isPending(item.id) && !item.usedFlag" :size="13" class="spin" />
                    <X v-else :size="14" />未使用
                  </button>
                </div>
              </div>
            </div>
          </section>

          <aside class="rv-aside">
            <div class="card aside-card">
              <h3>这次多带了什么</h3>
              <template v-if="unusedItems.length">
                <div v-for="item in unusedItems" :key="item.id" class="unused-item">
                  <span class="unused-dot" :class="{ essential: item.essential }"></span>
                  <span class="unused-name">{{ item.name }}</span>
                  <span class="unused-weight num">{{ fmtWeight(Number(item.weight) * Number(item.quantity)) }}</span>
                </div>
                <div class="unused-total">
                  <span>合计</span>
                  <strong class="num">{{ fmtWeight(stats.unusedWeight) }}</strong>
                </div>
              </template>
              <p v-else class="aside-empty">没有标记为未使用的物品。</p>
            </div>

            <div class="aside-note">
              <p class="aside-note-title">下次生成清单时会怎样</p>
              <ol>
                <li>只有与这次活动标签有重叠的行程，才会参考这次复盘。</li>
                <li>非必需品如果上次没用到，下次会排在分类末尾并默认不勾选。</li>
                <li>需要时仍可手动勾选；证件、药品等必需品始终推荐，不降权。</li>
              </ol>
            </div>
          </aside>
        </div>
      </template>
    </template>

  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft, ArrowRight, MapPin, Info, Check, X, LoaderCircle,
} from 'lucide-vue-next'
import EmptyState from '../components/EmptyState.vue'
import CategoryIcon from '../components/CategoryIcon.vue'
import { tripsApi, tripItemsApi } from '../api'
import { fmtWeight, fmtDateRange, clampPercent } from '../utils/format'
import { toast } from '../store/toast'

const route = useRoute()
const router = useRouter()
const tripId = computed(() => route.params.id)

const loading = ref(true)
const loadError = ref('')
const trip = ref(null)
const review = ref(null)
const finishing = ref(false)
const pendingIds = ref(new Set())

const isCompleted = computed(() => trip.value && trip.value.status === 'COMPLETED')

const stats = computed(() => {
  const items = review.value ? review.value.items || [] : []
  let usedCount = 0
  let unusedCount = 0
  let unusedWeight = 0
  for (const item of items) {
    const sub = Number(item.weight || 0) * Number(item.quantity || 0)
    if (item.usedFlag) usedCount++
    else {
      unusedCount++
      unusedWeight += sub
    }
  }
  return {
    totalCount: items.length,
    usedCount,
    unusedCount,
    unusedWeight: Math.round(unusedWeight * 100) / 100,
  }
})

const usedPercent = computed(() => {
  if (!stats.value.totalCount) return 0
  return clampPercent((stats.value.usedCount / stats.value.totalCount) * 100)
})

const unusedItems = computed(() => {
  if (!review.value) return []
  return (review.value.items || []).filter((item) => !item.usedFlag)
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

async function loadReview() {
  const data = await tripsApi.review(tripId.value)
  review.value = data
}

async function init() {
  loading.value = true
  loadError.value = ''
  try {
    trip.value = await tripsApi.get(tripId.value)
    if (trip.value.status === 'COMPLETED') {
      await loadReview()
    } else {
      review.value = null
    }
  } catch (e) {
    loadError.value = e.message || '请稍后重试'
  } finally {
    loading.value = false
  }
}

async function finishAndReview() {
  if (finishing.value || !trip.value) return
  finishing.value = true
  try {
    const payload = {
      title: trip.value.title,
      destination: trip.value.destination,
      startDate: trip.value.startDate,
      endDate: trip.value.endDate,
      transport: trip.value.transport,
      activities: trip.value.activities,
      budgetWeight: Number(trip.value.budgetWeight),
      status: 'COMPLETED',
    }
    trip.value = await tripsApi.update(tripId.value, payload)
    await loadReview()
    toast.success('行程已结束，可以开始标记未使用物品了')
  } catch (e) {
    toast.error(e.message || '操作失败，请稍后重试')
  } finally {
    finishing.value = false
  }
}

async function mark(item, used) {
  if (isPending(item.id)) return
  if (Boolean(item.usedFlag) === Boolean(used)) return
  setPending(item.id, true)
  try {
    const updated = await tripItemsApi.markUsed(item.id, used)
    const list = [...review.value.items]
    const index = list.findIndex((i) => i.id === item.id)
    if (index > -1) list.splice(index, 1, { ...list[index], ...updated })
    review.value = { ...review.value, items: list }
    if (used) {
      toast.success(`「${item.name}」已恢复为已使用`)
    } else {
      toast.success(item.essential
        ? `「${item.name}」已标为未使用；它是必需品，不会降低推荐权重`
        : `「${item.name}」已标为未使用，下次同类行程会降低推荐`)
    }
  } catch (e) {
    toast.error(e.message || '标记失败，请稍后重试')
  } finally {
    setPending(item.id, false)
  }
}

onMounted(init)
</script>

<style scoped>
.review-page {
  padding-bottom: 64px;
}

.rv-topline {
  margin-bottom: 12px;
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

.rv-head {
  display: flex;
  align-items: stretch;
  gap: 28px;
  padding: 24px 26px;
}

.rv-head-main {
  flex: 1 1 auto;
  min-width: 0;
}

.rv-trip-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.rv-trip-line h2 {
  font-size: 21px;
  font-weight: 700;
  line-height: 1.4;
}

.rv-trip-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 6px;
  font-size: 13px;
  color: var(--muted);
}

.rv-trip-meta i {
  font-style: normal;
  color: #c2ccc7;
}

.rv-progress-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 16px;
  max-width: 380px;
  font-size: 12.5px;
  color: var(--faint);
}

.rv-progress {
  flex: 1 1 auto;
  height: 6px;
}

.rv-progress-row strong {
  font-size: 13px;
  color: var(--ink-2);
  font-weight: 600;
}

.rv-head-text {
  margin-top: 10px;
  font-size: 13.5px;
  line-height: 1.7;
  color: var(--muted);
}

.rv-head-text strong {
  color: var(--ink);
  font-weight: 600;
}

.rv-stats {
  display: grid;
  grid-template-columns: repeat(2, minmax(116px, 1fr));
  gap: 1px;
  align-self: stretch;
  width: 320px;
  flex-shrink: 0;
  border: 1px solid var(--line);
  border-radius: 12px;
  background: var(--line);
  overflow: hidden;
}

.rv-stat {
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 2px;
  padding: 11px 14px;
  background: var(--surface-soft);
}

.rv-stat span {
  font-size: 12px;
  color: var(--faint);
}

.rv-stat strong {
  font-size: 21px;
  font-weight: 700;
  line-height: 1.3;
  color: var(--ink);
  white-space: nowrap;
}

.rv-stat strong small {
  font-size: 12px;
  font-weight: 500;
  color: var(--muted);
}

.rv-stat strong.ok {
  color: var(--success);
}

.rv-stat strong.warn {
  color: var(--amber);
}

.rv-tip {
  margin-top: 14px;
}

.rv-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 268px;
  gap: 18px;
  align-items: start;
  margin-top: 16px;
}

.rv-list-card {
  overflow: hidden;
  min-width: 0;
}

.rv-list-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding: 15px 20px 13px;
  border-bottom: 1px solid var(--line);
}

.rv-list-head h3 {
  font-size: 15.5px;
  font-weight: 700;
}

.rv-list-head span {
  font-size: 12.5px;
  color: var(--faint);
}

.rv-list {
  padding: 0 8px;
}

.rv-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 13px 12px;
  border-bottom: 1px solid #eef1ef;
  transition: background 0.16s ease;
}

.rv-row:last-child {
  border-bottom: 0;
}

.rv-row.unused {
  background: #fffbf6;
}

.rv-cat-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: var(--surface-soft);
  border: 1px solid #e9eeeb;
  color: var(--ink-2);
  flex-shrink: 0;
}

.rv-row.unused .rv-cat-icon {
  background: #fbf1e3;
  border-color: #f1dfc7;
  color: var(--amber);
}

.rv-row-main {
  flex: 1 1 auto;
  min-width: 0;
}

.rv-row-title {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 3px 8px;
}

.rv-row-title strong {
  font-size: 14px;
  font-weight: 600;
  color: var(--ink);
}

.rv-cat {
  font-size: 12px;
  color: var(--faint);
}

.rv-unused-tag {
  font-size: 11.5px;
  font-weight: 600;
  color: var(--amber);
}

.rv-row-sub {
  margin-top: 3px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--faint);
  word-break: break-word;
}

.rv-toggle {
  display: inline-flex;
  align-items: center;
  flex-shrink: 0;
  padding: 3px;
  border-radius: 9px;
  background: var(--surface-soft);
  border: 1px solid var(--line);
}

.rv-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  height: 30px;
  padding: 0 10px;
  border-radius: 6px;
  font-size: 12.5px;
  font-weight: 500;
  color: var(--muted);
  white-space: nowrap;
  transition: all 0.16s ease;
}

.rv-btn:hover:not(:disabled):not(.active) {
  color: var(--ink);
}

.rv-btn.used.active {
  background: var(--primary);
  color: #fff;
  font-weight: 600;
  box-shadow: 0 1px 3px rgba(10, 53, 47, 0.2);
}

.rv-btn.unused.active {
  background: #fff;
  color: var(--amber);
  font-weight: 600;
  box-shadow: 0 1px 4px rgba(90, 55, 15, 0.14);
}

.rv-btn:disabled {
  opacity: 0.65;
}

.rv-aside {
  position: sticky;
  top: 78px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-width: 0;
}

.aside-card {
  padding: 16px 16px 14px;
}

.aside-card h3 {
  font-size: 14px;
  font-weight: 700;
  margin-bottom: 10px;
}

.unused-item {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 6px 0;
  font-size: 13px;
  border-bottom: 1px dashed #e8edea;
}

.unused-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--amber);
  flex-shrink: 0;
}

.unused-dot.essential {
  background: var(--faint);
}

.unused-name {
  flex: 1 1 auto;
  min-width: 0;
  color: var(--ink-2);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.unused-weight {
  font-size: 12px;
  color: var(--muted);
  flex-shrink: 0;
}

.unused-total {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 10px;
  font-size: 12.5px;
  color: var(--muted);
}

.unused-total strong {
  color: var(--amber);
  font-weight: 700;
}

.aside-empty {
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--faint);
}

.aside-note {
  padding: 14px 15px 13px;
  border-radius: 12px;
  background: var(--primary-softer);
  border: 1px solid #dbe9e2;
}

.aside-note-title {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--primary-deep);
  margin-bottom: 6px;
}

.aside-note ol {
  list-style: decimal;
  padding-left: 16px;
  font-size: 12.5px;
  line-height: 1.75;
  color: var(--muted);
}

.aside-note li + li {
  margin-top: 4px;
}

@media (max-width: 1000px) {
  .rv-head {
    flex-direction: column;
    gap: 18px;
  }

  .rv-stats {
    width: 100%;
    grid-template-columns: repeat(4, minmax(0, 1fr));
  }

  .rv-layout {
    grid-template-columns: 1fr;
  }

  .rv-aside {
    position: static;
    display: grid;
    grid-template-columns: 1fr 1fr;
  }
}

@media (max-width: 700px) {
  .rv-head {
    padding: 18px 16px;
  }

  .rv-stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .rv-row {
    flex-wrap: wrap;
    align-items: flex-start;
  }

  .rv-row-main {
    flex-basis: calc(100% - 50px);
  }

  .rv-toggle {
    margin-left: 48px;
  }

  .rv-aside {
    grid-template-columns: 1fr;
  }

  .rv-list-head {
    flex-direction: column;
    gap: 3px;
    padding: 14px 15px 11px;
  }
}
</style>
