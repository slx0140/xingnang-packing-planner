<template>
  <BaseModal :model-value="modelValue" title="保存为模板" subtitle="把这份清单存下来，下次去相似的地方可以直接套用。" size="sm" @update:model-value="close">
    <div v-if="formError" class="banner banner-danger" style="margin-bottom: 14px" role="alert">
      <CircleAlert :size="16" /><span>{{ formError }}</span>
    </div>

    <div class="field">
      <label for="tpl-name">模板名称<span class="req">*</span></label>
      <input
        id="tpl-name"
        ref="nameInput"
        v-model="name"
        class="input"
        :class="{ invalid: nameError }"
        type="text"
        maxlength="40"
        placeholder="例如：海边 5 日清单"
        @input="nameError = ''; formError = ''"
      />
      <span v-if="nameError" class="error">{{ nameError }}</span>
      <span v-else class="hint">最多 40 个字，不能与你自己已有的模板重名。</span>
    </div>

    <div class="save-summary">
      <div>
        <span>清单内容</span>
        <strong class="num">{{ itemCount }} 项 · {{ fmtWeight(totalWeight) }}</strong>
      </div>
      <p>模板会保存物品名称、分类、数量和单件重量；套用后仍可自由增删改，不会和这份旅行联动。</p>
    </div>

    <label v-if="isAdmin" class="check-row public-check">
      <input v-model="isPublic" type="checkbox" />
      <span>
        <strong>设为公共模板</strong>
        <small>所有用户都可以在“模板与历史”里看到并套用。</small>
      </span>
    </label>
    <p v-else class="private-note">保存后只有你自己能看到和使用这个模板。</p>

    <template #footer>
      <button type="button" class="btn btn-secondary" :disabled="submitting" @click="close">取消</button>
      <button type="button" class="btn btn-primary" :disabled="submitting" @click="submit">
        <LoaderCircle v-if="submitting" :size="17" class="spin" />
        {{ submitting ? '保存中…' : '保存模板' }}
      </button>
    </template>
  </BaseModal>
</template>

<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { CircleAlert, LoaderCircle } from 'lucide-vue-next'
import BaseModal from './BaseModal.vue'
import { tripsApi } from '../api'
import { useAuth } from '../store/auth'
import { toast } from '../store/toast'
import { fmtWeight } from '../utils/format'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  tripId: { type: [String, Number], required: true },
  defaultName: { type: String, default: '' },
  itemCount: { type: Number, default: 0 },
  totalWeight: { type: [Number, String], default: 0 },
})
const emit = defineEmits(['update:modelValue', 'saved'])

const { isAdmin } = useAuth()
const name = ref('')
const isPublic = ref(false)
const nameError = ref('')
const formError = ref('')
const submitting = ref(false)
const nameInput = ref(null)

function close() {
  if (submitting.value) return
  emit('update:modelValue', false)
}

async function submit() {
  if (submitting.value) return
  formError.value = ''
  nameError.value = ''
  const value = name.value.trim()
  if (!value) {
    nameError.value = '请填写模板名称'
    return
  }
  if (value.length > 40) {
    nameError.value = '模板名称不能超过 40 个字'
    return
  }
  submitting.value = true
  try {
    const template = await tripsApi.saveTemplate(props.tripId, { name: value, isPublic: isAdmin.value && isPublic.value })
    toast.success(`模板「${template.name}」已保存`)
    emit('saved', template)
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
    name.value = props.defaultName || ''
    isPublic.value = false
    nameError.value = ''
    formError.value = ''
    nextTick(() => {
      if (nameInput.value) nameInput.value.focus()
    })
  }
)
</script>

<style scoped>
.save-summary {
  margin-top: 16px;
  padding: 13px 14px;
  border-radius: 11px;
  background: var(--surface-soft);
  border: 1px solid var(--line);
}

.save-summary > div {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  font-size: 13px;
}

.save-summary span {
  color: var(--muted);
}

.save-summary strong {
  color: var(--ink);
  font-weight: 600;
}

.save-summary p {
  margin-top: 6px;
  font-size: 12.5px;
  line-height: 1.65;
  color: var(--faint);
}

.public-check {
  margin-top: 14px;
}

.public-check strong {
  display: block;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink);
}

.public-check small {
  display: block;
  margin-top: 2px;
  font-size: 12px;
  color: var(--faint);
  line-height: 1.55;
}

.private-note {
  margin-top: 14px;
  font-size: 12.5px;
  color: var(--faint);
  line-height: 1.6;
}
</style>
