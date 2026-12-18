<template>
  <div class="page templates-page">
    <div class="page-head">
      <div>
        <h1>模板与历史</h1>
        <p class="sub">把顺手的清单存成模板，把走过的旅行留下来复盘。下一次出发，会一次比一次更轻。</p>
      </div>
      <div class="page-head-actions">
        <router-link to="/trips" class="btn btn-secondary">
          <Map :size="16" />全部旅行
        </router-link>
      </div>
    </div>

    <div class="card tpl-tabs-card">
      <div class="tpl-tabs" role="tablist" aria-label="模板与历史切换">
        <button
          type="button"
          role="tab"
          class="tpl-tab"
          :class="{ active: tab === 'templates' }"
          :aria-selected="tab === 'templates'"
          @click="switchTab('templates')"
        >
          <Files :size="16" />模板库
          <span class="tab-count num">{{ tplLoading ? '…' : templates.length }}</span>
        </button>
        <button
          type="button"
          role="tab"
          class="tpl-tab"
          :class="{ active: tab === 'history' }"
          :aria-selected="tab === 'history'"
          @click="switchTab('history')"
        >
          <History :size="16" />历史行程
          <span class="tab-count num">{{ histLoading ? '…' : history.length }}</span>
        </button>
      </div>
      <p class="tabs-hint">
        {{ tab === 'templates' ? '保存过的清单模板可以反复套用；复制出来的清单仍然可以自由修改。' : '已结束的旅行会出现在这里，点击“查看复盘”可以标记未使用物品。' }}
      </p>
    </div>

    <!-- 模板库 -->
    <template v-if="tab === 'templates'">
      <div v-if="tplLoading" class="tpl-grid">
        <div v-for="n in 4" :key="n" class="skeleton" style="height: 212px; border-radius: 16px"></div>
      </div>

      <div v-else-if="tplError" class="card">
        <EmptyState title="模板加载失败" :description="tplError" action-text="重新加载" @action="loadTemplates" />
      </div>

      <div v-else-if="!templates.length" class="card">
        <EmptyState
          title="还没有模板"
          description="整理好一份清单后，在清单工作台点击“保存为模板”。下次创建旅行时就可以直接套用，也可以在这里一键套用到已有旅行。"
          action-text="去我的旅行"
          @action="$router.push('/trips')"
        />
      </div>

      <div v-else class="tpl-grid">
        <article v-for="tpl in templates" :key="tpl.id" class="card tpl-card">
          <div class="tpl-card-head">
            <span class="tpl-mark"><Files :size="19" /></span>
            <div class="tpl-heading">
              <div class="tpl-title-line">
                <h3>{{ tpl.name }}</h3>
                <span v-if="tpl.isPublic" class="tag tag-teal">公共</span>
                <span v-if="tpl.mine" class="tag">我的</span>
              </div>
              <p>{{ tpl.mine ? '我创建的模板' : `由 ${tpl.ownerName} 创建` }} · {{ fmtDateTime(tpl.createdAt) }} 保存</p>
            </div>
          </div>

          <div class="tpl-card-stats">
            <div class="tpl-stat">
              <span>物品数量</span>
              <strong class="num">{{ tpl.itemCount }} <small>项</small></strong>
            </div>
            <div class="tpl-stat">
              <span>清单总重</span>
              <strong class="num">{{ fmtWeight(tpl.totalWeight) }}</strong>
            </div>
          </div>

          <p class="tpl-preview">
            <template v-if="tpl.previewNames && tpl.previewNames.length">
              {{ tpl.previewNames.join('、') }}<template v-if="tpl.itemCount > 4"> 等 {{ tpl.itemCount }} 项</template>
            </template>
            <template v-else>模板里还没有物品</template>
          </p>

          <div class="tpl-card-actions">
            <button type="button" class="btn btn-sm btn-primary" @click="openApply(tpl)">
              <ArrowUpRight :size="15" />套用到旅行
            </button>
            <button type="button" class="btn btn-sm btn-secondary" @click="openDetail(tpl)">查看清单</button>
            <span class="action-spacer"></span>
            <button
              v-if="tpl.canEdit"
              type="button"
              class="row-btn"
              title="编辑模板"
              aria-label="编辑模板"
              @click="openEdit(tpl)"
            >
              <Pencil :size="15" />
            </button>
            <button
              v-if="tpl.canEdit"
              type="button"
              class="row-btn danger"
              title="删除模板"
              aria-label="删除模板"
              @click="removeTemplate(tpl)"
            >
              <Trash2 :size="15" />
            </button>
          </div>
        </article>
      </div>

      <p v-if="!tplLoading && !tplError && templates.length" class="foot-hint">
        提示：模板保存的是物品名称、分类、数量和单件重量快照；修改公共物品库不会改动已保存的模板。
      </p>
    </template>

    <!-- 历史行程 -->
    <template v-else>
      <div v-if="histLoading" class="history-list">
        <div v-for="n in 2" :key="n" class="skeleton" style="height: 112px; border-radius: 16px"></div>
      </div>

      <div v-else-if="histError" class="card">
        <EmptyState title="历史行程加载失败" :description="histError" action-text="重新加载" @action="loadHistory" />
      </div>

      <div v-else-if="!history.length" class="card">
        <EmptyState
          title="还没有已完成的旅行"
          description="旅行结束后，在清单工作台点击“结束旅行，去复盘”。完成后的行程会出现在这里，可以随时回来修改未使用标记。"
          action-text="去我的旅行"
          @action="$router.push('/trips')"
        />
      </div>

      <div v-else class="history-list">
        <article v-for="trip in history" :key="trip.id" class="card history-card">
          <div class="hist-date" aria-hidden="true">
            <strong class="num">{{ dayOf(trip.startDate) }}</strong>
            <span>{{ monthOf(trip.startDate) }}月</span>
          </div>
          <div class="hist-main">
            <div class="hist-title-line">
              <h3>{{ trip.title }}</h3>
              <span class="tag tag-teal tag-dot">已完成</span>
            </div>
            <p class="hist-meta">
              <MapPin :size="14" />{{ trip.destination }}
              <i>·</i>{{ fmtDateRange(trip.startDate, trip.endDate) }}
              <i>·</i>{{ trip.days }} 天
              <i>·</i>{{ trip.transport }}
            </p>
            <div class="hist-chips">
              <span v-for="act in trip.activities" :key="act">{{ act }}</span>
            </div>
          </div>

          <div class="hist-metrics">
            <div class="hist-metric">
              <span>打包情况</span>
              <strong class="num">{{ trip.packedCount }}/{{ trip.itemCount }} <small>项</small></strong>
            </div>
            <div class="hist-metric">
              <span>清单总重</span>
              <strong class="num">{{ fmtWeight(trip.totalWeight) }} <small>/ {{ fmtWeight(trip.budgetWeight) }}</small></strong>
            </div>
            <div class="hist-metric" :class="{ warn: trip.unusedCount > 0 }">
              <span>未使用物品</span>
              <strong class="num">{{ trip.unusedCount }} <small>项 · {{ fmtWeight(trip.unusedWeight) }}</small></strong>
            </div>
          </div>

          <div class="hist-actions">
            <router-link :to="`/trips/${trip.id}/review`" class="btn btn-sm btn-primary">查看复盘 <ArrowRight :size="15" /></router-link>
            <router-link :to="`/trips/${trip.id}`" class="btn btn-sm btn-secondary">打开清单</router-link>
            <button type="button" class="btn btn-sm btn-secondary" :disabled="copyingId === trip.id" @click="copyTrip(trip)">
              <Copy :size="14" />复制为新旅行
            </button>
          </div>
        </article>
      </div>
    </template>

    <!-- 模板明细 -->
    <BaseModal v-model="detailOpen" :title="detail ? detail.name : '模板清单'" :subtitle="detail ? `${detail.mine ? '我的模板' : `来自 ${detail.ownerName}`} · ${detail.isPublic ? '公共模板' : '私人模板'}` : '正在读取模板内容'" size="lg">
      <div v-if="detailLoading" class="detail-loading">
        <LoaderCircle :size="22" class="spin" /><span>正在读取模板明细…</span>
      </div>
      <EmptyState v-else-if="detailError" title="模板明细加载失败" :description="detailError" action-text="重新加载" @action="retryDetail" />
      <template v-else-if="detail">
        <div class="detail-summary">
          <div><span>物品数量</span><strong class="num">{{ detail.itemCount }} 项</strong></div>
          <div><span>清单总重</span><strong class="num">{{ fmtWeight(detail.totalWeight) }}</strong></div>
          <div><span>保存时间</span><strong>{{ fmtDateTime(detail.createdAt) }}</strong></div>
        </div>
        <div v-if="!(detail.items || []).length" class="detail-empty">这份模板里还没有物品。</div>
        <div v-else class="detail-groups">
          <div v-for="group in detailGroups" :key="group.category" class="detail-group">
            <div class="detail-group-head">
              <span><CategoryIcon :name="group.category" :size="15" />{{ group.category }}</span>
              <small>{{ group.items.length }} 项</small>
            </div>
            <div v-for="item in group.items" :key="item.id" class="detail-line">
              <span class="dl-name">{{ item.name }}</span>
              <span class="dl-qty num">× {{ item.quantity }}</span>
              <span class="dl-unit num">{{ fmtWeight(item.weight) }}/件</span>
              <span class="dl-sub num">{{ fmtWeight(Number(item.weight) * Number(item.quantity)) }}</span>
            </div>
          </div>
        </div>
      </template>
      <template #footer>
        <template v-if="detail && !detailLoading && !detailError">
          <span class="foot-note">套用后仍可在清单工作台自由增删改</span>
          <button type="button" class="btn btn-secondary" @click="detailOpen = false">关闭</button>
          <button type="button" class="btn btn-primary" @click="detailOpen = false; openApply(detail)">
            <ArrowUpRight :size="16" />套用到旅行
          </button>
        </template>
        <button v-else type="button" class="btn btn-secondary" @click="detailOpen = false">关闭</button>
      </template>
    </BaseModal>

    <!-- 编辑模板 -->
    <BaseModal v-model="editOpen" title="编辑模板" subtitle="修改模板名称或可见范围，不会改动已经复制出去的清单。" size="sm" :close-on-backdrop="!editSaving">
      <div v-if="editError" class="banner banner-danger" style="margin-bottom: 14px" role="alert">
        <CircleAlert :size="16" /><span>{{ editError }}</span>
      </div>
      <div class="field">
        <label for="edit-tpl-name">模板名称<span class="req">*</span></label>
        <input
          id="edit-tpl-name"
          v-model="editName"
          class="input"
          :class="{ invalid: editNameError }"
          type="text"
          maxlength="40"
          @input="editNameError = ''; editError = ''"
        />
        <span v-if="editNameError" class="error">{{ editNameError }}</span>
      </div>
      <label v-if="isAdmin" class="check-row edit-public">
        <input v-model="editPublic" type="checkbox" />
        <span>
          <strong>设为公共模板</strong>
          <small>所有用户都能看到并套用这份模板。</small>
        </span>
      </label>
      <p v-else class="edit-private-note">普通用户创建的模板仅自己可见，不能设为公共模板。</p>
      <template #footer>
        <button type="button" class="btn btn-secondary" :disabled="editSaving" @click="editOpen = false">取消</button>
        <button type="button" class="btn btn-primary" :disabled="editSaving" @click="saveEdit">
          <LoaderCircle v-if="editSaving" :size="17" class="spin" />
          {{ editSaving ? '保存中…' : '保存修改' }}
        </button>
      </template>
    </BaseModal>

    <ApplyTemplateToTripModal v-model="showApply" :template="applyTarget" />
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  Files, History, Map, MapPin, ArrowRight, ArrowUpRight, Pencil, Trash2, LoaderCircle, CircleAlert, Copy,
} from 'lucide-vue-next'
import EmptyState from '../components/EmptyState.vue'
import CategoryIcon from '../components/CategoryIcon.vue'
import BaseModal from '../components/BaseModal.vue'
import ApplyTemplateToTripModal from '../components/ApplyTemplateToTripModal.vue'
import { templatesApi, tripsApi } from '../api'
import { useAuth } from '../store/auth'
import { toast } from '../store/toast'
import { confirmDialog } from '../store/confirm'
import {
  fmtWeight, fmtDateRange, fmtDateTime, parseDate,
} from '../utils/format'

