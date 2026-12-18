<template>
  <BaseModal
    :model-value="modelValue"
    title="添加物品"
    subtitle="从公共物品库选择，或添加一件只属于这次旅行的自定义物品。"
    size="lg"
    @update:model-value="close"
  >
    <div class="add-tabs">
      <button type="button" class="add-tab" :class="{ active: tab === 'library' }" @click="switchTab('library')">
        <LibraryBig :size="16" />从物品库添加
      </button>
      <button type="button" class="add-tab" :class="{ active: tab === 'custom' }" @click="switchTab('custom')">
        <PenLine :size="16" />自定义物品
      </button>
    </div>

    <div v-if="formError" class="banner banner-danger add-error" role="alert">
      <CircleAlert :size="16" /><span>{{ formError }}</span>
    </div>

    <!-- 物品库 -->
    <div v-show="tab === 'library'" class="lib-pane">
      <div class="lib-filters">
        <div class="input-group lib-search">
          <Search :size="16" class="prefix-icon" />
          <input
            v-model="keyword"
            class="input"
            type="text"
            placeholder="搜索物品名称"
            maxlength="20"
            aria-label="搜索物品库"
          />
        </div>
        <select v-model="categoryId" class="select lib-cat" aria-label="按分类筛选">
          <option value="">全部分类</option>
          <option v-for="cat in categories" :key="cat.id" :value="String(cat.id)">{{ cat.name }}</option>
        </select>
      </div>

      <div class="lib-list">
        <template v-if="libLoading">
          <div v-for="n in 4" :key="n" class="lib-skeleton">
            <div class="skeleton" style="width: 20px; height: 20px; border-radius: 6px"></div>
            <div class="skeleton skeleton-text" style="flex: 1; max-width: 220px"></div>
            <div class="skeleton skeleton-text" style="width: 54px; margin-left: auto"></div>
          </div>
        </template>
        <div v-else-if="libError" class="lib-state">
          <p>{{ libError }}</p>
          <button type="button" class="btn btn-secondary btn-sm" @click="loadLibrary">重新加载</button>
        </div>
        <div v-else-if="!library.length" class="lib-state">
          <PackageSearch :size="26" />
          <p>没有找到匹配的物品，可以切换到“自定义物品”添加。</p>
        </div>
        <button
          v-for="item in library"
          v-else
          :key="item.id"
          type="button"
          class="lib-row"
          :class="{ selected: selectedItem && selectedItem.id === item.id }"
          @click="selectItem(item)"
        >
          <span class="lib-radio"><Check v-if="selectedItem && selectedItem.id === item.id" :size="13" /></span>
          <span class="lib-main">
            <span class="lib-name">{{ item.name }}</span>
            <span class="lib-tags">
              <span>{{ item.categoryName }}</span>
              <span v-if="item.essential" class="lib-essential">必需品</span>
            </span>
          </span>
          <span class="lib-weight num">{{ fmtWeight(item.defaultWeight) }} / 件</span>
        </button>
      </div>

      <div v-if="selectedItem" class="picked">
        <div class="picked-head">
          <span>已选：<strong>{{ selectedItem.name }}</strong></span>
          <span class="picked-cat">{{ selectedItem.categoryName }}</span>
        </div>
        <div class="picked-row">
          <div class="qty-control">
            <button type="button" aria-label="减少数量" :disabled="libQty <= 1" @click="libQty = Math.max(1, libQty - 1)">
              <Minus :size="15" />
            </button>
            <input v-model.number="libQty" type="number" min="1" max="99" aria-label="数量" />
            <button type="button" aria-label="增加数量" :disabled="libQty >= 99" @click="libQty = Math.min(99, libQty + 1)">
              <Plus :size="15" />
            </button>
          </div>
          <input
            v-model="libNote"
            class="input picked-note"
            type="text"
            maxlength="120"
            placeholder="备注（可选），例如：放在随身包里"
          />
        </div>
      </div>
      <p v-else class="lib-hint">点选一件物品后，可以调整数量和填写备注。</p>
    </div>

    <!-- 自定义物品 -->
    <div v-show="tab === 'custom'" class="custom-pane">
      <div class="form-grid">
        <div class="field">
          <label for="custom-name">物品名称<span class="req">*</span></label>
          <input
            id="custom-name"
            v-model="custom.name"
            class="input"
            :class="{ invalid: customErrors.name }"
            type="text"
            maxlength="30"
            placeholder="例如：折叠泡脚桶"
            @input="customErrors.name = ''"
          />
          <span v-if="customErrors.name" class="error">{{ customErrors.name }}</span>
        </div>
        <div class="field">
          <label for="custom-cat">分类<span class="req">*</span></label>
          <select
            id="custom-cat"
            v-model="custom.category"
            class="select"
            :class="{ invalid: customErrors.category }"
            @change="customErrors.category = ''"
          >
            <option value="">请选择分类</option>
            <option v-for="cat in categories" :key="cat.id" :value="cat.name">{{ cat.name }}</option>
          </select>
          <span v-if="customErrors.category" class="error">{{ customErrors.category }}</span>
        </div>
        <div class="field">
          <label for="custom-qty">数量<span class="req">*</span></label>
          <div class="qty-control qty-wide">
            <button type="button" aria-label="减少数量" :disabled="custom.quantity <= 1" @click="custom.quantity = Math.max(1, Number(custom.quantity) - 1)">
              <Minus :size="15" />
            </button>
            <input
              id="custom-qty"
              v-model.number="custom.quantity"
              type="number"
              min="1"
              max="99"
              :class="{ invalid: customErrors.quantity }"
              @input="customErrors.quantity = ''"
            />
            <button type="button" aria-label="增加数量" :disabled="custom.quantity >= 99" @click="custom.quantity = Math.min(99, Number(custom.quantity) + 1)">
              <Plus :size="15" />
            </button>
          </div>
          <span v-if="customErrors.quantity" class="error">{{ customErrors.quantity }}</span>
        </div>
        <div class="field">
          <label for="custom-weight">单件重量<span class="req">*</span></label>
          <div class="input-suffix">
            <input
              id="custom-weight"
              v-model="custom.weight"
              class="input"
              :class="{ invalid: customErrors.weight }"
              type="number"
              min="0.01"
              max="20"
              step="0.01"
              inputmode="decimal"
              placeholder="例如：0.35"
              @input="customErrors.weight = ''"
            />
            <span class="suffix">kg</span>
          </div>
          <span v-if="customErrors.weight" class="error">{{ customErrors.weight }}</span>
          <span v-else class="hint">自定义物品必须填写重量，才会被计入总重量和超重提醒。</span>
        </div>
        <div class="field span-2">
          <label for="custom-note">备注</label>
          <input
            id="custom-note"
            v-model="custom.note"
            class="input"
            type="text"
            maxlength="120"
            placeholder="可选，例如：借朋友的，记得还"
          />
        </div>
      </div>
    </div>

    <template #footer>
      <span class="foot-note">预计加入 <strong class="num">{{ computedQty }}</strong> 件 · <strong class="num">{{ fmtWeight(computedWeight) }}</strong></span>
      <button type="button" class="btn btn-secondary" :disabled="submitting" @click="close">取消</button>
      <button type="button" class="btn btn-primary" :disabled="submitting" @click="submit">
        <LoaderCircle v-if="submitting" :size="17" class="spin" />
        {{ submitting ? '添加中…' : '加入清单' }}
      </button>
    </template>
  </BaseModal>
