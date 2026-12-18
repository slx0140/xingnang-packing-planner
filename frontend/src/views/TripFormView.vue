<template>
  <div class="page page-narrow trip-form-page">
    <div class="form-top">
      <button type="button" class="back-link" @click="goBack">
        <ArrowLeft :size="17" />返回
      </button>
    </div>

    <div class="page-head">
      <div>
        <h1>{{ isEdit ? '编辑旅行' : '新建旅行' }}</h1>
        <p class="sub">
          {{ isCopyFlow
            ? '复制出的行程与清单已带入，请补充新的出发和返程日期后保存。'
            : isEdit ? '调整目的地、日期、活动或重量预算，已有清单不会丢失。' : '先定下去哪、去几天、做什么，清单和重量会跟着算出来。' }}
        </p>
      </div>
    </div>

    <div v-if="loadingTrip" class="form-layout">
      <div class="card" style="padding: 24px">
        <div class="skeleton skeleton-text" style="width: 28%; height: 18px"></div>
        <div class="skeleton" style="height: 42px; margin-top: 22px"></div>
        <div class="skeleton" style="height: 42px; margin-top: 18px"></div>
        <div class="skeleton" style="height: 42px; margin-top: 18px"></div>
      </div>
      <div class="skeleton" style="height: 300px; border-radius: 16px"></div>
    </div>

    <div v-else-if="loadError" class="card">
      <EmptyState title="旅行信息加载失败" :description="loadError" action-text="重新加载" @action="init">
        <button type="button" class="btn btn-secondary" @click="goBack">返回</button>
      </EmptyState>
    </div>

    <form v-else class="form-layout" novalidate @submit.prevent="submit('save')">
      <div class="form-main">
        <div v-if="submitError" class="banner banner-danger form-banner" role="alert">
          <CircleAlert :size="17" />
          <span>{{ submitError }}</span>
        </div>

        <div v-if="isCopyFlow" class="banner banner-teal form-banner copy-hint" role="status">
          <Copy :size="17" />
          <span>这是复制出的新旅行：目的地、活动、预算和清单都已保留（物品均为未打包）。请确认新的出发和返程日期后保存。</span>
        </div>

        <section class="card form-section">
          <div class="section-heading">
            <span class="step-no num">01</span>
            <div>
              <h2>行程信息</h2>
              <p>给这段旅行起个名字，确认要去的地方和日期。</p>
            </div>
          </div>

          <div class="form-grid">
            <div class="field span-2">
              <label for="trip-title">旅行名称<span class="req">*</span></label>
              <input
                id="trip-title"
                ref="titleInput"
                v-model="form.title"
                class="input"
                :class="{ invalid: errors.title }"
                type="text"
                maxlength="40"
                placeholder="例如：三亚看海 5 日"
                @input="errors.title = ''"
              />
              <span v-if="errors.title" class="error">{{ errors.title }}</span>
            </div>

            <div class="field">
              <label for="trip-destination">目的地<span class="req">*</span></label>
              <div class="input-group">
                <MapPin :size="17" class="prefix-icon" />
                <input
                  id="trip-destination"
                  v-model="form.destination"
                  class="input"
                  :class="{ invalid: errors.destination }"
                  type="text"
                  maxlength="30"
                  placeholder="城市或景区名称，例如：三亚"
                  @input="errors.destination = ''"
                />
              </div>
              <span v-if="errors.destination" class="error">{{ errors.destination }}</span>
              <span v-else class="hint">填写城市名时，生成清单可尝试获取当地天气预报。</span>
            </div>

            <div class="field">
              <label for="trip-destination-type">目的地类型（可选）</label>
              <select id="trip-destination-type" v-model="form.destinationType" class="select">
                <option value="">未标注（不参与目的地类型匹配）</option>
                <option value="海滨">海滨</option>
                <option value="城市">城市</option>
                <option value="山地">山地</option>
                <option value="雪原">雪原</option>
              </select>
              <span class="hint">用于高风险遗漏规则匹配，例如海滨目的地会提醒携带防水袋；不选不影响其他功能。</span>
            </div>

            <div class="field">
              <label>交通方式<span class="req">*</span></label>
              <div class="choice-group">
                <button
                  v-for="item in TRANSPORT_OPTIONS"
                  :key="item"
                  type="button"
                  class="choice"
                  :class="{ active: form.transport === item }"
                  @click="form.transport = item; errors.transport = ''"
                >
                  <component :is="transportIcon(item)" :size="15" />
                  {{ item }}
                </button>
              </div>
              <span v-if="errors.transport" class="error">{{ errors.transport }}</span>
            </div>

            <div class="field">
              <label for="trip-start">出发日期<span class="req">*</span></label>
              <input
                id="trip-start"
                v-model="form.startDate"
                class="input"
                :class="{ invalid: errors.startDate || errors.dateRange }"
                type="date"
                @change="onStartChange"
                @input="errors.startDate = ''; errors.dateRange = ''"
              />
              <span v-if="errors.startDate" class="error">{{ errors.startDate }}</span>
            </div>

            <div class="field">
              <label for="trip-end">返程日期<span class="req">*</span></label>
              <input
                id="trip-end"
                v-model="form.endDate"
                class="input"
                :class="{ invalid: errors.endDate || errors.dateRange }"
                type="date"
                :min="form.startDate || undefined"
                @input="errors.endDate = ''; errors.dateRange = ''"
              />
              <span v-if="errors.endDate" class="error">{{ errors.endDate }}</span>
              <span v-else class="hint">
                {{ durationDays ? `共 ${durationDays} 天，清单里的换洗衣物会按天数计算。` : '返程当天也计入行程天数。' }}
              </span>
            </div>

            <div v-if="errors.dateRange" class="field span-2">
              <span class="error">{{ errors.dateRange }}</span>
            </div>
          </div>
        </section>

        <section class="card form-section">
          <div class="section-heading">
            <span class="step-no num">02</span>
            <div>
              <h2>活动与重量预算</h2>
              <p>不同活动会带出不同的物品，例如游泳会加上泳衣、拖鞋和防晒。</p>
            </div>
          </div>

          <div class="field">
            <label>行程活动<span class="req">*</span><span class="label-note">可多选</span></label>
            <div class="choice-group">
              <button
                v-for="act in ACTIVITY_OPTIONS"
                :key="act"
                type="button"
                class="choice"
                :class="{ active: form.activities.includes(act) }"
                @click="toggleActivity(act)"
              >
                <Check v-if="form.activities.includes(act)" :size="15" />
                {{ act }}
              </button>
            </div>
            <div v-if="form.activities.includes('其他')" class="other-activity">
              <input
                v-model="form.otherActivity"
                class="input"
                :class="{ invalid: errors.activities }"
                type="text"
                maxlength="12"
                placeholder="请写明其他活动，例如：摄影、看展"
                @input="errors.activities = ''"
              />
            </div>
            <span v-if="errors.activities" class="error">{{ errors.activities }}</span>
            <span v-else class="hint">活动标签用于匹配公共物品库；公共物品库里没有匹配项的，可以进入清单后手动添加。</span>
          </div>

          <div class="field budget-field">
            <label for="trip-budget">行李重量预算<span class="req">*</span></label>
            <div class="budget-row">
              <div class="input-suffix budget-input">
                <input
                  id="trip-budget"
                  v-model.number="form.budgetWeight"
                  class="input"
                  :class="{ invalid: errors.budgetWeight }"
                  type="number"
                  min="0.5"
                  max="50"
                  step="0.1"
                  inputmode="decimal"
                  placeholder="8"
                  @input="errors.budgetWeight = ''"
                />
                <span class="suffix">kg</span>
              </div>
              <div class="budget-presets">
                <button
                  v-for="preset in budgetPresets"
                  :key="preset"
                  type="button"
                  class="preset-btn"
                  :class="{ active: Number(form.budgetWeight) === preset }"
                  @click="form.budgetWeight = preset; errors.budgetWeight = ''"
                >
                  {{ preset }}kg
                </button>
              </div>
            </div>
            <span v-if="errors.budgetWeight" class="error">{{ errors.budgetWeight }}</span>
            <span v-else class="hint">超重提醒会把清单里每件物品的单重 × 数量相加，再和这个预算比较；是否超重以装好后实际称重为准。</span>
          </div>
        </section>

        <div class="form-actions">
          <button type="button" class="btn btn-ghost" :disabled="submitting" @click="goBack">取消</button>
          <div class="form-actions-right">
            <template v-if="isEdit">
              <button type="button" class="btn btn-primary" :disabled="submitting" @click="submit('save')">
                <LoaderCircle v-if="submitting" :size="17" class="spin" />
                <Save v-else :size="17" />
                {{ submitting ? '保存中…' : '保存修改' }}
              </button>
            </template>
            <template v-else>
              <button type="button" class="btn btn-secondary" :disabled="submitting" @click="submit('save')">
                <LoaderCircle v-if="submitting && intent === 'save'" :size="17" class="spin" />
                {{ submitting && intent === 'save' ? '保存中…' : '仅保存' }}
              </button>
              <button type="button" class="btn btn-primary" :disabled="submitting" @click="submit('generate')">
                <LoaderCircle v-if="submitting && intent === 'generate'" :size="17" class="spin" />
                <Sparkles v-else-if="!selectedTemplateId" :size="17" />
                <Files v-else :size="17" />
                {{ primaryLabel }}
              </button>
            </template>
          </div>
        </div>
      </div>

      <aside class="form-aside">
        <div class="card summary-card">
          <h3 class="aside-title">行程概览</h3>
          <div class="summary-days">
            <strong class="num">{{ durationDays || '—' }}</strong>
            <span>天</span>
          </div>
          <p class="summary-range">
            {{ form.startDate && form.endDate && durationDays ? `${fmtDateFull(form.startDate)} – ${fmtDateFull(form.endDate)}` : '选择出发与返程日期' }}
          </p>

          <div class="summary-list">
            <div class="summary-row">
              <span>目的地</span>
              <strong>{{ form.destination.trim() || '待填写' }}</strong>
            </div>
            <div class="summary-row">
              <span>交通方式</span>
              <strong>{{ form.transport || '待选择' }}</strong>
            </div>
            <div class="summary-row">
              <span>季节</span>
              <strong>{{ seasonText }}</strong>
            </div>
            <div class="summary-row">
              <span>活动</span>
              <strong>{{ selectedActivityText }}</strong>
            </div>
            <div class="summary-row">
              <span>重量预算</span>
              <strong class="num">{{ budgetValid ? fmtWeight(form.budgetWeight) : '待填写' }}</strong>
            </div>
          </div>

          <div v-if="!isEdit" class="template-pick">
            <label for="trip-template" class="field-label">先套用一份模板<span class="optional">可选</span></label>
            <select id="trip-template" v-model="selectedTemplateId" class="select" :disabled="templatesLoading">
              <option value="">{{ templatesLoading ? '正在加载模板…' : '不套用模板' }}</option>
              <option v-for="tpl in templates" :key="tpl.id" :value="String(tpl.id)">
                {{ tpl.name }}（{{ tpl.itemCount }} 项 · {{ fmtWeight(tpl.totalWeight) }}{{ tpl.mine ? '' : ' · 公共' }}）
              </option>
            </select>
            <p class="hint">
              {{ selectedTemplateId
                ? '创建后会复制模板里的物品，复制出的清单仍可继续增删改。'
                : '不套用模板时，保存后可立即按规则生成清单预览。' }}
            </p>
          </div>

          <div class="summary-flow">
            <p class="flow-title">{{ isEdit ? '保存后' : '保存后会发生什么' }}</p>
            <ol>
              <template v-if="isEdit">
                <li>日期、活动或目的地变化后，下次生成会重新获取天气。</li>
                <li>已有清单项、打包状态和复盘标记保持不变。</li>
              </template>
              <template v-else-if="selectedTemplateId">
                <li>旅行以“规划中”状态保存。</li>
                <li>所选模板会复制成这份旅行的清单，重复物品自动合并数量。</li>
                <li>进入清单工作台后可以继续增删、勾选打包和查看重量。</li>
              </template>
              <template v-else>
                <li>旅行以“规划中”状态保存。</li>
                <li>系统按天数、季节和活动生成清单预览，<strong>确认后才会写入</strong>。</li>
                <li>重量预算只用于清单内的超重提醒，不替代实际称重。</li>
              </template>
            </ol>
          </div>
        </div>
      </aside>
    </form>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft, MapPin, Check, Save, Sparkles, Files, LoaderCircle, CircleAlert,
  Plane, TrainFront, Car, Bus, Copy,
} from 'lucide-vue-next'
import EmptyState from '../components/EmptyState.vue'
import { tripsApi, templatesApi } from '../api'
import { toast } from '../store/toast'
import {
  ACTIVITY_OPTIONS, TRANSPORT_OPTIONS, parseDate, toDateString, addDays,
  fmtDateFull, fmtWeight, tripDuration,
} from '../utils/format'

