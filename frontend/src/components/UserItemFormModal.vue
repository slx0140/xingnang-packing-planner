<template>
  <BaseModal
    :model-value="modelValue"
    :title="isEdit ? '编辑必带物品' : '添加必带物品'"
    :subtitle="isEdit
      ? '修改后会同步到我的必带物品；已经保存的历史旅行清单不受影响。'
      : '记下常用物品的默认数量和重量；开启「默认带入」后，每次生成新清单都会自动加入预览。'"
    size="md"
    :close-on-backdrop="!submitting"
    @update:model-value="close"
  >
    <div v-if="formError" class="banner banner-danger ui-form-banner" role="alert">
      <CircleAlert :size="17" />
      <span>{{ formError }}</span>
    </div>

    <div v-if="duplicate" class="banner banner-amber ui-form-banner ui-dup" role="alert">
      <Info :size="17" />
      <div class="ui-dup-text">
        <strong>{{ duplicateMessage }}</strong>
        <span>
          已有记录：{{ duplicate.category }} · 默认数量 {{ duplicate.defaultQuantity }} 件 · 单件 {{ fmtWeight(duplicate.defaultWeight) }}<template v-if="!duplicate.enabled"> · 当前为停用状态</template>
        </span>
      </div>
      <button type="button" class="btn btn-secondary btn-sm ui-dup-btn" @click="editExisting">编辑数量</button>
    </div>

    <div class="form-grid">
      <div class="field span-2">
        <label for="ui-name">物品名称<span class="req">*</span></label>
        <input
          id="ui-name"
          v-model="form.name"
          class="input"
          :class="{ invalid: errors.name }"
          type="text"
          maxlength="30"
          autocomplete="off"
          placeholder="例如：身份证、充电器"
          :disabled="submitting"
          @input="onNameInput"
        />
        <span v-if="errors.name" class="error">{{ errors.name }}</span>
      </div>

      <div class="field span-2">
        <label for="ui-category">分类<span class="req">*</span></label>
        <select
          id="ui-category"
          v-model="form.category"
          class="select"
          :class="{ invalid: errors.category }"
          :disabled="submitting"
          @change="onCategoryChange"
        >
          <option value="">请选择分类</option>
          <option v-for="cat in categories" :key="cat.id" :value="cat.name">{{ cat.name }}</option>
        </select>
        <span v-if="errors.category" class="error">{{ errors.category }}</span>
        <span v-else class="hint">与物品名称一起用于查重：同一分类下不重复记录同名物品。</span>
      </div>

      <div class="field">
        <label for="ui-qty">默认数量<span class="req">*</span></label>
        <input
          id="ui-qty"
          v-model="form.defaultQuantity"
          class="input"
          :class="{ invalid: errors.defaultQuantity }"
          type="number"
          min="1"
          max="99"
          step="1"
          inputmode="numeric"
          placeholder="1"
          :disabled="submitting"
          @input="errors.defaultQuantity = ''"
        />
        <span v-if="errors.defaultQuantity" class="error">{{ errors.defaultQuantity }}</span>
        <span v-else class="hint">带入清单时默认使用的件数（1-99）。</span>
      </div>

      <div class="field">
        <label for="ui-weight">单件重量<span class="req">*</span></label>
        <div class="input-suffix">
          <input
            id="ui-weight"
            v-model="form.defaultWeight"
            class="input"
            :class="{ invalid: errors.defaultWeight }"
            type="number"
            min="0.01"
            max="20"
            step="0.01"
            inputmode="decimal"
            placeholder="例如：0.20"
            :disabled="submitting"
            @input="errors.defaultWeight = ''"
          />
          <span class="suffix">kg</span>
        </div>
        <span v-if="errors.defaultWeight" class="error">{{ errors.defaultWeight }}</span>
        <span v-else class="hint">按单件计重，默认总重 = 单件重量 × 默认数量。</span>
      </div>

      <div class="field span-2">
        <label>默认带入</label>
        <label class="always-toggle" :class="{ on: form.alwaysInclude, disabled: submitting }">
          <input id="ui-always" v-model="form.alwaysInclude" type="checkbox" :disabled="submitting" />
          <span class="toggle-track"><i></i></span>
          <span class="toggle-text">
            <strong>{{ form.alwaysInclude ? '每次生成清单时默认带入' : '仅保存，不自动带入' }}</strong>
            <small v-if="form.alwaysInclude">生成新旅行清单预览时会自动勾选，仍可在预览里取消勾选或调整数量。</small>
            <small v-else>物品保留在必带列表里，需要时可在清单工作台手动添加。</small>
          </span>
        </label>
      </div>

      <div class="field span-2">
        <label for="ui-note">备注<span class="label-optional">选填</span></label>
        <textarea
          id="ui-note"
          v-model="form.note"
          class="textarea"
          rows="2"
          maxlength="120"
          placeholder="例如：放在随身包里，出发前检查"
          :disabled="submitting"
          @input="errors.note = ''"
        ></textarea>
        <span v-if="errors.note" class="error">{{ errors.note }}</span>
      </div>
    </div>

    <template #footer>
      <button type="button" class="btn btn-secondary" :disabled="submitting" @click="close">取消</button>
      <button type="button" class="btn btn-primary ui-submit" :disabled="submitting" @click="submit">
        <LoaderCircle v-if="submitting" :size="16" class="spin" />
        {{ submitting ? '保存中…' : isEdit ? '保存修改' : '添加物品' }}
      </button>
    </template>
  </BaseModal>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { CircleAlert, Info, LoaderCircle } from 'lucide-vue-next'