const route = useRoute()
const router = useRouter()
const { isAdmin } = useAuth()

const tab = ref(route.query.tab === 'history' ? 'history' : 'templates')

const templates = ref([])
const tplLoading = ref(true)
const tplError = ref('')
const history = ref([])
const histLoading = ref(true)
const histError = ref('')

const showApply = ref(false)
const applyTarget = ref(null)
const copyingId = ref(null)

const detailOpen = ref(false)
const detailLoading = ref(false)
const detailError = ref('')
const detail = ref(null)
const detailId = ref(null)

const editOpen = ref(false)
const editTarget = ref(null)
const editName = ref('')
const editNameError = ref('')
const editPublic = ref(false)
const editError = ref('')
const editSaving = ref(false)

const detailGroups = computed(() => {
  if (!detail.value) return []
  const groups = []
  const map = new Map()
  for (const item of detail.value.items || []) {
    if (!map.has(item.category)) {
      const group = { category: item.category, items: [] }
      map.set(item.category, group)
      groups.push(group)
    }
    map.get(item.category).items.push(item)
  }
  return groups
})

function monthOf(value) {
  const d = parseDate(value)
  return d ? d.getMonth() + 1 : ''
}

function dayOf(value) {
  const d = parseDate(value)
  return d ? String(d.getDate()).padStart(2, '0') : ''
}