const route = useRoute()
const router = useRouter()

const isEdit = computed(() => route.name === 'trip-edit')
const isCopyFlow = computed(() => isEdit.value && route.query.copy === '1')
const tripId = computed(() => route.params.id)
const budgetPresets = [6, 8, 10, 12, 15]

const form = reactive({
  title: '',
  destination: '',
  startDate: '',
  endDate: '',
  transport: '高铁',
  activities: [],
  otherActivity: '',
  destinationType: '',
  budgetWeight: 8,
})
const errors = reactive({
  title: '', destination: '', startDate: '', endDate: '', dateRange: '',
  transport: '', activities: '', budgetWeight: '',
})

const titleInput = ref(null)
const loadingTrip = ref(false)
const loadError = ref('')
const submitting = ref(false)
const submittingIntent = ref('')
const submitError = ref('')
const intent = computed(() => submittingIntent.value)

const templates = ref([])
const templatesLoading = ref(false)
const selectedTemplateId = ref('')

const durationDays = computed(() => {
  const start = parseDate(form.startDate)
  const end = parseDate(form.endDate)
  if (!start || !end || end < start) return 0
  return tripDuration(form.startDate, form.endDate)
})

const budgetValid = computed(() => {
  const n = Number(form.budgetWeight)
  return form.budgetWeight !== '' && Number.isFinite(n) && n >= 0.5 && n <= 50
})

