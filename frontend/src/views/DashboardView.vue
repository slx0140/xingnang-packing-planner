<template>
  <div class="page dashboard">
    <div class="page-head">
      <div>
        <h1>{{ greetingText }}，{{ firstName }}</h1>
        <p class="sub">
          <template v-if="data">
            规划中 {{ data.planningCount }} 个，打包中 {{ data.packingCount }} 个，已完成 {{ data.completedCount }} 个。
          </template>
          <template v-else>正在整理你的旅行安排…</template>
        </p>
      </div>
      <div class="page-head-actions">
        <router-link to="/trips/new" class="btn btn-primary">
          <Plus :size="17" />新建旅行
        </router-link>
      </div>
    </div>

    <div v-if="loading" class="dash-loading">
      <div class="skeleton" style="height: 258px; border-radius: 18px"></div>
      <div class="dash-grid">
        <div class="skeleton" style="height: 250px; border-radius: 16px"></div>
        <div class="skeleton" style="height: 250px; border-radius: 16px"></div>
      </div>
    </div>

    <div v-else-if="error" class="card load-error">
      <EmptyState title="工作台暂时加载失败" :description="error" action-text="重新加载" @action="load" />
    </div>

    <template v-else-if="data">
      <!-- 当前行程 -->
      <section v-if="activeTrip" class="focus-card">
        <div class="focus-top">
          <div class="focus-main">
            <div class="focus-status">
              {{ activeTrip.status === 'PACKING' ? '正在打包' : '即将出发' }}
              <span class="focus-status-sep">·</span>
              {{ activeTrip.destination }}
            </div>
            <h2>{{ activeTrip.title }}</h2>
            <p class="focus-meta">
              <MapPin :size="15" />
              <span>{{ fmtDateRange(activeTrip.startDate, activeTrip.endDate) }}</span>
              <template v-if="activeTrip.days">
                <i>·</i>
                <span>{{ activeTrip.days }} 天</span>
              </template>
              <i>·</i>
              <span>{{ activeTrip.transport }}</span>
              <template v-if="activeTrip.weatherText">
                <i>·</i>
                <span>{{ activeTrip.weatherText }}</span>
              </template>
            </p>
            <div class="focus-tags">
              <span v-for="act in activeTrip.activities" :key="act">{{ act }}</span>
            </div>
          </div>

          <div class="focus-side">
            <span class="focus-countdown">{{ activeCountdown.label }}</span>
            <span class="focus-countdown-sub">
              {{ activeTrip.startDate && activeTrip.endDate
                ? `${fmtDateFull(activeTrip.startDate)}出发 · 共 ${activeTrip.days} 天`
                : '请补充出发和返程日期' }}
            </span>
            <router-link :to="`/trips/${activeTrip.id}`" class="btn focus-btn">
              {{ activeTrip.itemCount === 0 ? '生成第一份清单' : activeTrip.status === 'PACKING' ? '继续打包' : '进入清单工作台' }}
              <ArrowRight :size="17" />
            </router-link>
          </div>
        </div>

        <div class="focus-metrics">
          <div class="f-metric">
            <div class="f-metric-head">
              <span>打包进度</span>
              <strong class="num">{{ activeTrip.packedCount }}<small>/{{ activeTrip.itemCount }}</small></strong>
            </div>
            <div class="progress progress-light">
              <div class="progress-bar" :style="{ width: (activeTrip.itemCount ? activeTrip.progress : 0) + '%' }"></div>
            </div>
            <span class="f-metric-sub">
              {{ activeTrip.itemCount ? (activeTrip.progress >= 100 ? '已全部打包完成' : `还有 ${activeTrip.itemCount - activeTrip.packedCount} 件未打包`) : '清单为空，等待生成' }}
            </span>
          </div>

          <div class="f-metric">
            <div class="f-metric-head">
              <span>总重量 / 预算</span>
              <strong class="num" :class="{ 'over': activeTrip.overweight }">
                {{ fmtWeight(activeTrip.totalWeight) }}<small>/ {{ fmtWeight(activeTrip.budgetWeight) }}</small>
              </strong>
            </div>
            <div class="progress progress-light">
              <div
                class="progress-bar"
                :class="{ 'bar-danger': activeTrip.overweight }"
                :style="{ width: Math.min(weightPercent, 100) + '%' }"
              ></div>
            </div>
            <span class="f-metric-sub" :class="{ 'sub-warn': activeTrip.overweight }">
              {{ activeTrip.overweight ? `超出预算 ${fmtWeight(activeTrip.overweightAmount)}，需要减重` : `距离预算还有 ${fmtWeight(remainingWeight)}` }}
            </span>
          </div>

          <div class="f-metric">
            <div class="f-metric-head">
              <span>必需品</span>
              <strong class="num" :class="{ 'warn': activeTrip.essentialUnpackedCount > 0 }">
                {{ activeTrip.essentialUnpackedCount > 0 ? `${activeTrip.essentialUnpackedCount} 件未打包` : '已齐' }}
              </strong>
            </div>
            <p class="f-essentials">
              {{ activeTrip.essentialUnpackedCount > 0
                ? `还有 ${activeTrip.essentialUnpackedNames.join('、')} 没装进箱子`
                : (activeTrip.itemCount ? '证件、药品、充电设备都已打包' : '生成清单后会列出必需品') }}
            </p>
          </div>
        </div>
      </section>

      <section v-else class="card no-active">
        <EmptyState
          title="现在没有进行中的旅行"
          description="创建一段旅行，填好目的地和日期，系统会帮你生成清单、计算重量，出发前逐项打勾。"
          action-text="创建旅行"
          show-plus
          @action="$router.push('/trips/new')"
        />
      </section>

      <div class="dash-grid">
        <section class="dash-col">
          <div class="section-head">
            <h2 class="section-title">接下来出发</h2>
            <router-link to="/trips" class="link-btn">全部旅行 <ArrowRight :size="14" /></router-link>
          </div>
          <div class="card upcoming-card">
            <template v-if="nextTrips.length">
              <button
                v-for="trip in nextTrips"
                :key="trip.id"
                type="button"
                class="upcoming-row"
                @click="$router.push(`/trips/${trip.id}`)"
              >
                <span class="up-date">
                  <template v-if="trip.startDate">
                    <strong class="num">{{ dayOf(trip.startDate) }}</strong>
                    <small>{{ monthOf(trip.startDate) }}月</small>
                  </template>
                  <strong v-else class="up-date-tbd">待定</strong>
                </span>
                <span class="up-main">
                  <span class="up-title-line">
                    <strong>{{ trip.title }}</strong>
                    <span v-if="trip.weatherText" class="up-weather">{{ trip.weatherText }}</span>
                  </span>
                  <span class="up-meta">{{ trip.destination }} · {{ fmtDateRange(trip.startDate, trip.endDate) }}<template v-if="trip.days"> · {{ trip.days }} 天</template> · {{ trip.transport }}</span>
                  <span class="up-chips">
                    <span v-for="act in trip.activities" :key="act">{{ act }}</span>
                    <span class="up-count">{{ trip.itemCount ? `清单 ${trip.itemCount} 项` : '还没有清单' }}</span>
                  </span>
                </span>
                <span class="up-side">
                  <span class="up-countdown">{{ tripCountdown(trip).short }}</span>
                  <span class="up-budget">预算 {{ fmtWeight(trip.budgetWeight) }}</span>
                  <span class="up-arrow"><ArrowUpRight :size="17" /></span>
                </span>
              </button>
            </template>
            <EmptyState
              v-else
              title="暂时没有其他规划中的旅行"
              description="想好下一次去哪，就把日期和活动记下来，清单可以套用已有模板。"
            >
              <router-link to="/trips/new" class="btn btn-secondary btn-sm">新建旅行</router-link>
            </EmptyState>
          </div>
        </section>

        <section class="dash-col">
          <div class="section-head">
            <h2 class="section-title">需要留意</h2>
            <span class="hint">只统计未打包的必需品</span>
          </div>
          <div class="card alerts-card">
            <template v-if="data.alerts && data.alerts.length">
              <div v-for="alert in data.alerts" :key="alert.tripId" class="alert-row">
                <span class="alert-mark"><TriangleAlert :size="17" /></span>
                <div class="alert-text">
                  <strong>{{ alert.tripTitle }}</strong>
                  <p>还有 {{ alert.essentialUnpackedCount }} 件必需品未打包：{{ (alert.names || []).join('、') }}</p>
                </div>
                <router-link :to="`/trips/${alert.tripId}`" class="link-btn alert-link">去打包 <ArrowRight :size="14" /></router-link>
              </div>
            </template>
            <div v-else class="alert-empty">
              <span class="ok-mark"><Check :size="17" /></span>
              <div>
                <strong>{{ activeTrip ? '必需品都装好了' : '暂时没有需要处理的提醒' }}</strong>
                <p>{{ activeTrip ? '充电宝随身带、不托运，证件和常用药放在随身包里。' : '创建旅行并生成清单后，这里会提醒你还没打包的必需品。' }}</p>
              </div>
            </div>
          </div>

          <div class="section-head templates-head">
            <h2 class="section-title">最近模板</h2>
            <router-link to="/templates" class="link-btn">模板与历史 <ArrowRight :size="14" /></router-link>
          </div>
          <div class="card template-mini-card">
            <template v-if="data.recentTemplates && data.recentTemplates.length">
              <router-link
                v-for="tpl in data.recentTemplates"
                :key="tpl.id"
                :to="{ path: '/templates', query: { tab: 'templates', open: tpl.id } }"
                class="tpl-mini-row"
              >
                <span class="tpl-mini-icon"><Files :size="17" /></span>
                <span class="tpl-mini-main">
                  <strong>{{ tpl.name }}</strong>
                  <small>{{ tpl.mine ? '我的模板' : `来自 ${tpl.ownerName}` }} · {{ tpl.itemCount }} 项 · {{ fmtWeight(tpl.totalWeight) }}</small>
                </span>
                <span v-if="tpl.isPublic" class="tag tag-teal">公共</span>
                <ChevronRight :size="16" class="tpl-chevron" />
              </router-link>
            </template>
            <div v-else class="tpl-mini-empty">
              <p>还没有保存过模板。在清单工作台点击“保存为模板”，下次出发就能直接套用。</p>
            </div>
          </div>
        </section>
      </div>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import {
  Plus, ArrowRight, MapPin, ArrowUpRight, TriangleAlert, Check, Files, ChevronRight,
} from 'lucide-vue-next'
import EmptyState from '../components/EmptyState.vue'
import { dashboardApi } from '../api'
import { useAuth } from '../store/auth'
import {
  greeting, fmtWeight, fmtDateRange, fmtDateFull, tripCountdown, parseDate, clampPercent,
} from '../utils/format'

