<template>
  <article class="trip-card card" :class="{ completed: trip.status === 'COMPLETED' }">
    <div class="trip-top">
      <div class="date-block" aria-hidden="true">
        <span class="month">{{ month }}月</span>
        <strong class="day num">{{ day }}</strong>
        <span class="weekday">{{ weekday }}</span>
      </div>

      <div class="trip-info">
        <div class="title-line">
          <h3>{{ trip.title }}</h3>
          <span class="status-tag" :class="trip.status.toLowerCase()">
            <i></i>{{ statusLabel(trip.status) }}
          </span>
          <span v-if="trip.overweight" class="tag tag-red">超重 {{ fmtWeight(trip.overweightAmount) }}</span>
        </div>
        <p class="meta-line">
          <MapPin :size="14" />
          <span>{{ trip.destination }}</span>
          <i>·</i>
          <span :class="{ 'meta-pending': !trip.startDate || !trip.endDate }">{{ fmtDateRange(trip.startDate, trip.endDate) }}</span>
          <template v-if="trip.days">
            <i>·</i>
            <span>{{ trip.days }} 天</span>
          </template>
          <i>·</i>
          <span>{{ trip.transport }}</span>
        </p>
        <div class="activity-line">
          <span v-for="act in trip.activities" :key="act" class="activity-text">{{ act }}</span>
          <span v-if="trip.weatherText" class="weather-text"><CloudSun :size="14" />{{ trip.weatherText }}</span>
        </div>
      </div>

      <div class="trip-side">
        <span class="countdown" :class="countdown.tone">{{ countdown.short }}</span>
        <span class="countdown-sub">{{ countdown.label }}</span>
      </div>
    </div>

    <div class="trip-bottom">
      <div class="metric progress-metric">
        <div class="metric-head">
          <span class="metric-label">{{ trip.status === 'COMPLETED' ? '打包情况' : '打包进度' }}</span>
          <span class="metric-value num">{{ trip.itemCount ? `${trip.packedCount}/${trip.itemCount}` : '未生成' }}</span>
        </div>
        <div class="progress" :class="{ 'progress-thin': !trip.itemCount }">
          <div class="progress-bar" :style="{ width: (trip.itemCount ? trip.progress : 0) + '%' }"></div>
        </div>
      </div>

      <div class="metric weight-metric">
        <div class="metric-head">
          <span class="metric-label">总重量</span>
          <span class="metric-value num" :class="{ 'text-danger': trip.overweight }">
            {{ fmtWeight(trip.totalWeight) }} <small>/ {{ fmtWeight(trip.budgetWeight) }}</small>
          </span>
        </div>
        <div class="progress" :class="{ 'progress-thin': !trip.itemCount }">
          <div
            class="progress-bar"
            :class="{ danger: trip.overweight, warn: !trip.overweight && weightPercent >= 85 }"
            :style="{ width: Math.min(weightPercent, 100) + '%' }"
          ></div>
        </div>
      </div>

      <div class="metric note-metric">
        <template v-if="trip.status === 'COMPLETED'">
          <span class="note-main" :class="{ 'text-amber': trip.unusedCount > 0 }">
            {{ trip.unusedCount > 0 ? `有 ${trip.unusedCount} 件未使用` : '物品全部用上了' }}
          </span>
          <span class="note-sub">{{ trip.unusedCount > 0 ? `多带 ${fmtWeight(trip.unusedWeight)}` : '复盘已完成' }}</span>
        </template>
        <template v-else-if="trip.essentialUnpackedCount > 0">
          <span class="note-main text-amber">还有 {{ trip.essentialUnpackedCount }} 件必需品未打包</span>
          <span class="note-sub ellipsis">{{ (trip.essentialUnpackedNames || []).slice(0, 2).join('、') }}</span>
        </template>
        <template v-else-if="trip.itemCount > 0">
          <span class="note-main text-success">必需品已全部打包</span>
          <span class="note-sub">{{ trip.overweight ? '先减重再出发' : '可以准备出发了' }}</span>
        </template>
        <template v-else>
          <span class="note-main muted">清单还是空的</span>
          <span class="note-sub">进入后生成一份清单</span>
        </template>
      </div>

      <div class="trip-actions">
        <button type="button" class="btn btn-sm btn-primary" @click="$emit(trip.status === 'COMPLETED' ? 'review' : 'open', trip)">
          {{ trip.status === 'COMPLETED' ? '查看复盘' : trip.status === 'PACKING' ? '继续打包' : '进入清单' }}
          <ArrowRight :size="15" />
        </button>
        <button type="button" class="btn btn-sm btn-ghost btn-icon" title="复制为新旅行" aria-label="复制为新旅行" @click="$emit('copy', trip)">
          <Copy :size="15" />
        </button>
        <button type="button" class="btn btn-sm btn-ghost btn-icon" title="编辑旅行" aria-label="编辑旅行" @click="$emit('edit', trip)">
          <Pencil :size="15" />
        </button>
        <button type="button" class="btn btn-sm btn-ghost btn-icon" title="删除旅行" aria-label="删除旅行" @click="$emit('remove', trip)">
          <Trash2 :size="15" />
        </button>
      </div>
    </div>
  </article>
</template>

<script setup>
import { computed } from 'vue'
import { MapPin, CloudSun, ArrowRight, Pencil, Trash2, Copy } from 'lucide-vue-next'
import {
  fmtWeight, fmtDateRange, statusLabel, parseDate, tripCountdown, clampPercent,
} from '../utils/format'