const seasonText = computed(() => {
  const start = parseDate(form.startDate)
  const end = parseDate(form.endDate)
  if (!start || !end || end < start) return '待定'
  const set = []
  const cursor = new Date(start.getFullYear(), start.getMonth(), 1)
  const last = new Date(end.getFullYear(), end.getMonth(), 1)
  let guard = 0
  while (cursor <= last && guard < 24) {
    const m = cursor.getMonth() + 1
    const s = m >= 3 && m <= 5 ? '春' : m >= 6 && m <= 8 ? '夏' : m >= 9 && m <= 11 ? '秋' : '冬'
    if (!set.includes(s)) set.push(s)
    cursor.setMonth(cursor.getMonth() + 1)
    guard++
  }
  return set.join('、') || '待定'
})

const selectedActivityText = computed(() => {
  const list = [...form.activities]
  const idx = list.indexOf('其他')
  if (idx > -1) {
    const custom = form.otherActivity.trim()
    if (custom) list[idx] = `其他：${custom}`
  }
  return list.length ? list.join('、') : '待选择'
})

const primaryLabel = computed(() => {
  if (submitting.value && submittingIntent.value === 'generate') {
    return selectedTemplateId.value ? '正在创建并套用…' : '正在创建并生成…'
  }
  return selectedTemplateId.value ? '保存并套用模板' : '保存并生成清单'
})