</template>

<script setup>
import { computed, reactive, ref, watch, onBeforeUnmount } from 'vue'
import { Search, Check, Minus, Plus, LibraryBig, PenLine, LoaderCircle, CircleAlert, PackageSearch } from 'lucide-vue-next'
import BaseModal from './BaseModal.vue'
import { itemsApi, categoriesApi, tripsApi } from '../api'
import { fmtWeight } from '../utils/format'
import { toast } from '../store/toast'
import { confirmDialog } from '../store/confirm'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  tripId: { type: [String, Number], required: true },
})
const emit = defineEmits(['update:modelValue', 'added'])

const tab = ref('library')
const categories = ref([])
const library = ref([])
const libLoading = ref(false)
const libError = ref('')
const keyword = ref('')
const categoryId = ref('')
const selectedItem = ref(null)
const libQty = ref(1)
const libNote = ref('')
const formError = ref('')
const submitting = ref(false)
let searchTimer = null

const custom = reactive({ name: '', category: '', quantity: 1, weight: '', note: '' })
const customErrors = reactive({ name: '', category: '', quantity: '', weight: '' })

const computedQty = computed(() => {
  if (tab.value === 'library') return selectedItem.value ? Number(libQty.value) || 0 : 0
  return Number(custom.quantity) || 0
})
const computedWeight = computed(() => {
  if (tab.value === 'library') {
    return selectedItem.value ? Number(selectedItem.value.defaultWeight) * (Number(libQty.value) || 0) : 0
  }
  const w = Number(custom.weight) || 0
  const q = Number(custom.quantity) || 0
  return w * q
})