const props = defineProps({
  trip: { type: Object, required: true },
})

defineEmits(['open', 'edit', 'remove', 'review', 'copy'])

const date = computed(() => parseDate(props.trip.startDate) || new Date())
const month = computed(() => date.value.getMonth() + 1)
const day = computed(() => String(date.value.getDate()).padStart(2, '0'))
const weekday = computed(() => ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][date.value.getDay()])
const countdown = computed(() => tripCountdown(props.trip))
const weightPercent = computed(() => {
  const budget = Number(props.trip.budgetWeight || 0)
  if (!budget) return 0
  return clampPercent((Number(props.trip.totalWeight || 0) / budget) * 100)
})
</script>

<style scoped>
.trip-card {
  padding: 20px 22px 16px;
  transition: box-shadow 0.2s ease, border-color 0.2s ease, transform 0.2s ease;
}

.trip-card:hover {
  border-color: #d2ddd7;
  box-shadow: 0 8px 28px rgba(18, 44, 36, 0.07);
}

.trip-card.completed {
  background: #fcfdfc;
}

.trip-top {
  display: flex;
  align-items: flex-start;
  gap: 18px;
}

.date-block {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 62px;
  height: 68px;
  border-radius: 12px;
  background: var(--primary-softer);
  border: 1px solid #e0ebe5;
  flex-shrink: 0;
}

.date-block .month {
  font-size: 11.5px;
  color: var(--muted);
  line-height: 1.2;
}

.date-block .day {
  font-size: 24px;
  font-weight: 700;
  line-height: 1.15;
  color: var(--primary);
}

.date-block .weekday {
  font-size: 11px;
  color: var(--faint);
  line-height: 1.3;
}

.trip-info {
  flex: 1 1 auto;
  min-width: 0;
}

.title-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.title-line h3 {
  font-size: 16.5px;
  font-weight: 700;
  line-height: 1.4;
  color: var(--ink);
}

.status-tag {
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

.status-tag i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: currentColor;
}

.status-tag.planning {
  background: var(--blue-soft);
  color: var(--blue);
}

.status-tag.packing {
  background: var(--primary-soft);
  color: var(--primary);
}

.status-tag.completed {
  background: #eef1ef;
  color: var(--muted);
}

.meta-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 6px;
  font-size: 13px;
  color: var(--muted);
}

.meta-line i {
  font-style: normal;
  color: #c2ccc7;
}

.activity-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 10px;
  margin-top: 8px;
  font-size: 12.5px;
  color: var(--ink-2);
}

.activity-text {
  padding: 1px 6px;
  border-radius: 4px;
  background: #f0f3f1;
  color: var(--ink-2);
  font-size: 12px;
}

.weather-text {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--muted);
  font-size: 12px;
}

.trip-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 3px;
  flex-shrink: 0;
  padding-top: 2px;
}

.countdown {
  font-size: 14px;
  font-weight: 700;
  color: var(--ink);
}

.countdown.active {
  color: var(--primary);
}

.countdown.muted {
  color: var(--muted);
}

.countdown-sub {
  font-size: 12px;
  color: var(--faint);
  white-space: nowrap;
}

.trip-bottom {
  display: flex;
  align-items: center;
  gap: 24px;
  margin-top: 18px;
  padding-top: 15px;
  border-top: 1px solid #edf0ee;
}

.metric {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}

.progress-metric {
  width: 168px;
  flex-shrink: 0;
}

.weight-metric {
  width: 190px;
  flex-shrink: 0;
}

.note-metric {
  flex: 1 1 auto;
  gap: 2px;
  padding-left: 2px;
}

.metric-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
}

.metric-label {
  font-size: 12px;
  color: var(--faint);
  white-space: nowrap;
}

.metric-value {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink);
  white-space: nowrap;
}

.metric-value small {
  font-size: 12px;
  font-weight: 500;
  color: var(--muted);
}

.progress-thin {
  height: 5px;
  background: #eef1ef;
}

.note-main {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink-2);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.note-sub {
  font-size: 12px;
  color: var(--faint);
  max-width: 100%;
}

.trip-actions {
  display: flex;
  align-items: center;
  gap: 2px;
  flex-shrink: 0;
}

.trip-actions .btn-primary {
  margin-right: 4px;
}

.meta-pending {
  color: var(--amber);
  font-weight: 600;
}

@media (max-width: 860px) {
  .trip-bottom {
    flex-wrap: wrap;
    gap: 14px 20px;
  }

  .progress-metric,
  .weight-metric {
    flex: 1 1 150px;
    width: auto;
  }

  .note-metric {
    order: 3;
    flex-basis: 100%;
  }

  .trip-actions {
    margin-left: auto;
  }
}

@media (max-width: 560px) {
  .trip-card {
    padding: 16px 15px 13px;
  }

  .trip-top {
    flex-wrap: wrap;
    gap: 12px;
  }

  .date-block {
    width: 52px;
    height: 60px;
  }

  .date-block .day {
    font-size: 21px;
  }

  .trip-side {
    flex-direction: row;
    align-items: center;
    gap: 8px;
    padding-left: 64px;
    margin-top: -8px;
  }

  .trip-bottom {
    margin-top: 14px;
    padding-top: 13px;
  }

  .trip-actions {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
