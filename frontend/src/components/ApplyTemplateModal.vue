<template>
  <BaseModal
    :model-value="modelValue"
    title="套用模板"
    subtitle="从我的模板或公共模板里选一份，复制到当前清单；复制后仍可自由增删改。"
    size="xl"
    :close-on-backdrop="!applying"
    @update:model-value="close"
  >
    <div v-if="listError" class="banner banner-danger" style="margin-bottom: 12px" role="alert">
      <CircleAlert :size="16" /><span>{{ listError }}</span>
      <button type="button" class="link-btn" style="margin-left: auto" @click="loadList">重试</button>
    </div>
    <div v-if="applyError" class="banner banner-danger" style="margin-bottom: 12px" role="alert">
      <CircleAlert :size="16" /><span>{{ applyError }}</span>
    </div>

    <div v-if="listLoading" class="tpl-pick-loading">
      <div class="skeleton" style="height: 58px; border-radius: 10px"></div>
      <div class="skeleton" style="height: 58px; border-radius: 10px"></div>
      <div class="skeleton" style="height: 58px; border-radius: 10px"></div>
    </div>

    <div v-else-if="!templates.length" class="tpl-pick-empty">
      <EmptyState
        title="还没有可用的模板"
        description="先在清单工作台把一份整理好的清单“保存为模板”，下次创建旅行时就能直接套用。"
      />
    </div>

    <div v-else class="tpl-pick-layout">
      <div class="tpl-pick-list">
        <button
          v-for="tpl in templates"
          :key="tpl.id"
          type="button"
          class="tpl-option"
          :class="{ active: selectedId === tpl.id }"
          @click="selectTemplate(tpl)"
        >
          <span class="tpl-option-radio"><Check v-if="selectedId === tpl.id" :size="13" /></span>
          <span class="tpl-option-main">
            <strong>{{ tpl.name }}</strong>
            <small>{{ tpl.mine ? '我的模板' : `来自 ${tpl.ownerName}` }} · {{ tpl.itemCount }} 项 · {{ fmtWeight(tpl.totalWeight) }}</small>
          </span>
          <span v-if="tpl.isPublic" class="tag tag-teal">公共</span>
        </button>
      </div>

      <div class="tpl-detail">
        <template v-if="detailLoading">
          <div class="detail-loading">
            <LoaderCircle :size="22" class="spin" />
            <span>正在读取模板明细…</span>
          </div>
        </template>
        <template v-else-if="detail">
          <div class="detail-head">
            <div>
              <h4>{{ detail.name }}</h4>
              <p>{{ detail.mine ? '我的模板' : `来自 ${detail.ownerName}` }} · {{ detail.itemCount }} 项 · 共 {{ fmtWeight(detail.totalWeight) }}</p>
            </div>
            <button
              v-if="detail.mine"
              type="button"
              class="btn btn-sm btn-secondary"
              @click="$router.push({ path: '/templates', query: { tab: 'templates', open: detail.id } })"
            >
              查看完整模板
            </button>
          </div>
          <div class="detail-items">
            <div v-for="item in detail.items || []" :key="item.id" class="detail-item">
              <span class="detail-item-name">{{ item.name }}</span>
              <span class="detail-item-meta">{{ item.category }}</span>
              <span class="detail-item-qty num">× {{ item.quantity }}</span>
              <span class="detail-item-weight num">{{ fmtWeight(item.weight) }}/件</span>
            </div>
          </div>
        </template>
        <div v-else class="detail-placeholder">从左侧选择一份模板查看内容</div>
      </div>
    </div>

    <template v-if="templates.length && !listLoading" #footer>
      <span class="foot-note">
        <template v-if="detail">套用「{{ detail.name }}」：{{ detail.itemCount }} 项，共 {{ fmtWeight(detail.totalWeight) }}</template>
        <template v-else>请选择一份模板</template>
      </span>
      <button type="button" class="btn btn-secondary" :disabled="applying" @click="close">取消</button>
      <button type="button" class="btn btn-primary" :disabled="applying || !selectedId || !detail" @click="apply">
        <LoaderCircle v-if="applying" :size="17" class="spin" />
        {{ applying ? '正在套用…' : '套用到这份清单' }}
      </button>
    </template>
  </BaseModal>
</template>

<script setup>
import { ref, watch } from 'vue'
import { CircleAlert, Check, LoaderCircle } from 'lucide-vue-next'
import BaseModal from './BaseModal.vue'
import EmptyState from './EmptyState.vue'
import { templatesApi, tripsApi } from '../api'
import { fmtWeight } from '../utils/format'
import { toast } from '../store/toast'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  tripId: { type: [String, Number], required: true },
})
const emit = defineEmits(['update:modelValue', 'applied'])

const templates = ref([])
const listLoading = ref(false)
const listError = ref('')
const selectedId = ref(null)
const detail = ref(null)
const detailLoading = ref(false)
const applyError = ref('')
const applying = ref(false)
let detailSeq = 0

function close() {
  if (applying.value) return
  emit('update:modelValue', false)
}