function transportIcon(item) {
  if (item === '飞机') return Plane
  if (item === '高铁') return TrainFront
  if (item === '自驾') return Car
  return Bus
}

function toggleActivity(act) {
  const index = form.activities.indexOf(act)
  if (index > -1) {
    form.activities.splice(index, 1)
    if (act === '其他') form.otherActivity = ''
  } else {
    form.activities.push(act)
  }
  errors.activities = ''
}

function onStartChange() {
  errors.startDate = ''
  errors.dateRange = ''
  const start = parseDate(form.startDate)
  const end = parseDate(form.endDate)
  if (start && (!end || end < start)) {
    form.endDate = toDateString(addDays(start, 3))
  }
}

function validate() {
  Object.keys(errors).forEach((key) => { errors[key] = '' })
  const title = form.title.trim()
  const destination = form.destination.trim()
  if (!title) errors.title = '请填写旅行名称'
  else if (title.length > 40) errors.title = '旅行名称不能超过 40 个字'
  if (!destination) errors.destination = '请填写目的地'
  else if (destination.length > 30) errors.destination = '目的地不能超过 30 个字'

  const start = parseDate(form.startDate)
  const end = parseDate(form.endDate)
  if (!form.startDate) errors.startDate = '请选择出发日期'
  if (!form.endDate) errors.endDate = '请选择返程日期'
  if (start && end) {
    if (end < start) errors.dateRange = '返程日期不能早于出发日期'
    else if (tripDuration(form.startDate, form.endDate) > 30) errors.dateRange = '单次旅行最长支持 30 天'
  }
  if (!form.transport) errors.transport = '请选择交通方式'

  if (!form.activities.length) {
    errors.activities = '请至少选择一项行程活动'
  } else if (form.activities.includes('其他') && !form.otherActivity.trim()) {
    errors.activities = '选择“其他”时，请写明具体活动内容'
  } else if (form.otherActivity.trim().length > 12) {
    errors.activities = '其他活动说明不能超过 12 个字'
  }

  if (form.budgetWeight === '' || form.budgetWeight === null || !Number.isFinite(Number(form.budgetWeight))) {
    errors.budgetWeight = '请填写行李重量预算'
  } else if (Number(form.budgetWeight) < 0.5 || Number(form.budgetWeight) > 50) {
    errors.budgetWeight = '重量预算需在 0.5kg 到 50kg 之间'
  }

  const firstError = Object.values(errors).find(Boolean)
  if (firstError) {
    nextTick(() => {
      const el = document.querySelector('.trip-form-page .invalid')
      if (el && el.focus) el.focus()
    })
    return false
  }
  return true
}

