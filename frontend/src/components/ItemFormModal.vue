<template>
  <BaseModal
    :model-value="modelValue"
    :title="isEdit ? '编辑物品' : '新增物品'"
    :subtitle="isEdit ? '修改后会影响之后新生成的清单，已有清单保持原样。' : '物品会进入公共物品库，参与之后的规则生成。'"
    size="md"
    :close-on-backdrop="!submitting"
    @update:model-value="close"
  >
    <div v-if="formError" class="banner banner-danger" style="margin-bottom: 14px" role="alert">
      <CircleAlert :size="16" /><span>{{ formError }}</span>
    </div>

    <div class="form-grid">
      <div class="field">
        <label for="item-form-name">物品名称<span class="req">*</span></label>
        <input
          id="item-form-name"
          v-model="form.name"
          class="input"
          :class="{ invalid: errors.name }"
          type="text"
          maxlength="30"
          placeholder="例如：折叠泡脚桶"
          @input="errors.name = ''"
        />
        <span v-if="errors.name" class="error">{{ errors.name }}</span>
        <span v-else class="hint">名称不能与库中已有物品重复。</span>
      </div>

      <div class="field">
        <label for="item-form-cat">分类<span class="req">*</span></label>
        <select
          id="item-form-cat"
          v-model="form.categoryId"
          class="select"
          :class="{ invalid: errors.categoryId }"
          @change="errors.categoryId = ''"
        >
          <option value="">请选择分类</option>
          <option v-for="cat in categories" :key="cat.id" :value="String(cat.id)">{{ cat.name }}</option>
        </select>
        <span v-if="errors.categoryId" class="error">{{ errors.categoryId }}</span>
      </div>

      <div class="field">
        <label for="item-form-weight">默认单件重量<span class="req">*</span></label>
        <div class="input-suffix">
          <input
            id="item-form-weight"
            v-model="form.defaultWeight"
            class="input"
            :class="{ invalid: errors.defaultWeight }"
            type="number"
            min="0.01"
            max="20"
            step="0.01"
            inputmode="decimal"
            placeholder="例如：0.20"
            @input="errors.defaultWeight = ''"
          />
          <span class="suffix">kg</span>
        </div>
        <span v-if="errors.defaultWeight" class="error">{{ errors.defaultWeight }}</span>
        <span v-else class="hint">生成到新清单时按这个重量计入总重。</span>
      </div>

      <div class="field">
        <label>是否必需品<span class="req">*</span></label>
        <label class="essential-toggle" :class="{ on: form.essential }">
          <input v-model="form.essential" type="checkbox" />
          <span class="toggle-track"><i></i></span>
          <span class="toggle-text">
            <strong>{{ form.essential ? '必需品' : '普通物品' }}</strong>
            <small>{{ form.essential ? '未打包时进入高风险提醒，不参与复盘降权' : '可按复盘结果降低推荐权重' }}</small>
          </span>
        </label>
      </div>

      <div class="field span-2">
        <label>适用季节<span class="req">*</span><span class="label-note">选“通用”表示四季皆可</span></label>
        <div class="choice-group">
          <button
            v-for="tag in SEASON_TAGS"
            :key="tag"
            type="button"
            class="choice"
            :class="{ active: form.seasonTags.includes(tag) }"
            @click="toggleTag(form.seasonTags, tag)"
          >
            <Check v-if="form.seasonTags.includes(tag)" :size="14" />{{ tag }}
          </button>
        </div>
        <span v-if="errors.seasonTags" class="error">{{ errors.seasonTags }}</span>
      </div>

      <div class="field span-2">
        <label>适用活动<span class="req">*</span><span class="label-note">选“通用”表示所有活动都会带</span></label>
        <div class="choice-group">
          <button
            v-for="tag in ACTIVITY_TAG_OPTIONS"
            :key="tag"
            type="button"
            class="choice"
            :class="{ active: form.activityTags.includes(tag) }"
            @click="toggleTag(form.activityTags, tag)"
          >
            <Check v-if="form.activityTags.includes(tag)" :size="14" />{{ tag }}
          </button>
        </div>
        <span v-if="errors.activityTags" class="error">{{ errors.activityTags }}</span>
      </div>
    </div>

    <template #footer>
      <button type="button" class="btn btn-secondary" :disabled="submitting" @click="close">取消</button>
      <button type="button" class="btn btn-primary" :disabled="submitting" @click="submit">
        <LoaderCircle v-if="submitting" :size="17" class="spin" />
        {{ submitting ? '保存中…' : isEdit ? '保存修改' : '新增物品' }}
      </button>
    </template>
  </BaseModal>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { CircleAlert, Check, LoaderCircle } from 'lucide-vue-next'
