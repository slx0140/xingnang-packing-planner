<template>
  <div class="reg-page">
    <section class="reg-brand">
      <div class="brand-top">
        <BrandMark :size="38" inverse />
        <div class="brand-text">
          <strong>行囊清单</strong>
          <span>旅行行李规划与打包系统</span>
        </div>
      </div>

      <div class="brand-note">
        <p>注册一个自己的账号，出发前按行程生成清单、边装边勾选，旅行结束后回看哪些东西白带了。</p>
        <p class="brand-demo">账号只用于保存你自己的旅行、清单与模板，其他用户看不到你的行程。</p>
      </div>

      <p class="brand-foot">课程结课项目 · 行囊清单</p>
    </section>

    <section class="reg-side">
      <div class="reg-box">
        <div class="mobile-brand">
          <BrandMark :size="34" />
          <span>行囊清单</span>
        </div>

        <h2>注册账号</h2>
        <p class="reg-sub">注册成功后自动登录，直接进入旅行工作台。</p>

        <div v-if="submitError" class="banner banner-danger reg-error" role="alert">
          <CircleAlert :size="17" />
          <span>{{ submitError }}</span>
        </div>

        <form class="reg-form" novalidate @submit.prevent="onSubmit">
          <div class="field">
            <label for="reg-username">用户名</label>
            <div class="input-group">
              <AtSign :size="17" class="prefix-icon" />
              <input
                id="reg-username"
                v-model="form.username"
                class="input"
                :class="{ invalid: errors.username }"
                type="text"
                autocomplete="username"
                placeholder="3-20 位中文、字母、数字或下划线"
                maxlength="20"
                @input="errors.username = ''"
                @blur="checkUsername"
              />
            </div>
            <span v-if="errors.username" class="error">{{ errors.username }}</span>
          </div>

          <div class="field">
            <label for="reg-password">密码</label>
            <div class="input-group">
              <Lock :size="17" class="prefix-icon" />
              <input
                id="reg-password"
                v-model="form.password"
                class="input password-input"
                :class="{ invalid: errors.password }"
                :type="showPwd ? 'text' : 'password'"
                autocomplete="new-password"
                placeholder="6-20 位密码"
                maxlength="20"
                @input="onPasswordInput"
              />
              <button
                type="button"
                class="pwd-toggle"
                :aria-label="showPwd ? '隐藏密码' : '显示密码'"
                @click="showPwd = !showPwd"
              >
                <EyeOff v-if="showPwd" :size="17" />
                <Eye v-else :size="17" />
              </button>
            </div>
            <span v-if="errors.password" class="error">{{ errors.password }}</span>
          </div>

          <div class="field">
            <label for="reg-confirm">确认密码</label>
            <div class="input-group">
              <Lock :size="17" class="prefix-icon" />
              <input
                id="reg-confirm"
                v-model="form.confirmPassword"
                class="input password-input"
                :class="{ invalid: errors.confirmPassword }"
                :type="showPwd ? 'text' : 'password'"
                autocomplete="new-password"
                placeholder="再输入一次密码"
                maxlength="20"
                @input="errors.confirmPassword = ''"
                @blur="checkConfirm"
              />
            </div>
            <span v-if="errors.confirmPassword" class="error">{{ errors.confirmPassword }}</span>
          </div>

          <p class="form-divider">选填资料，注册后可在个人中心修改</p>

          <div class="field">
            <label for="reg-realname">姓名</label>
            <div class="input-group">
              <UserRound :size="17" class="prefix-icon" />
              <input
                id="reg-realname"
                v-model="form.realName"
                class="input"
                :class="{ invalid: errors.realName }"
                type="text"
                autocomplete="name"
                placeholder="怎么称呼你（选填）"
                maxlength="20"
                @input="errors.realName = ''"
              />
            </div>
            <span v-if="errors.realName" class="error">{{ errors.realName }}</span>
          </div>

          <div class="field-row">
            <div class="field">
              <label for="reg-email">邮箱</label>
              <div class="input-group">
                <Mail :size="17" class="prefix-icon" />
                <input
                  id="reg-email"
                  v-model="form.email"
                  class="input"
                  :class="{ invalid: errors.email }"
                  type="email"
                  autocomplete="email"
                  placeholder="选填"
                  maxlength="100"
                  @input="errors.email = ''"
                />
              </div>
              <span v-if="errors.email" class="error">{{ errors.email }}</span>
            </div>

            <div class="field">
              <label for="reg-phone">手机号</label>
              <div class="input-group">
                <Phone :size="17" class="prefix-icon" />
                <input
                  id="reg-phone"
                  v-model="form.phone"
                  class="input"
                  :class="{ invalid: errors.phone }"
                  type="tel"
                  autocomplete="tel"
                  placeholder="选填"
                  maxlength="11"
                  @input="errors.phone = ''"
                />
              </div>
              <span v-if="errors.phone" class="error">{{ errors.phone }}</span>
            </div>
          </div>

          <button type="submit" class="btn btn-primary btn-lg btn-block submit-btn" :disabled="loading">
            <LoaderCircle v-if="loading" :size="18" class="spin" />
            {{ loading ? '正在注册…' : '注册并登录' }}
          </button>
        </form>

        <p class="switch-line">
          已有账号？
          <router-link to="/login" class="switch-link">去登录</router-link>
        </p>
      </div>
    </section>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  AtSign, Lock, Eye, EyeOff, UserRound, Mail, Phone, CircleAlert, LoaderCircle,
} from 'lucide-vue-next'
import BrandMark from '../components/BrandMark.vue'
import { authApi } from '../api'
import { useAuth } from '../store/auth'
import { toast } from '../store/toast'

const router = useRouter()
const { setSession } = useAuth()