const { state } = useAuth()
const data = ref(null)
const loading = ref(true)
const error = ref('')

const firstName = computed(() => state.user?.realName || state.user?.username || '旅行者')
const greetingText = computed(() => greeting())
const activeTrip = computed(() => (data.value ? data.value.activeTrip : null))
const activeCountdown = computed(() => tripCountdown(activeTrip.value))
const remainingWeight = computed(() => {
  if (!activeTrip.value) return 0
  return Math.max(Number(activeTrip.value.budgetWeight || 0) - Number(activeTrip.value.totalWeight || 0), 0)
})
const weightPercent = computed(() => {
  if (!activeTrip.value) return 0
  const budget = Number(activeTrip.value.budgetWeight || 0)
  if (!budget) return 0
  return clampPercent((Number(activeTrip.value.totalWeight || 0) / budget) * 100)
})
const nextTrips = computed(() => {
  if (!data.value) return []
  const active = data.value.activeTrip
  return (data.value.upcomingTrips || []).filter((trip) => !active || trip.id !== active.id).slice(0, 3)
})

function monthOf(value) {
  const date = parseDate(value)
  return date ? date.getMonth() + 1 : ''
}

function dayOf(value) {
  const date = parseDate(value)
  return date ? String(date.getDate()).padStart(2, '0') : ''
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    data.value = await dashboardApi.get()
  } catch (e) {
    error.value = e.message || '请稍后重试'
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.dash-loading .dash-grid {
  margin-top: 22px;
}

.dash-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.5fr) minmax(320px, 1fr);
  gap: 24px;
  margin-top: 24px;
  align-items: start;
}

