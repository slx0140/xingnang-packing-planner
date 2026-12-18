<template>
  <div class="login-page">
    <section class="login-brand">
      <div class="brand-top">
        <BrandMark :size="38" inverse />
        <div class="brand-text">
          <strong>行囊清单</strong>
          <span>旅行行李规划与打包系统</span>
        </div>
      </div>

      <div class="brand-note">
        <p>登录后进入旅行工作台，查看进行中的行程、清单打包进度与行李总重。</p>
        <p class="brand-demo">
          普通用户 demo 下已有 3 段演示旅行：打包中的三亚 5 日、待生成清单的西安 4 日、已完成待复盘的成都 4 日。
        </p>
      </div>

      <p class="brand-foot">课程结课项目 · 行囊清单</p>
    </section>

    <section class="login-side">
      <div class="login-box">
        <div class="mobile-brand">
          <BrandMark :size="34" />
          <span>行囊清单</span>
        </div>

        <h2>登录</h2>
        <p class="login-sub">进入你的旅行工作台，继续准备下一次出发。</p>

        <div v-if="submitError" class="banner banner-danger login-error" role="alert">
          <CircleAlert :size="17" />
          <span>{{ submitError }}</span>
        </div>

        <form class="login-form" novalidate @submit.prevent="onSubmit">
          <div class="field">
            <label for="login-username">用户名</label>
            <div class="input-group">
              <User :size="17" class="prefix-icon" />
              <input
                id="login-username"
                v-model="form.username"
                class="input"
                :class="{ invalid: errors.username }"
                type="text"
                autocomplete="username"
                placeholder="请输入用户名"
                maxlength="30"
                @input="errors.username = ''"
              />
            </div>
            <span v-if="errors.username" class="error">{{ errors.username }}</span>
          </div>

          <div class="field">
            <label for="login-password">密码</label>
            <div class="input-group">
              <Lock :size="17" class="prefix-icon" />
              <input
                id="login-password"
                ref="pwdInput"
                v-model="form.password"
                class="input password-input"
                :class="{ invalid: errors.password }"
                :type="showPwd ? 'text' : 'password'"
                autocomplete="current-password"
                placeholder="请输入密码"
                maxlength="40"
                @input="errors.password = ''"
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

          <button type="submit" class="btn btn-primary btn-lg btn-block submit-btn" :disabled="loading">
            <LoaderCircle v-if="loading" :size="18" class="spin" />
            {{ loading ? '登录中…' : '登录' }}
          </button>
        </form>

        <p class="switch-line">
          还没有账号？
          <router-link to="/register" class="switch-link">注册新账号</router-link>
        </p>

        <div class="demo-box">
          <div class="demo-head">
            <span class="demo-title">课程演示账号</span>
            <span class="demo-hint">点击即可填入</span>
          </div>
          <button type="button" class="demo-row" @click="fillDemo('demo')">
            <span class="demo-role">
              <strong>普通用户</strong>
              <small>林晓 · 查看自己的旅行与清单</small>
            </span>
            <span class="demo-cred"><code>demo</code><i>/</i><code>123456</code></span>
            <span class="demo-fill">填入</span>
          </button>
          <button type="button" class="demo-row" @click="fillDemo('admin')">
            <span class="demo-role">
              <strong>管理员</strong>
              <small>周屿 · 额外维护公共物品库</small>
            </span>
            <span class="demo-cred"><code>admin</code><i>/</i><code>123456</code></span>
            <span class="demo-fill">填入</span>
          </button>
        </div>

        <p class="login-note">普通用户只能看到自己的旅行；管理员负责维护公共物品库与公共模板。</p>
      </div>
    </section>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  User, Lock, Eye, EyeOff, CircleAlert, LoaderCircle,
} from 'lucide-vue-next'
import BrandMark from '../components/BrandMark.vue'
import { authApi } from '../api'
import { useAuth } from '../store/auth'
import { toast } from '../store/toast'

const route = useRoute()
const router = useRouter()
const { setSession } = useAuth()