function buildPayload() {
  const acts = form.activities.filter((a) => a !== '其他')
  if (form.activities.includes('其他')) {
    acts.push(`其他：${form.otherActivity.trim()}`)
  }
  return {
    title: form.title.trim(),
    destination: form.destination.trim(),
    startDate: form.startDate,
    endDate: form.endDate,
    transport: form.transport,
    activities: acts,
    destinationType: form.destinationType || '',
    budgetWeight: Number(form.budgetWeight),
  }
}

async function submit(mode) {
  if (submitting.value) return
  submitError.value = ''
  if (!validate()) return
  submitting.value = true
  submittingIntent.value = mode
  try {
    const payload = buildPayload()
    if (isEdit.value) {
      await tripsApi.update(tripId.value, payload)
      toast.success(isCopyFlow.value ? '副本日期已确认，清单已保留' : '旅行信息已更新')
      router.push(`/trips/${tripId.value}`)
      return
    }
    const created = await tripsApi.create(payload)
    if (mode === 'generate') {
      if (selectedTemplateId.value) {
        try {
          const result = await tripsApi.applyTemplate(created.id, Number(selectedTemplateId.value))
          toast.success(`旅行已创建，并套用模板加入 ${result.createdCount} 项${result.mergedCount ? `、合并 ${result.mergedCount} 项` : ''}`)
          router.push(`/trips/${created.id}`)
        } catch (e) {
          toast.error(`旅行已创建，但模板套用失败：${e.message}`)
          router.push(`/trips/${created.id}`)
        }
      } else {
        toast.success('旅行已创建，正在生成清单预览')
        router.push(`/trips/${created.id}/preview`)
      }
    } else {
      toast.success('旅行已保存')
      router.push(`/trips/${created.id}`)
    }
  } catch (e) {
    submitError.value = e.message || '保存失败，请稍后重试'
    toast.error(submitError.value)
    window.scrollTo({ top: 0, behavior: 'smooth' })
  } finally {
    submitting.value = false
    submittingIntent.value = ''
  }
}