.dash-col {
  min-width: 0;
}

.load-error {
  padding: 12px;
}

/* ---------- Focus card ---------- */
.focus-card {
  padding: 26px 28px 22px;
  border-radius: 16px;
  color: #fff;
  background: #0e564a;
  box-shadow: 0 8px 22px rgba(12, 52, 44, 0.14);
}

.focus-top {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 28px;
}

.focus-main {
  min-width: 0;
}

.focus-status {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 12.5px;
  font-weight: 500;
  color: rgba(255, 255, 255, 0.74);
}

.focus-status-sep {
  opacity: 0.5;
}

.focus-main h2 {
  margin-top: 9px;
  font-size: clamp(23px, 2.1vw, 29px);
  font-weight: 700;
  line-height: 1.32;
  letter-spacing: 0.005em;
}

.focus-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 10px;
  font-size: 13.5px;
  color: rgba(255, 255, 255, 0.72);
}

.focus-meta i {
  font-style: normal;
  opacity: 0.45;
}

.focus-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
  margin-top: 13px;
}

.focus-tags span {
  padding: 2px 9px;
  border-radius: 5px;
  background: rgba(255, 255, 255, 0.1);
  color: rgba(255, 255, 255, 0.88);
  font-size: 12px;
  line-height: 1.6;
}