import BaseModal from './BaseModal.vue'
import { userItemsApi } from '../api'
import { toast } from '../store/toast'
import { fmtWeight } from '../utils/format'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  item: { type: Object, default: null },
  categories: { type: Array, default: () => [] },
})
const emit = defineEmits(['update:modelValue', 'saved', 'edit-existing'])

const isEdit = computed(() => Boolean(props.item && props.item.id))

const form = reactive({
  name: '',
  category: '',
  defaultQuantity: '1',
  defaultWeight: '',
  alwaysInclude: false,
  note: '',
})
const errors = reactive({
  name: '',
  category: '',
  defaultQuantity: '',
  defaultWeight: '',
  note: '',
})
const formError = ref('')
const duplicate = ref(null)
const duplicateMessage = ref('')
const submitting = ref(false)

function clearErrors() {
  errors.name = ''
  errors.category = ''
  errors.defaultQuantity = ''
  errors.defaultWeight = ''
  errors.note = ''
}

function close() {
  if (submitting.value) return
  emit('update:modelValue', false)
}

function onNameInput() {
  errors.name = ''
  duplicate.value = null
  duplicateMessage.value = ''
}

function onCategoryChange() {
  errors.category = ''
  duplicate.value = null
  duplicateMessage.value = ''
}

function validate() {
  clearErrors()
  const name = form.name.trim()
  if (!name) errors.name = '请填写物品名称'
  else if (name.length > 30) errors.name = '物品名称不能超过 30 个字'

  if (!form.category) errors.category = '请选择物品分类'

  const qtyText = String(form.defaultQuantity ?? '').trim()
  const qty = Number(qtyText)
  if (!qtyText) errors.defaultQuantity = '请填写默认数量'
  else if (!/^\d+$/.test(qtyText) || qty < 1 || qty > 99) errors.defaultQuantity = '默认数量需为 1-99 的整数'

  const weightText = String(form.defaultWeight ?? '').trim()
  const weight = Number(weightText)
  if (!weightText) errors.defaultWeight = '请填写单件重量'
  else if (!Number.isFinite(weight) || weight < 0.01 || weight > 20) errors.defaultWeight = '单件重量需在 0.01kg 到 20kg 之间'

  if (form.note.trim().length > 120) errors.note = '备注不能超过 120 个字'

  return !errors.name && !errors.category && !errors.defaultQuantity && !errors.defaultWeight && !errors.note
}