function goBack() {
  if (isEdit.value && tripId.value) {
    router.push(`/trips/${tripId.value}`)
  } else {
    router.push('/trips')
  }
}

async function loadTemplates() {
  templatesLoading.value = true
  try {
    templates.value = await templatesApi.list()
  } catch (e) {
    templates.value = []
  } finally {
    templatesLoading.value = false
  }
}

async function init() {
  if (!isEdit.value) {
    const start = addDays(new Date(), 7)
    form.startDate = toDateString(start)
    form.endDate = toDateString(addDays(start, 3))
    loadTemplates()
    return
  }
  loadingTrip.value = true
  loadError.value = ''
  try {
    const trip = await tripsApi.get(tripId.value)
    form.title = trip.title || ''
    form.destination = trip.destination || ''
    form.startDate = trip.startDate || ''
    form.endDate = trip.endDate || ''
    form.transport = trip.transport || '高铁'
    form.destinationType = trip.destinationType || ''
    form.budgetWeight = Number(trip.budgetWeight || 8)
    const custom = (trip.activities || []).find((a) => a.startsWith('其他：'))
    if (custom) {
      form.activities = ['其他', ...(trip.activities || []).filter((a) => a !== custom)]
      form.otherActivity = custom.slice(3)
    } else {
      form.activities = [...(trip.activities || [])]
    }
  } catch (e) {
    loadError.value = e.message || '请稍后重试'
  } finally {
    loadingTrip.value = false
  }
}

onMounted(init)
</script>

<style scoped>
.form-top {
  margin-bottom: 12px;
}

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 0;
  font-size: 13.5px;
  font-weight: 500;
  color: var(--muted);
  transition: color 0.15s ease;
}

.back-link:hover {
  color: var(--primary);
}

.form-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 312px;
  gap: 22px;
  align-items: start;
}

.form-main {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

.form-banner {
  margin-bottom: 0;
}

.form-section {
  padding: 24px 26px 26px;
}

.section-heading {
  display: flex;
  align-items: flex-start;
  gap: 13px;
  margin-bottom: 22px;
}

.step-no {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: var(--primary-soft);
  color: var(--primary);
  font-size: 12.5px;
  font-weight: 700;
  flex-shrink: 0;
  margin-top: 1px;
}

.section-heading h2 {
  font-size: 17px;
  font-weight: 700;
  line-height: 1.4;
}

.section-heading p {
  margin-top: 3px;
  font-size: 13px;
  color: var(--muted);
  line-height: 1.6;
}

.label-note {
  margin-left: 7px;
  font-size: 12px;
  font-weight: 400;
  color: var(--faint);
}

.other-activity {
  margin-top: 10px;
  max-width: 360px;
}

.budget-field {
  margin-top: 24px;
}

.budget-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
}

.budget-input {
  width: 142px;
  flex-shrink: 0;
}