import BaseModal from './BaseModal.vue'
import { itemsApi } from '../api'
import { ACTIVITY_TAG_OPTIONS } from '../utils/format'
import { toast } from '../store/toast'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  item: { type: Object, default: null },
  categories: { type: Array, default: () => [] },
})
const emit = defineEmits(['update:modelValue', 'saved'])

const SEASON_TAGS = ['通用', '春', '夏', '秋', '冬']
const isEdit = computed(() => Boolean(props.item && props.item.id))

const form = reactive({
  name: '',
  categoryId: '',
  defaultWeight: '',
  essential: false,
  seasonTags: ['通用'],
  activityTags: ['通用'],
})
const errors = reactive({
  name: '', categoryId: '', defaultWeight: '', seasonTags: '', activityTags: '',
})
const formError = ref('')
const submitting = ref(false)

function close() {
  if (submitting.value) return
  emit('update:modelValue', false)
}

function toggleTag(list, tag) {
  if (tag === '通用') {
    if (list.length === 1 && list[0] === '通用') {
      list.splice(0, list.length)
    } else {
      list.splice(0, list.length, '通用')
    }
  } else {
    const allIndex = list.indexOf('通用')
    if (allIndex > -1) list.splice(allIndex, 1)
    const index = list.indexOf(tag)
    if (index > -1) list.splice(index, 1)
    else list.push(tag)
  }
  errors.seasonTags = ''
  errors.activityTags = ''
}

function validate() {
  Object.keys(errors).forEach((key) => { errors[key] = '' })
  const name = form.name.trim()
  if (!name) errors.name = '请填写物品名称'
  else if (name.length > 30) errors.name = '物品名称不能超过 30 个字'
  if (!form.categoryId) errors.categoryId = '请选择物品分类'
  const weight = Number(form.defaultWeight)
  if (form.defaultWeight === '' || form.defaultWeight === null || !Number.isFinite(weight)) {
    errors.defaultWeight = '请填写默认单件重量'
  } else if (weight < 0.01 || weight > 20) {
    errors.defaultWeight = '默认重量需在 0.01kg 到 20kg 之间'
  }
  if (!form.seasonTags.length) errors.seasonTags = '请至少选择一个适用季节'
  if (!form.activityTags.length) errors.activityTags = '请至少选择一个适用活动'
  return !Object.values(errors).some(Boolean)
}

async function submit() {
  if (submitting.value) return
  formError.value = ''
  if (!validate()) return
  const payload = {
    name: form.name.trim(),
    categoryId: Number(form.categoryId),
    defaultWeight: Number(form.defaultWeight),
    essential: form.essential,
    seasonTags: [...form.seasonTags],
    activityTags: [...form.activityTags],
    isPublic: true,
  }
  submitting.value = true
  try {
    const saved = isEdit.value
      ? await itemsApi.update(props.item.id, payload)
      : await itemsApi.create(payload)
    toast.success(isEdit.value ? `已更新「${saved.name}」` : `已新增「${saved.name}」`)
    emit('saved', saved)
    emit('update:modelValue', false)
  } catch (e) {
    formError.value = e.message || '保存失败，请稍后重试'
  } finally {
    submitting.value = false
  }
}

watch(
  () => props.modelValue,
  (open) => {
    if (!open) return
    formError.value = ''
    Object.keys(errors).forEach((key) => { errors[key] = '' })
    if (props.item && props.item.id) {
      form.name = props.item.name || ''
      form.categoryId = props.item.categoryId ? String(props.item.categoryId) : ''
      form.defaultWeight = props.item.defaultWeight != null ? String(props.item.defaultWeight) : ''
      form.essential = Boolean(props.item.essential)
      form.seasonTags = [...(props.item.seasonTags || ['通用'])]
      form.activityTags = [...(props.item.activityTags || ['通用'])]
    } else {
      form.name = ''
      form.categoryId = props.categories.length ? String(props.categories[0].id) : ''
      form.defaultWeight = ''
      form.essential = false
      form.seasonTags = ['通用']
      form.activityTags = ['通用']
    }
  }
)
</script>

<style scoped>
.label-note {
  margin-left: 7px;
  font-size: 12px;
  font-weight: 400;
  color: var(--faint);
}

.essential-toggle {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 42px;
  padding: 6px 10px;
  border: 1px solid var(--line);
  border-radius: 9px;
  background: var(--surface-soft);
  cursor: pointer;
  transition: all 0.15s ease;
}

.essential-toggle.on {
  border-color: #e5c79f;
  background: #fffbf5;
}

.essential-toggle input {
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

.essential-toggle.on .toggle-track {
  background: var(--amber);
}

.essential-toggle.on .toggle-track i {
  transform: translateX(14px);
}

.toggle-text {
  display: flex;
  flex-direction: column;
  line-height: 1.35;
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
  line-height: 1.45;
}
</style>