async function loadList() {
  listLoading.value = true
  listError.value = ''
  try {
    templates.value = await templatesApi.list()
    if (templates.value.length) {
      await selectTemplate(templates.value[0])
    } else {
      selectedId.value = null
      detail.value = null
    }
  } catch (e) {
    listError.value = e.message || '模板加载失败'
    templates.value = []
  } finally {
    listLoading.value = false
  }
}

async function selectTemplate(tpl) {
  selectedId.value = tpl.id
  detail.value = null
  applyError.value = ''
  const seq = ++detailSeq
  detailLoading.value = true
  try {
    const data = await templatesApi.detail(tpl.id)
    if (seq === detailSeq) detail.value = data
  } catch (e) {
    if (seq === detailSeq) {
      detailErrorFallback(e)
    }
  } finally {
    if (seq === detailSeq) detailLoading.value = false
  }
}

function detailErrorFallback(e) {
  applyError.value = e.message || '模板明细加载失败'
}

async function apply() {
  if (applying.value || !selectedId.value) return
  applyError.value = ''
  applying.value = true
  try {
    const result = await tripsApi.applyTemplate(props.tripId, selectedId.value)
    const parts = []
    if (result.createdCount > 0) parts.push(`新增 ${result.createdCount} 项`)
    if (result.mergedCount > 0) parts.push(`合并 ${result.mergedCount} 项`)
    toast.success(`已套用「${detail.value ? detail.value.name : '模板'}」：${parts.join('，') || '没有变化'}`)
    emit('applied', result)
    emit('update:modelValue', false)
  } catch (e) {
    applyError.value = e.message || '套用失败，请稍后重试'
  } finally {
    applying.value = false
  }
}

watch(
  () => props.modelValue,
  (open) => {
    if (open) {
      applyError.value = ''
      templates.value = []
      selectedId.value = null
      detail.value = null
      loadList()
    }
  }
)
</script>

<style scoped>
.tpl-pick-loading {
  display: flex;
  flex-direction: column;
  gap: 9px;
}

.tpl-pick-empty {
  padding: 6px 0 10px;
}

.tpl-pick-layout {
  display: grid;
  grid-template-columns: 275px minmax(0, 1fr);
  gap: 16px;
  min-height: 356px;
}

.tpl-pick-list {
  display: flex;
  flex-direction: column;
  gap: 7px;
  max-height: 400px;
  overflow-y: auto;
  padding-right: 2px;
}

.tpl-option {
  display: flex;
  align-items: center;
  gap: 9px;
  width: 100%;
  padding: 11px 10px;
  border: 1px solid var(--line);
  border-radius: 10px;
  background: #fff;
  text-align: left;
  transition: all 0.15s ease;
}

.tpl-option:hover {
  border-color: #b7c9c1;
  background: var(--surface-soft);
}

.tpl-option.active {
  border-color: var(--primary);
  background: var(--primary-softer);
  box-shadow: inset 0 0 0 1px var(--primary);
}

.tpl-option-radio {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  border-radius: 6px;
  border: 1.5px solid #b9c7c0;
  background: #fff;
  color: #fff;
  flex-shrink: 0;
}

.tpl-option.active .tpl-option-radio {
  background: var(--primary);
  border-color: var(--primary);
}

.tpl-option-main {
  display: flex;
  flex-direction: column;
  flex: 1 1 auto;
  min-width: 0;
  line-height: 1.4;
}

.tpl-option-main strong {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tpl-option-main small {
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--faint);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tpl-detail {
  min-width: 0;
  border: 1px solid var(--line);
  border-radius: 12px;
  background: var(--surface-soft);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.detail-loading,
.detail-placeholder {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 9px;
  flex: 1 1 auto;
  min-height: 280px;
  color: var(--faint);
  font-size: 13px;
}

.detail-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 15px 12px;
  background: #fff;
  border-bottom: 1px solid var(--line);
  flex-shrink: 0;
}

.detail-head h4 {
  font-size: 14.5px;
  font-weight: 700;
  color: var(--ink);
  line-height: 1.4;
}

.detail-head p {
  margin-top: 2px;
  font-size: 12px;
  color: var(--faint);
}

.detail-items {
  flex: 1 1 auto;
  max-height: 306px;
  overflow-y: auto;
  padding: 5px 12px;
}

.detail-item {
  display: flex;
  align-items: baseline;
  gap: 8px;
  padding: 8px 2px;
  border-bottom: 1px solid #e9eeeb;
  font-size: 12.5px;
}

.detail-item:last-child {
  border-bottom: 0;
}

.detail-item-name {
  font-weight: 600;
  color: var(--ink);
  flex: 1 1 auto;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.detail-item-meta {
  color: var(--faint);
  font-size: 11.5px;
  flex-shrink: 0;
}

.detail-item-qty {
  color: var(--ink-2);
  font-weight: 600;
  width: 38px;
  text-align: right;
  flex-shrink: 0;
}

.detail-item-weight {
  color: var(--muted);
  width: 64px;
  text-align: right;
  flex-shrink: 0;
}

@media (max-width: 760px) {
  .tpl-pick-layout {
    grid-template-columns: 1fr;
    min-height: 0;
  }

  .tpl-pick-list {
    max-height: 178px;
  }

  .detail-items {
    max-height: 240px;
  }
}
</style>