.focus-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  text-align: right;
  flex-shrink: 0;
  max-width: 240px;
}

.focus-countdown {
  font-size: 20px;
  font-weight: 700;
  line-height: 1.35;
  color: #f4d29d;
}

.focus-countdown-sub {
  margin-top: 4px;
  font-size: 12.5px;
  color: rgba(255, 255, 255, 0.58);
  white-space: nowrap;
}

.focus-btn {
  margin-top: 18px;
  height: 38px;
  padding: 0 15px;
  background: #fff;
  color: var(--primary-deep);
  border-radius: 9px;
  font-size: 13.5px;
}

.focus-btn:hover {
  background: #f2f5f1;
}

.focus-metrics {
  position: relative;
  z-index: 1;
  display: grid;
  grid-template-columns: 1fr 1fr 1.15fr;
  gap: 26px;
  margin-top: 22px;
  padding-top: 19px;
  border-top: 1px solid rgba(255, 255, 255, 0.12);
}

.f-metric {
  min-width: 0;
}

.f-metric-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 8px;
}

.f-metric-head span {
  font-size: 12.5px;
  color: rgba(255, 255, 255, 0.58);
  white-space: nowrap;
}

.f-metric-head strong {
  font-size: 20px;
  font-weight: 700;
  line-height: 1.2;
  color: #fff;
  white-space: nowrap;
}

.f-metric-head strong small {
  font-size: 13px;
  font-weight: 500;
  color: rgba(255, 255, 255, 0.58);
}

.f-metric-head strong.warn {
  color: #f3cb90;
  font-size: 16px;
}

.f-metric-head strong.over {
  color: #ffb7ae;
}

.f-metric .progress {
  height: 6px;
}

.f-metric .progress-bar.bar-danger {
  background: #f2a79e;
}

.f-metric-sub {
  display: block;
  margin-top: 7px;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.58);
  line-height: 1.5;
}

.f-metric-sub.sub-warn {
  color: #ffc2ba;
}

.f-essentials {
  margin-top: 2px;
  font-size: 12px;
  line-height: 1.65;
  color: rgba(255, 255, 255, 0.62);
}

.no-active {
  padding: 8px;
}

/* ---------- Upcoming ---------- */
.upcoming-card {
  padding: 6px 8px;
}

.upcoming-row {
  display: flex;
  align-items: center;
  gap: 14px;
  width: 100%;
  padding: 14px 12px;
  border-radius: 11px;
  text-align: left;
  transition: background 0.15s ease;
}

.upcoming-row + .upcoming-row {
  border-top: 1px solid #edf0ee;
  border-radius: 0 0 11px 11px;
}

.upcoming-row:hover {
  background: #f8faf8;
}

.up-date {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 50px;
  height: 52px;
  border-radius: 10px;
  background: var(--surface-soft);
  border: 1px solid var(--line);
  flex-shrink: 0;
  line-height: 1.15;
}

.up-date strong {
  font-size: 19px;
  font-weight: 700;
  color: var(--primary);
}