function switchTab(value) {
  if (tab.value === value) return
  tab.value = value
  router.replace({ path: '/templates', query: { tab: value } })
}

async function loadTemplates() {
  tplLoading.value = true
  tplError.value = ''
  try {
    templates.value = await templatesApi.list()
    const openId = Number(route.query.open)
    if (openId) {
      const found = templates.value.find((t) => t.id === openId)
      if (found) openDetail(found)
      router.replace({ path: '/templates', query: { tab: tab.value } })
    }
  } catch (e) {
    tplError.value = e.message || '请稍后重试'
    templates.value = []
  } finally {
    tplLoading.value = false
  }
}

async function loadHistory() {
  histLoading.value = true
  histError.value = ''
  try {
    const data = await tripsApi.list({ status: 'COMPLETED', page: 1, pageSize: 20 })
    history.value = data.list || []
  } catch (e) {
    histError.value = e.message || '请稍后重试'
    history.value = []
  } finally {
    histLoading.value = false
  }
}

function openApply(tpl) {
  applyTarget.value = tpl
  showApply.value = true
}

async function fetchDetail(id) {
  detailLoading.value = true
  detailError.value = ''
  try {
    detail.value = await templatesApi.detail(id)
  } catch (e) {
    detailError.value = e.message || '请稍后重试'
    detail.value = null
  } finally {
    detailLoading.value = false
  }
}