function close() {
  if (submitting.value) return
  emit('update:modelValue', false)
}

function switchTab(value) {
  tab.value = value
  formError.value = ''
}

function selectItem(item) {
  selectedItem.value = item
  libQty.value = 1
  formError.value = ''
}

function validateCustom() {
  customErrors.name = ''
  customErrors.category = ''
  customErrors.quantity = ''
  customErrors.weight = ''
  const name = custom.name.trim()
  if (!name) customErrors.name = '请填写物品名称'
  else if (name.length > 30) customErrors.name = '物品名称不能超过 30 个字'
  if (!custom.category) customErrors.category = '请选择分类'
  const qty = Number(custom.quantity)
  if (!Number.isInteger(qty) || qty < 1 || qty > 99) customErrors.quantity = '数量需为 1 到 99 的整数'
  const weight = Number(custom.weight)
  if (custom.weight === '' || custom.weight === null || !Number.isFinite(weight)) customErrors.weight = '请填写单件重量'
  else if (weight < 0.01 || weight > 20) customErrors.weight = '单件重量需在 0.01kg 到 20kg 之间'
  return !customErrors.name && !customErrors.category && !customErrors.quantity && !customErrors.weight
}

async function submit() {
  if (submitting.value) return
  formError.value = ''
  let payload
  let qtyForMerge = 0
  if (tab.value === 'library') {
    if (!selectedItem.value) {
      formError.value = '请先从物品库中选择一件物品'
      return
    }
    const qty = Number(libQty.value)
    if (!Number.isInteger(qty) || qty < 1 || qty > 99) {
      formError.value = '数量需为 1 到 99 的整数'
      return
    }
    qtyForMerge = qty
    payload = { itemId: selectedItem.value.id, quantity: qty, note: libNote.value.trim(), merge: false }
  } else {
    if (!validateCustom()) return
    qtyForMerge = Number(custom.quantity)
    payload = {
      name: custom.name.trim(),
      category: custom.category,
      quantity: Number(custom.quantity),
      weight: Number(custom.weight),
      note: custom.note.trim(),
      merge: false,
    }
  }

  submitting.value = true
  try {
    let item
    try {
      item = await tripsApi.addItem(props.tripId, payload)
    } catch (e) {
      if (e.status === 409 && e.data) {
        const existing = e.data
        const mergeQty = Number(existing.quantity) + qtyForMerge
        const ok = await confirmDialog({
          title: '清单里已有这件物品',
          message: `「${existing.name}」已经在清单中，现有 ${existing.quantity} 件。`,
          detail: `要把数量合并吗？合并后共 ${mergeQty} 件。`,
          confirmText: '合并数量',
        })
        if (!ok) {
          submitting.value = false
          return
        }
        item = await tripsApi.addItem(props.tripId, { ...payload, merge: true })
      } else {
        throw e
      }
    }
    toast.success(`已加入「${item.name}」`)
    emit('added', item)
    emit('update:modelValue', false)
  } catch (e) {
    formError.value = e.message || '添加失败，请稍后重试'
  } finally {
    submitting.value = false
  }
}

async function loadLibrary() {
  libLoading.value = true
  libError.value = ''
  try {
    const params = { page: 1, pageSize: 50 }
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    if (categoryId.value) params.categoryId = Number(categoryId.value)
    const data = await itemsApi.list(params)
    library.value = data.list || []
    if (selectedItem.value) {
      selectedItem.value = library.value.find((it) => it.id === selectedItem.value.id) || null
      if (!selectedItem.value) libQty.value = 1
    }
  } catch (e) {
    libError.value = e.message || '物品库加载失败'
    library.value = []
  } finally {
    libLoading.value = false
  }
}

watch(keyword, () => {
  window.clearTimeout(searchTimer)
  searchTimer = window.setTimeout(loadLibrary, 300)
})

watch(categoryId, loadLibrary)

watch(
  () => props.modelValue,
  async (open) => {
    if (!open) return
    tab.value = 'library'
    formError.value = ''
    keyword.value = ''
    categoryId.value = ''
    selectedItem.value = null
    libQty.value = 1
    libNote.value = ''
    custom.name = ''
    custom.category = ''
    custom.quantity = 1
    custom.weight = ''
    custom.note = ''
    Object.keys(customErrors).forEach((key) => { customErrors[key] = '' })
    try {
      categories.value = await categoriesApi.list()
    } catch (e) {
      categories.value = []
    }
    loadLibrary()
  }
)

onBeforeUnmount(() => window.clearTimeout(searchTimer))
</script>