.budget-presets {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.preset-btn {
  height: 34px;
  padding: 0 11px;
  border-radius: 8px;
  border: 1px solid var(--line);
  background: var(--surface-soft);
  color: var(--ink-2);
  font-size: 12.5px;
  font-weight: 500;
  transition: all 0.15s ease;
}

.preset-btn:hover {
  border-color: #b9c9c2;
}

.preset-btn.active {
  border-color: var(--primary);
  background: var(--primary-soft);
  color: var(--primary);
  font-weight: 600;
}

.form-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 4px 2px 0;
}

.form-actions-right {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 10px;
}

/* ---------- Aside ---------- */
.form-aside {
  position: sticky;
  top: 80px;
}

.summary-card {
  padding: 22px 22px 20px;
}

.aside-title {
  font-size: 15px;
  font-weight: 700;
}

.summary-days {
  display: flex;
  align-items: baseline;
  gap: 5px;
  margin-top: 14px;
  color: var(--primary);
}

.summary-days strong {
  font-size: 42px;
  font-weight: 700;
  line-height: 1;
  letter-spacing: -0.02em;
}

.summary-days span {
  font-size: 14px;
  font-weight: 600;
  color: var(--muted);
}

.summary-range {
  margin-top: 7px;
  font-size: 12.5px;
  color: var(--muted);
  line-height: 1.6;
}

.summary-list {
  margin-top: 16px;
  padding-top: 6px;
  border-top: 1px solid var(--line);
}

.summary-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
  padding: 9px 0;
  font-size: 13px;
  border-bottom: 1px solid #f0f3f1;
}

.summary-row:last-child {
  border-bottom: 0;
}

.summary-row span {
  color: var(--faint);
  flex-shrink: 0;
}

.summary-row strong {
  font-weight: 600;
  color: var(--ink);
  text-align: right;
  line-height: 1.55;
  word-break: break-word;
}

.template-pick {
  margin-top: 10px;
  padding-top: 16px;
  border-top: 1px solid var(--line);
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.optional {
  margin-left: 6px;
  font-size: 11.5px;
  font-weight: 400;
  color: var(--faint);
}

.template-pick .select {
  height: 38px;
  font-size: 13px;
}

.summary-flow {
  margin-top: 16px;
  padding: 13px 14px 12px;
  border-radius: 11px;
  background: var(--primary-softer);
}

.flow-title {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--primary-deep);
  margin-bottom: 5px;
}

.summary-flow ol {
  list-style: decimal;
  padding-left: 16px;
  color: var(--muted);
  font-size: 12.5px;
  line-height: 1.75;
}

.summary-flow li + li {
  margin-top: 3px;
}

.summary-flow strong {
  color: var(--ink-2);
  font-weight: 600;
}

@media (max-width: 1000px) {
  .form-layout {
    grid-template-columns: 1fr;
  }

  .form-aside {
    position: static;
    order: -1;
  }

  .summary-card {
    display: grid;
    grid-template-columns: 1fr 1fr;
    column-gap: 28px;
  }

  .aside-title,
  .summary-days,
  .summary-range {
    grid-column: 1;
  }

  .summary-list {
    grid-column: 2;
    grid-row: 1 / span 4;
    margin-top: 0;
    padding-top: 0;
    border-top: 0;
  }

  .template-pick,
  .summary-flow {
    grid-column: 1 / -1;
  }
}

@media (max-width: 680px) {
  .form-section {
    padding: 18px 16px 20px;
  }

  .summary-card {
    display: block;
    padding: 18px 16px;
  }

  .summary-list {
    margin-top: 16px;
    padding-top: 6px;
    border-top: 1px solid var(--line);
  }

  .form-actions {
    flex-direction: column-reverse;
    align-items: stretch;
  }

  .form-actions > .btn {
    width: 100%;
  }

  .form-actions-right {
    flex-direction: column-reverse;
    align-items: stretch;
  }

  .form-actions-right .btn {
    width: 100%;
  }
}
</style>