function openDetail(tpl) {
  detailId.value = tpl.id
  detail.value = null
  detailOpen.value = true
  fetchDetail(tpl.id)
}

function retryDetail() {
  if (detailId.value) fetchDetail(detailId.value)
}

function openEdit(tpl) {
  editTarget.value = tpl
  editName.value = tpl.name
  editPublic.value = Boolean(tpl.isPublic)
  editNameError.value = ''
  editError.value = ''
  editOpen.value = true
}

async function saveEdit() {
  if (editSaving.value || !editTarget.value) return
  editError.value = ''
  editNameError.value = ''
  const name = editName.value.trim()
  if (!name) {
    editNameError.value = '请填写模板名称'
    return
  }
  if (name.length > 40) {
    editNameError.value = '模板名称不能超过 40 个字'
    return
  }
  editSaving.value = true
  try {
    const updated = await templatesApi.update(editTarget.value.id, {
      name,
      isPublic: isAdmin.value ? editPublic.value : undefined,
    })
    toast.success(`模板「${updated.name}」已更新`)
    editOpen.value = false
    await loadTemplates()
    if (detailOpen.value && detailId.value === updated.id) {
      await fetchDetail(updated.id)
    }
  } catch (e) {
    editError.value = e.message || '保存失败，请稍后重试'
  } finally {
    editSaving.value = false
  }
}