const form = reactive({ username: '', password: '' })
const errors = reactive({ username: '', password: '' })
const submitError = ref('')
const loading = ref(false)
const showPwd = ref(false)
const pwdInput = ref(null)

function validate() {
  errors.username = form.username.trim() ? '' : '请输入用户名'
  errors.password = form.password ? '' : '请输入密码'
  return !errors.username && !errors.password
}

function fillDemo(username) {
  form.username = username
  form.password = '123456'
  errors.username = ''
  errors.password = ''
  submitError.value = ''
  if (pwdInput.value) pwdInput.value.focus()
}

async function onSubmit() {
  if (loading.value) return
  submitError.value = ''
  if (!validate()) return
  loading.value = true
  try {
    const data = await authApi.login({ username: form.username.trim(), password: form.password })
    setSession(data.token, data.user)
    toast.success(`欢迎回来，${data.user.realName || data.user.username}`)
    let redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/dashboard'
    if (!redirect.startsWith('/') || redirect.startsWith('//') || redirect.startsWith('/login')) {
      redirect = '/dashboard'
    }
    router.replace(redirect)
  } catch (e) {
    submitError.value = e.message || '登录失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  display: grid;
  grid-template-columns: minmax(320px, 36%) minmax(0, 1fr);
  min-height: 100vh;
  background: #f7f8f6;
}

.login-brand {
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

.login-side {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px 32px;
}

.login-box {
  width: 100%;
  max-width: 392px;
}

.mobile-brand {
  display: none;
  align-items: center;
  gap: 10px;
  margin-bottom: 28px;
  font-size: 17px;
  font-weight: 700;
  color: var(--primary-deep);
}

.login-box h2 {
  font-size: 28px;
  font-weight: 700;
  line-height: 1.3;
  letter-spacing: -0.01em;
  color: var(--ink);
}

.login-sub {
  margin-top: 8px;
  font-size: 14px;
  color: var(--muted);
}

.login-error {
  margin-top: 18px;
}

.login-form {
  display: flex;
  flex-direction: column;
  gap: 17px;
  margin-top: 26px;
}

.login-form .input {
  height: 46px;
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

.submit-btn {
  margin-top: 6px;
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

.demo-box {
  margin-top: 26px;
  padding: 13px 14px 10px;
  border: 1px solid var(--line);
  border-radius: 13px;
  background: #fff;
}

.demo-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
  padding: 0 2px;
}

.demo-title {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ink-2);
}

.demo-hint {
  font-size: 11.5px;
  color: var(--faint);
}

.demo-row {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 9px 8px;
  margin: 0 -2px;
  border-radius: 8px;
  text-align: left;
  transition: background 0.15s ease;
}

.demo-row:hover {
  background: var(--primary-softer);
}

.demo-role {
  display: flex;
  flex-direction: column;
  min-width: 0;
  flex: 1 1 auto;
  line-height: 1.35;
}

.demo-role strong {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink);
}

.demo-role small {
  font-size: 11.5px;
  color: var(--faint);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.demo-cred {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
  font-size: 11.5px;
  color: var(--faint);
}

.demo-cred code {
  font-family: var(--mono);
  font-size: 12px;
  color: var(--ink-2);
  background: #f2f5f3;
  padding: 2px 5px;
  border-radius: 4px;
}

.demo-cred i {
  font-style: normal;
}

.demo-fill {
  flex-shrink: 0;
  margin-left: 4px;
  font-size: 12px;
  font-weight: 600;
  color: var(--primary);
}

.login-note {
  margin-top: 16px;
  font-size: 12px;
  line-height: 1.7;
  color: var(--faint);
}

@media (max-width: 920px) {
  .login-page {
    grid-template-columns: 1fr;
  }

  .login-brand {
    display: none;
  }

  .mobile-brand {
    display: flex;
  }

  .login-side {
    align-items: flex-start;
    padding: 44px 22px;
    background: #f7f8f6;
  }
}

@media (max-width: 480px) {
  .demo-cred {
    display: none;
  }
}
</style>