const form = reactive({
  username: '',
  password: '',
  confirmPassword: '',
  realName: '',
  email: '',
  phone: '',
})
const errors = reactive({
  username: '',
  password: '',
  confirmPassword: '',
  realName: '',
  email: '',
  phone: '',
})
const submitError = ref('')
const loading = ref(false)
const showPwd = ref(false)

const USERNAME_RE = /^[A-Za-z0-9_\u4e00-\u9fa5]{3,20}$/
const EMAIL_RE = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/
const PHONE_RE = /^1[3-9]\d{9}$/

function checkUsername() {
  const value = form.username.trim()
  if (!value) {
    errors.username = '请输入用户名'
  } else if (!USERNAME_RE.test(value)) {
    errors.username = '用户名需为 3-20 位中文、字母、数字或下划线'
  } else {
    errors.username = ''
  }
}

function checkConfirm() {
  if (!form.confirmPassword) {
    errors.confirmPassword = '请再次输入密码'
  } else if (form.confirmPassword !== form.password) {
    errors.confirmPassword = '两次输入的密码不一致'
  } else {
    errors.confirmPassword = ''
  }
}

function onPasswordInput() {
  errors.password = ''
  if (form.confirmPassword) checkConfirm()
}

function validate() {
  checkUsername()
  if (!form.password) {
    errors.password = '请输入密码'
  } else if (form.password.length < 6 || form.password.length > 20) {
    errors.password = '密码长度需为 6-20 位'
  } else {
    errors.password = ''
  }
  checkConfirm()
  errors.realName = form.realName.trim().length > 20 ? '姓名不能超过 20 个字' : ''
  errors.email = form.email.trim() && !EMAIL_RE.test(form.email.trim()) ? '邮箱格式不正确' : ''
  errors.phone = form.phone.trim() && !PHONE_RE.test(form.phone.trim()) ? '手机号格式不正确' : ''
  return !Object.values(errors).some(Boolean)
}

async function onSubmit() {
  if (loading.value) return
  submitError.value = ''
  if (!validate()) return
  loading.value = true
  try {
    const data = await authApi.register({
      username: form.username.trim(),
      password: form.password,
      confirmPassword: form.confirmPassword,
      realName: form.realName.trim(),
      email: form.email.trim(),
      phone: form.phone.trim(),
    })
    setSession(data.token, data.user)
    toast.success('注册成功，已为你登录')
    router.replace('/dashboard')
  } catch (e) {
    submitError.value = e.message || '注册失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.reg-page {
  display: grid;
  grid-template-columns: minmax(320px, 36%) minmax(0, 1fr);
  min-height: 100vh;
  background: #f7f8f6;
}

.reg-brand {
  display: flex;
  flex-direction: column;
  padding: 38px 44px 30px;
  color: #fff;
  background: #0e564a;
}

.brand-top {
  display: flex;
  align-items: center;
  gap: 12px;
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}

.brand-text strong {
  font-size: 18px;
  font-weight: 700;
  letter-spacing: 0.02em;
}

.brand-text span {
  margin-top: 3px;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.66);
}

.brand-note {
  margin-top: clamp(48px, 16vh, 150px);
  max-width: 320px;
}

.brand-note p {
  font-size: 14.5px;
  line-height: 1.9;
  color: rgba(255, 255, 255, 0.86);
}

.brand-note .brand-demo {
  margin-top: 20px;
  padding-top: 20px;
  border-top: 1px solid rgba(255, 255, 255, 0.14);
  font-size: 13px;
  line-height: 1.85;
  color: rgba(255, 255, 255, 0.62);
}

.brand-foot {
  margin-top: auto;
  padding-top: 28px;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.45);
}

.reg-side {
  display: flex;
  align-items: flex-start;
  justify-content: center;
  padding: 44px 32px;
}

.reg-box {
  width: 100%;
  max-width: 440px;
}

.mobile-brand {
  display: none;
  align-items: center;
  gap: 10px;
  margin-bottom: 26px;
  font-size: 17px;
  font-weight: 700;
  color: var(--primary-deep);
}

.reg-box h2 {
  font-size: 28px;
  font-weight: 700;
  line-height: 1.3;
  letter-spacing: -0.01em;
  color: var(--ink);
}

.reg-sub {
  margin-top: 8px;
  font-size: 14px;
  color: var(--muted);
}

.reg-error {
  margin-top: 18px;
}

.reg-form {
  display: flex;
  flex-direction: column;
  gap: 15px;
  margin-top: 24px;
}

.reg-form .input {
  height: 44px;
  background: #fff;
}

.password-input {
  padding-right: 42px;
}

.pwd-toggle {
  position: absolute;
  right: 8px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 7px;
  color: var(--faint);
}

.pwd-toggle:hover {
  background: var(--surface-soft);
  color: var(--ink-2);
}

.form-divider {
  margin: 6px 0 -2px;
  padding-top: 14px;
  border-top: 1px dashed var(--line);
  font-size: 12px;
  color: var(--faint);
}

.field-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.submit-btn {
  margin-top: 4px;
}

.switch-line {
  margin-top: 16px;
  text-align: center;
  font-size: 13px;
  color: var(--muted);
}

.switch-link {
  margin-left: 4px;
  font-weight: 600;
  color: var(--primary);
}

.switch-link:hover {
  text-decoration: underline;
}

@media (max-width: 920px) {
  .reg-page {
    grid-template-columns: 1fr;
  }

  .reg-brand {
    display: none;
  }

  .mobile-brand {
    display: flex;
  }

  .reg-side {
    padding: 36px 22px;
  }
}

@media (max-width: 480px) {
  .field-row {
    grid-template-columns: 1fr;
  }
}
</style>