async function copyTrip(trip) {
  if (copyingId.value) return
  copyingId.value = trip.id
  try {
    const copied = await tripsApi.copy(trip.id)
    toast.success('已复制为新旅行，请补充出发和返程日期')
    router.push({ path: `/trips/${copied.id}/edit`, query: { copy: '1' } })
  } catch (e) {
    toast.error(e.message || '复制失败，请稍后重试')
  } finally {
    copyingId.value = null
  }
}

async function removeTemplate(tpl) {
  const publicNote = tpl.isPublic ? '这是一份公共模板，删除后其他用户也将无法再套用。' : '删除后无法恢复，已经复制到旅行里的清单不受影响。'
  const ok = await confirmDialog({
    title: `删除模板「${tpl.name}」？`,
    message: publicNote,
    confirmText: '删除模板',
    tone: 'danger',
  })
  if (!ok) return
  try {
    await templatesApi.remove(tpl.id)
    toast.success(`已删除模板「${tpl.name}」`)
    await loadTemplates()
  } catch (e) {
    toast.error(e.message || '删除失败，请稍后重试')
  }
}

onMounted(() => {
  loadTemplates()
  loadHistory()
})
</script>

<style scoped>
.tpl-tabs-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 4px 14px 4px 8px;
  margin-bottom: 18px;
  border-radius: 14px;
}

.tpl-tabs {
  display: flex;
  align-items: center;
  gap: 2px;
}

.tpl-tab {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 7px;
  height: 46px;
  padding: 0 14px;
  font-size: 14px;
  font-weight: 500;
  color: var(--muted);
  white-space: nowrap;
  transition: color 0.16s ease;
}

.tpl-tab:hover {
  color: var(--ink);
}

.tpl-tab.active {
  color: var(--primary);
  font-weight: 600;
}

.tpl-tab.active::after {
  content: '';
  position: absolute;
  left: 14px;
  right: 14px;
  bottom: 0;
  height: 2.5px;
  border-radius: 2px 2px 0 0;
  background: var(--primary);
}

.tab-count {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 20px;
  height: 19px;
  padding: 0 5px;
  border-radius: 5px;
  background: #eef2ef;
  color: var(--muted);
  font-size: 11px;
  font-weight: 600;
}

.tpl-tab.active .tab-count {
  background: var(--primary-soft);
  color: var(--primary);
}

.tabs-hint {
  font-size: 12.5px;
  color: var(--faint);
  line-height: 1.6;
  text-align: right;
}

/* ---------- Templates grid ---------- */
.tpl-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.tpl-card {
  display: flex;
  flex-direction: column;
  padding: 20px 20px 16px;
  transition: box-shadow 0.2s ease, border-color 0.2s ease;
}