<style scoped>
.add-tabs {
  display: flex;
  gap: 6px;
  padding: 4px;
  margin-bottom: 16px;
  background: var(--surface-soft);
  border: 1px solid var(--line);
  border-radius: 10px;
}

.add-tab {
  flex: 1;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  height: 36px;
  border-radius: 7px;
  font-size: 13.5px;
  font-weight: 500;
  color: var(--muted);
  transition: all 0.16s ease;
}

.add-tab:hover {
  color: var(--ink);
}

.add-tab.active {
  background: #fff;
  color: var(--primary);
  font-weight: 600;
  box-shadow: 0 1px 4px rgba(18, 42, 35, 0.08);
}

.add-error {
  margin-bottom: 14px;
}

.lib-filters {
  display: flex;
  gap: 10px;
  margin-bottom: 12px;
}

.lib-search {
  flex: 1 1 auto;
}

.lib-search .input {
  height: 38px;
}

.lib-cat {
  width: 150px;
  height: 38px;
  flex-shrink: 0;
}

.lib-list {
  max-height: 318px;
  overflow-y: auto;
  border: 1px solid var(--line);
  border-radius: 11px;
  padding: 5px;
  background: #fff;
}

.lib-row {
  display: flex;
  align-items: center;
  gap: 11px;
  width: 100%;
  padding: 10px 10px;
  border-radius: 8px;
  text-align: left;
  transition: background 0.14s ease;
}

.lib-row:hover {
  background: var(--surface-soft);
}

.lib-row.selected {
  background: var(--primary-softer);
  box-shadow: inset 0 0 0 1px #c7ded4;
}

.lib-radio {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 19px;
  height: 19px;
  border-radius: 6px;
  border: 1.5px solid #bcc9c3;
  color: #fff;
  flex-shrink: 0;
  transition: all 0.14s ease;
}

.lib-row.selected .lib-radio {
  background: var(--primary);
  border-color: var(--primary);
}

.lib-main {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px 9px;
  flex: 1 1 auto;
  min-width: 0;
}

.lib-name {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink);
}

.lib-tags {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 12px;
  color: var(--faint);
}

.lib-essential {
  color: var(--amber);
  font-weight: 600;
}

.lib-weight {
  flex-shrink: 0;
  font-size: 12.5px;
  color: var(--muted);
  white-space: nowrap;
}

.lib-skeleton {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 13px 10px;
}

.lib-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-height: 190px;
  padding: 20px;
  color: var(--muted);
  font-size: 13px;
  text-align: center;
}

.lib-state svg {
  color: var(--faint);
}

.lib-hint {
  margin-top: 10px;
  font-size: 12.5px;
  color: var(--faint);
}

.picked {
  margin-top: 12px;
  padding: 12px 14px;
  border-radius: 11px;
  background: var(--primary-softer);
  border: 1px solid #d8e6df;
}

.picked-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  font-size: 13px;
  color: var(--ink-2);
}

.picked-head strong {
  color: var(--ink);
}

.picked-cat {
  font-size: 12px;
  color: var(--faint);
}

.picked-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 10px;
}

.picked-note {
  height: 36px;
  font-size: 13px;
}

.qty-control {
  display: inline-flex;
  align-items: center;
  height: 36px;
  border: 1px solid var(--line-strong);
  border-radius: 8px;
  background: #fff;
  overflow: hidden;
  flex-shrink: 0;
}

.qty-control button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 100%;
  color: var(--ink-2);
}

.qty-control button:hover:not(:disabled) {
  background: var(--primary-softer);
  color: var(--primary);
}

.qty-control button:disabled {
  opacity: 0.35;
}

.qty-control input {
  width: 38px;
  height: 100%;
  border: 0;
  border-left: 1px solid var(--line);
  border-right: 1px solid var(--line);
  text-align: center;
  font-family: var(--mono);
  font-size: 13.5px;
  font-weight: 600;
  background: #fff;
  -moz-appearance: textfield;
}

.qty-control input::-webkit-outer-spin-button,
.qty-control input::-webkit-inner-spin-button {
  -webkit-appearance: none;
  margin: 0;
}

.qty-wide {
  width: 126px;
}

.qty-wide input {
  flex: 1;
}

.custom-pane {
  padding: 4px 0 6px;
}

@media (max-width: 560px) {
  .lib-filters {
    flex-direction: column;
  }

  .lib-cat {
    width: 100%;
  }

  .picked-row {
    flex-direction: column;
    align-items: stretch;
  }

  .picked-note {
    width: 100%;
  }
}
</style>