async function submit() {
  if (submitting.value) return
  formError.value = ''
  duplicate.value = null
  duplicateMessage.value = ''
  if (!validate()) return
  const payload = {
    name: form.name.trim(),
    category: form.category,
    defaultQuantity: Number(form.defaultQuantity),
    defaultWeight: Number(form.defaultWeight),
    alwaysInclude: Boolean(form.alwaysInclude),
    note: form.note.trim(),
    enabled: isEdit.value ? Boolean(props.item.enabled) : true,
  }
  submitting.value = true
  try {
    const saved = isEdit.value
      ? await userItemsApi.update(props.item.id, payload)
      : await userItemsApi.create(payload)
    toast.success(isEdit.value ? `已保存「${saved.name}」` : `已添加「${saved.name}」`)
    emit('saved', saved)
    emit('update:modelValue', false)
  } catch (e) {
    if ((e.status === 409 || e.code === 409) && e.data && e.data.id) {
      duplicate.value = e.data
      duplicateMessage.value = e.message || `「${e.data.name}」已存在，是否编辑数量？`
    } else {
      formError.value = e.message || '保存失败，请稍后重试'
    }
  } finally {
    submitting.value = false
  }
}

function editExisting() {
  if (!duplicate.value) return
  const target = { ...duplicate.value }
  duplicate.value = null
  emit('edit-existing', target)
}

watch(
  () => props.modelValue,
  (open) => {
    if (!open) return
    formError.value = ''
    duplicate.value = null
    duplicateMessage.value = ''
    clearErrors()
    if (props.item && props.item.id) {
      form.name = props.item.name || ''
      form.category = props.item.category || ''
      form.defaultQuantity = String(props.item.defaultQuantity ?? 1)
      form.defaultWeight = props.item.defaultWeight != null ? String(props.item.defaultWeight) : ''
      form.alwaysInclude = Boolean(props.item.alwaysInclude)
      form.note = props.item.note || ''
    } else {
      form.name = ''
      form.category = ''
      form.defaultQuantity = '1'
      form.defaultWeight = ''
      form.alwaysInclude = false
      form.note = ''
    }
  }
)
</script>

<style scoped>
.ui-form-banner {
  margin-bottom: 14px;
}

.ui-dup {
  align-items: flex-start;
  flex-wrap: wrap;
}

.ui-dup-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
  flex: 1 1 240px;
}

.ui-dup-text strong {
  font-size: 13px;
  font-weight: 600;
  line-height: 1.55;
}

.ui-dup-text span {
  font-size: 12px;
  line-height: 1.6;
  opacity: 0.9;
}

.ui-dup-btn {
  flex-shrink: 0;
  margin-left: auto;
}

.label-optional {
  margin-left: 6px;
  font-size: 12px;
  font-weight: 400;
  color: var(--faint);
}

.always-toggle {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 46px;
  padding: 8px 11px;
  border: 1px solid var(--line);
  border-radius: 9px;
  background: var(--surface-soft);
  cursor: pointer;
  transition: all 0.15s ease;
}

.always-toggle.on {
  border-color: #b9d3ca;
  background: #f4f9f7;
}

.always-toggle.disabled {
  opacity: 0.7;
  cursor: default;
}

.always-toggle input {
  position: absolute;
  opacity: 0;
  pointer-events: none;
}

.toggle-track {
  position: relative;
  width: 34px;
  height: 20px;
  border-radius: 10px;
  background: #c7d1cc;
  flex-shrink: 0;
  transition: background 0.16s ease;
}

.toggle-track i {
  position: absolute;
  top: 2px;
  left: 2px;
  width: 16px;
  height: 16px;
  border-radius: 50%;
  background: #fff;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.16);
  transition: transform 0.16s ease;
}

.always-toggle.on .toggle-track {
  background: var(--primary);
}

.always-toggle.on .toggle-track i {
  transform: translateX(14px);
}

.toggle-text {
  display: flex;
  flex-direction: column;
  line-height: 1.4;
}

.toggle-text strong {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink);
}

.toggle-text small {
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--faint);
  line-height: 1.5;
}

@media (max-width: 560px) {
  .ui-dup-btn {
    width: 100%;
    margin-left: 0;
  }
}
</style>