.tpl-card:hover {
  border-color: #d0dcd6;
  box-shadow: 0 8px 26px rgba(18, 44, 36, 0.07);
}

.tpl-card-head {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}

.tpl-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  border-radius: 11px;
  background: var(--primary-soft);
  color: var(--primary);
  flex-shrink: 0;
}

.tpl-heading {
  min-width: 0;
  flex: 1 1 auto;
}

.tpl-title-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.tpl-title-line h3 {
  font-size: 16.5px;
  font-weight: 700;
  line-height: 1.4;
  color: var(--ink);
  word-break: break-word;
}

.tpl-heading p {
  margin-top: 3px;
  font-size: 12px;
  color: var(--faint);
  line-height: 1.55;
}

.tpl-card-stats {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 1px;
  margin-top: 16px;
  border: 1px solid var(--line);
  border-radius: 10px;
  background: var(--line);
  overflow: hidden;
}

.tpl-stat {
  display: flex;
  flex-direction: column;
  gap: 1px;
  padding: 10px 13px;
  background: var(--surface-soft);
}

.tpl-stat span {
  font-size: 11.5px;
  color: var(--faint);
}

.tpl-stat strong {
  font-size: 18px;
  font-weight: 700;
  color: var(--ink);
  line-height: 1.35;
}

.tpl-stat strong small {
  font-size: 12px;
  font-weight: 500;
  color: var(--muted);
}

.tpl-preview {
  margin-top: 12px;
  font-size: 13px;
  line-height: 1.7;
  color: var(--muted);
  min-height: 44px;
}

.tpl-card-actions {
  display: flex;
  align-items: center;
  gap: 7px;
  margin-top: 13px;
  padding-top: 13px;
  border-top: 1px solid #edf0ee;
}

.action-spacer {
  flex: 1 1 auto;
}

.row-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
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

.foot-hint {
  margin-top: 16px;
  padding: 0 4px;
  font-size: 12px;
  line-height: 1.7;
  color: var(--faint);
}

/* ---------- History ---------- */
.history-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.history-card {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 18px 20px;
}

.hist-date {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 56px;
  height: 62px;
  border-radius: 11px;
  background: var(--surface-soft);
  border: 1px solid var(--line);
  flex-shrink: 0;
  line-height: 1.15;
}

.hist-date strong {
  font-size: 21px;
  font-weight: 700;
  color: var(--primary);
}

.hist-date span {
  font-size: 11px;
  color: var(--faint);
}

.hist-main {
  flex: 1 1 200px;
  min-width: 0;
}

.hist-title-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 7px;
}

.hist-title-line h3 {
  font-size: 15.5px;
  font-weight: 700;
  color: var(--ink);
  line-height: 1.4;
}

.hist-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px;
  margin-top: 4px;
  font-size: 12.5px;
  color: var(--muted);
}

.hist-meta i {
  font-style: normal;
  color: #c2ccc7;
}

.hist-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 7px;
}

.hist-chips span {
  padding: 1px 7px;
  border-radius: 4px;
  background: #f0f3f1;
  color: var(--ink-2);
  font-size: 11.5px;
}

.hist-metrics {
  display: flex;
  align-items: center;
  gap: 22px;
  flex-shrink: 0;
}