.up-date strong.up-date-tbd {
  font-size: 12px;
  font-weight: 600;
  color: var(--muted);
}

.up-date small {
  font-size: 11px;
  color: var(--faint);
}

.up-main {
  display: flex;
  flex-direction: column;
  min-width: 0;
  flex: 1 1 auto;
}

.up-title-line {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.up-title-line strong {
  font-size: 14.5px;
  font-weight: 600;
  color: var(--ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.up-weather {
  flex-shrink: 0;
  font-size: 11.5px;
  color: var(--muted);
}

.up-meta {
  margin-top: 3px;
  font-size: 12.5px;
  color: var(--muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.up-chips {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 7px;
  font-size: 11.5px;
  color: var(--ink-2);
}

.up-chips > span {
  padding: 1px 6px;
  border-radius: 4px;
  background: #f0f3f1;
}

.up-chips .up-count {
  background: transparent;
  padding: 0;
  color: var(--faint);
}

.up-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 2px;
  flex-shrink: 0;
}

.up-countdown {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--primary);
  white-space: nowrap;
}

.up-budget {
  font-size: 11.5px;
  color: var(--faint);
  white-space: nowrap;
}

.up-arrow {
  display: none;
  color: var(--faint);
}

/* ---------- Alerts ---------- */
.alerts-card {
  padding: 6px 18px;
}

.alert-row {
  display: flex;
  align-items: flex-start;
  gap: 11px;
  padding: 15px 0;
}

.alert-row + .alert-row {
  border-top: 1px solid #edf0ee;
}

.alert-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 9px;
  background: var(--amber-soft);
  color: var(--amber);
  flex-shrink: 0;
}

.alert-text {
  flex: 1 1 auto;
  min-width: 0;
}

.alert-text strong {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink);
}

.alert-text p {
  margin-top: 3px;
  font-size: 12.5px;
  line-height: 1.65;
  color: var(--muted);
}

.alert-link {
  flex-shrink: 0;
  margin-top: 5px;
  white-space: nowrap;
}

.alert-empty {
  display: flex;
  align-items: flex-start;
  gap: 11px;
  padding: 16px 0 17px;
}

.ok-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 9px;
  background: var(--success-soft);
  color: var(--success);
  flex-shrink: 0;
}

.alert-empty strong {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink);
}

.alert-empty p {
  margin-top: 3px;
  font-size: 12.5px;
  line-height: 1.65;
  color: var(--muted);
}

/* ---------- Mini templates ---------- */
.templates-head {
  margin-top: 22px;
}

.template-mini-card {
  padding: 6px 8px;
}

.tpl-mini-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 11px 10px;
  border-radius: 10px;
  transition: background 0.15s ease;
}

.tpl-mini-row + .tpl-mini-row {
  border-top: 1px solid #edf0ee;
  border-radius: 0 0 10px 10px;
}

.tpl-mini-row:hover {
  background: #f8faf8;
}

.tpl-mini-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: var(--primary-softer);
  color: var(--primary);
  flex-shrink: 0;
}

.tpl-mini-main {
  display: flex;
  flex-direction: column;
  flex: 1 1 auto;
  min-width: 0;
  line-height: 1.4;
}

.tpl-mini-main strong {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tpl-mini-main small {
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--faint);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tpl-chevron {
  color: var(--faint);
  flex-shrink: 0;
}

.tpl-mini-empty {
  padding: 18px 12px 20px;
  font-size: 13px;
  line-height: 1.75;
  color: var(--muted);
}

@media (max-width: 1080px) {
  .dash-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 760px) {
  .focus-card {
    padding: 20px 18px 18px;
  }

  .focus-top {
    flex-direction: column;
    gap: 16px;
  }

  .focus-side {
    align-items: flex-start;
    text-align: left;
    max-width: none;
  }

  .focus-btn {
    margin-top: 12px;
  }

  .focus-metrics {
    grid-template-columns: 1fr;
    gap: 18px;
  }

  .f-metric + .f-metric {
    padding-top: 16px;
    border-top: 1px solid rgba(255, 255, 255, 0.1);
  }

  .up-side .up-budget {
    display: none;
  }
}
</style>