.hist-metric {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.hist-metric span {
  font-size: 11.5px;
  color: var(--faint);
  white-space: nowrap;
}

.hist-metric strong {
  font-size: 14.5px;
  font-weight: 700;
  color: var(--ink);
  white-space: nowrap;
}

.hist-metric strong small {
  font-size: 12px;
  font-weight: 500;
  color: var(--muted);
}

.hist-metric.warn strong {
  color: var(--amber);
}

.hist-metric.warn strong small {
  color: var(--amber);
}

.hist-actions {
  display: flex;
  flex-direction: column;
  gap: 6px;
  flex-shrink: 0;
}

/* ---------- Detail modal ---------- */
.detail-loading {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 9px;
  min-height: 220px;
  color: var(--muted);
  font-size: 13px;
}

.detail-summary {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 1px;
  border: 1px solid var(--line);
  border-radius: 11px;
  background: var(--line);
  overflow: hidden;
}

.detail-summary > div {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 10px 13px;
  background: var(--surface-soft);
}

.detail-summary span {
  font-size: 11.5px;
  color: var(--faint);
}

.detail-summary strong {
  font-size: 14px;
  font-weight: 600;
  color: var(--ink);
}

.detail-groups {
  margin-top: 14px;
  max-height: 390px;
  overflow-y: auto;
  border: 1px solid var(--line);
  border-radius: 11px;
}

.detail-group-head {
  position: sticky;
  top: 0;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 7px 13px;
  background: #f5f8f6;
  border-bottom: 1px solid var(--line);
}

.detail-group-head span {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ink-2);
}

.detail-group-head svg {
  color: var(--primary);
}

.detail-group-head small {
  font-size: 11.5px;
  color: var(--faint);
}

.detail-line {
  display: flex;
  align-items: baseline;
  gap: 10px;
  padding: 9px 13px;
  border-bottom: 1px solid #f0f3f1;
  font-size: 13px;
}

.detail-line:last-child {
  border-bottom: 0;
}

.dl-name {
  flex: 1 1 auto;
  min-width: 0;
  font-weight: 600;
  color: var(--ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dl-qty {
  width: 42px;
  text-align: right;
  color: var(--ink-2);
  font-weight: 600;
  flex-shrink: 0;
}

.dl-unit {
  width: 72px;
  text-align: right;
  color: var(--faint);
  font-size: 12px;
  flex-shrink: 0;
}

.dl-sub {
  width: 66px;
  text-align: right;
  color: var(--muted);
  font-size: 12.5px;
  font-weight: 600;
  flex-shrink: 0;
}

.detail-empty {
  padding: 30px;
  text-align: center;
  color: var(--muted);
  font-size: 13px;
}

.edit-public {
  margin-top: 14px;
}

.edit-public strong {
  display: block;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink);
}

.edit-public small {
  display: block;
  margin-top: 2px;
  font-size: 12px;
  color: var(--faint);
  line-height: 1.55;
}

.edit-private-note {
  margin-top: 14px;
  font-size: 12.5px;
  color: var(--faint);
  line-height: 1.65;
}

@media (max-width: 1120px) {
  .history-card {
    flex-wrap: wrap;
  }

  .hist-metrics {
    order: 4;
    flex-basis: 100%;
    padding-top: 12px;
    border-top: 1px solid #edf0ee;
    gap: 30px;
  }

  .hist-actions {
    margin-left: auto;
    flex-direction: row;
  }
}

@media (max-width: 900px) {
  .tpl-grid {
    grid-template-columns: 1fr;
  }

  .tpl-tabs-card {
    flex-direction: column;
    align-items: stretch;
    gap: 2px;
    padding-bottom: 10px;
  }

  .tabs-hint {
    text-align: left;
    padding: 0 8px 2px;
  }
}

@media (max-width: 600px) {
  .history-card {
    gap: 12px;
    padding: 15px 14px;
  }

  .hist-main {
    flex-basis: calc(100% - 70px);
  }

  .hist-actions {
    margin-left: 0;
    flex-basis: 100%;
  }

  .hist-actions .btn {
    flex: 1 1 0;
  }

  .hist-metrics {
    gap: 16px;
    justify-content: space-between;
  }

  .hist-metric strong {
    font-size: 13px;
  }

  .detail-summary {
    grid-template-columns: 1fr;
  }

  .tpl-tab {
    padding: 0 10px;
    font-size: 13.5px;
  }

  .tpl-tab.active::after {
    left: 10px;
    right: 10px;
  }
}
</style>
