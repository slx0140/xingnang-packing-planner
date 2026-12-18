<template>
  <div class="account-page">
    <div class="page-head">
      <div>
        <h1>个人中心</h1>
        <p class="sub">查看账号资料、更新联系方式，修改登录密码。</p>
      </div>
    </div>

    <div class="acc-layout">
      <aside class="acc-nav card">
        <div class="acc-user">
          <span class="acc-avatar">{{ avatar }}</span>
          <div class="acc-user-meta">
            <strong>{{ displayName }}</strong>
            <span>@{{ info?.username || state.user?.username }}</span>
          </div>
        </div>
        <nav class="acc-tabs" aria-label="个人中心导航">
          <button
            type="button"
            class="acc-tab"
            :class="{ active: tab === 'profile' }"
            :aria-current="tab === 'profile' ? 'page' : undefined"
            @click="tab = 'profile'"
          >
            <UserRound :size="18" />
            <span>基本信息</span>
          </button>
          <button
            type="button"
            class="acc-tab"
            :class="{ active: tab === 'password' }"
            :aria-current="tab === 'password' ? 'page' : undefined"
            @click="tab = 'password'"
          >
            <KeyRound :size="18" />
            <span>修改密码</span>
          </button>
          <button
            type="button"
            class="acc-tab"
            :class="{ active: tab === 'items' }"
            :aria-current="tab === 'items' ? 'page' : undefined"
            @click="tab = 'items'"
          >
            <Backpack :size="18" />
            <span>必带物品</span>
          </button>
        </nav>
        <p class="acc-nav-note">账号资料与必带物品仅自己可见，其他用户无法查看或修改。</p>
      </aside>

      <section class="acc-content card">
        <!-- 基本信息 -->
        <template v-if="tab === 'profile'">
          <div class="acc-head">
            <div>
              <h2>基本信息</h2>
              <p>用户名用于登录，不可修改；姓名、邮箱、手机号可以随时更新。</p>
            </div>
          </div>

          <div v-if="loadError" class="banner banner-danger acc-banner" role="alert">
            <CircleAlert :size="17" />
            <span>{{ loadError }}</span>
            <button type="button" class="link-btn banner-retry" @click="loadProfile">重新加载</button>
          </div>

          <div v-if="loadingProfile && !info" class="acc-skeleton" aria-label="正在加载个人信息">
            <div class="skeleton acc-sk-line"></div>
            <div class="skeleton acc-sk-line short"></div>
            <div class="skeleton acc-sk-line"></div>
            <div class="skeleton acc-sk-line"></div>
          </div>

          <template v-else>
            <dl v-if="info" class="meta-grid">
              <div>
                <dt>用户名</dt>
                <dd>{{ info.username }}</dd>
              </div>
              <div>
                <dt>账号角色</dt>
                <dd>{{ roleLabel }}</dd>
              </div>
              <div>
                <dt>注册时间</dt>
                <dd>{{ fmtDateFull(info.createdAt) || '—' }}</dd>
              </div>
            </dl>

            <div v-if="profileSuccess" class="banner banner-teal acc-banner" role="status">
              <CircleCheck :size="17" />
              <span>{{ profileSuccess }}</span>
            </div>
            <div v-if="profileError" class="banner banner-danger acc-banner" role="alert">
              <CircleAlert :size="17" />
              <span>{{ profileError }}</span>
            </div>

            <form class="acc-form" novalidate @submit.prevent="saveProfile">
              <div class="field">
                <label for="acc-realname">姓名</label>
                <div class="input-group">
                  <UserRound :size="17" class="prefix-icon" />
                  <input
                    id="acc-realname"
                    v-model="profile.realName"
                    class="input"
                    :class="{ invalid: profileErrors.realName }"
                    type="text"
                    autocomplete="name"
                    placeholder="怎么称呼你"
                    maxlength="20"
                    :disabled="savingProfile"
                    @input="profileErrors.realName = ''; profileSuccess = ''"
                  />
                </div>
                <span v-if="profileErrors.realName" class="error">{{ profileErrors.realName }}</span>
              </div>

              <div class="field">
                <label for="acc-email">邮箱</label>
                <div class="input-group">
                  <Mail :size="17" class="prefix-icon" />
                  <input
                    id="acc-email"
                    v-model="profile.email"
                    class="input"
                    :class="{ invalid: profileErrors.email }"
                    type="email"
                    autocomplete="email"
                    placeholder="用于接收通知（选填）"
                    maxlength="100"
                    :disabled="savingProfile"
                    @input="profileErrors.email = ''; profileSuccess = ''"
                  />
                </div>
                <span v-if="profileErrors.email" class="error">{{ profileErrors.email }}</span>
              </div>

              <div class="field">
                <label for="acc-phone">手机号</label>
                <div class="input-group">
                  <Phone :size="17" class="prefix-icon" />
                  <input
                    id="acc-phone"
                    v-model="profile.phone"
                    class="input"
                    :class="{ invalid: profileErrors.phone }"
                    type="tel"
                    autocomplete="tel"
                    placeholder="11 位手机号（选填）"
                    maxlength="11"
                    :disabled="savingProfile"
                    @input="profileErrors.phone = ''; profileSuccess = ''"
                  />
                </div>
                <span v-if="profileErrors.phone" class="error">{{ profileErrors.phone }}</span>
              </div>

              <div class="acc-actions">
                <button type="submit" class="btn btn-primary" :disabled="savingProfile || loadingProfile">
                  <LoaderCircle v-if="savingProfile" :size="16" class="spin" />
                  <Save v-else :size="16" />
                  {{ savingProfile ? '保存中…' : '保存修改' }}
                </button>
                <button type="button" class="btn btn-secondary" :disabled="savingProfile" @click="resetProfile">
                  <RotateCcw :size="16" />
                  重置
                </button>
              </div>
            </form>
          </template>
        </template>

        <!-- 修改密码 -->
        <template v-else-if="tab === 'password'">
          <div class="acc-head">
            <div>
              <h2>修改密码</h2>
              <p>需要先验证原密码；新密码长度为 6-20 位，保存后下次登录请使用新密码。</p>
            </div>
          </div>

          <div v-if="pwdSuccess" class="banner banner-teal acc-banner" role="status">
            <CircleCheck :size="17" />
            <span>{{ pwdSuccess }}</span>
          </div>
          <div v-if="pwdError" class="banner banner-danger acc-banner" role="alert">
            <CircleAlert :size="17" />
            <span>{{ pwdError }}</span>
          </div>

          <form class="acc-form" novalidate @submit.prevent="savePassword">
            <div class="field">
              <div class="label-row">
                <label for="acc-old-pwd">原密码</label>
                <button type="button" class="link-btn" @click="showPwd = !showPwd">
                  {{ showPwd ? '隐藏密码' : '显示密码' }}
                </button>
              </div>
              <div class="input-group">
                <Lock :size="17" class="prefix-icon" />
                <input
                  id="acc-old-pwd"
                  v-model="pwd.oldPassword"
                  class="input"
                  :class="{ invalid: pwdErrors.oldPassword }"
                  :type="showPwd ? 'text' : 'password'"
                  autocomplete="current-password"
                  placeholder="请输入当前使用的密码"
                  maxlength="20"
                  :disabled="savingPwd"
                  @input="pwdErrors.oldPassword = ''; pwdSuccess = ''"
                />
              </div>
              <span v-if="pwdErrors.oldPassword" class="error">{{ pwdErrors.oldPassword }}</span>
            </div>

            <div class="field">
              <label for="acc-new-pwd">新密码</label>
              <div class="input-group">
                <KeyRound :size="17" class="prefix-icon" />
                <input
                  id="acc-new-pwd"
                  v-model="pwd.newPassword"
                  class="input"
                  :class="{ invalid: pwdErrors.newPassword }"
                  :type="showPwd ? 'text' : 'password'"
                  autocomplete="new-password"
                  placeholder="6-20 位新密码"
                  maxlength="20"
                  :disabled="savingPwd"
                  @input="onNewPasswordInput"
                />
              </div>
              <span v-if="pwdErrors.newPassword" class="error">{{ pwdErrors.newPassword }}</span>
            </div>

            <div class="field">
              <label for="acc-confirm-pwd">确认新密码</label>
              <div class="input-group">
                <KeyRound :size="17" class="prefix-icon" />
                <input
                  id="acc-confirm-pwd"
                  v-model="pwd.confirmPassword"
                  class="input"
                  :class="{ invalid: pwdErrors.confirmPassword }"
                  :type="showPwd ? 'text' : 'password'"
                  autocomplete="new-password"
                  placeholder="再输入一次新密码"
                  maxlength="20"
                  :disabled="savingPwd"
                  @input="pwdErrors.confirmPassword = ''; pwdSuccess = ''"
                />
              </div>
              <span v-if="pwdErrors.confirmPassword" class="error">{{ pwdErrors.confirmPassword }}</span>
            </div>

            <div class="acc-actions">
              <button type="submit" class="btn btn-primary" :disabled="savingPwd">
                <LoaderCircle v-if="savingPwd" :size="16" class="spin" />
                <ShieldCheck v-else :size="16" />
                {{ savingPwd ? '保存中…' : '保存新密码' }}
              </button>
              <button type="button" class="btn btn-secondary" :disabled="savingPwd" @click="resetPasswordForm">
                清空
              </button>
            </div>
          </form>
        </template>

        <!-- 我的必带物品 -->
        <UserItemsPanel v-else-if="tab === 'items'" />
      </section>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import {
  UserRound, KeyRound, Backpack, Lock, Mail, Phone, Save, RotateCcw, ShieldCheck,
  CircleAlert, CircleCheck, LoaderCircle,
} from 'lucide-vue-next'
import UserItemsPanel from '../components/UserItemsPanel.vue'
import { meApi } from '../api'
import { useAuth } from '../store/auth'
import { toast } from '../store/toast'
import { avatarText, fmtDateFull } from '../utils/format'

const { state, updateUser } = useAuth()

const tab = ref('profile')

/* ---------- 基本信息 ---------- */
const info = ref(null)
const loadingProfile = ref(false)
const loadError = ref('')
const savingProfile = ref(false)
const profileError = ref('')
const profileSuccess = ref('')
const profile = reactive({ realName: '', email: '', phone: '' })
const profileErrors = reactive({ realName: '', email: '', phone: '' })

const EMAIL_RE = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/
const PHONE_RE = /^1[3-9]\d{9}$/

const displayName = computed(() => info.value?.realName || state.user?.realName || state.user?.username || '旅行者')
const avatar = computed(() => avatarText(displayName.value))
const roleLabel = computed(() => ((info.value?.role || state.user?.role) === 'ADMIN' ? '管理员' : '普通用户'))

function applyInfo(user) {
  info.value = user
  profile.realName = user.realName || ''
  profile.email = user.email || ''
  profile.phone = user.phone || ''
}

async function loadProfile() {
  loadingProfile.value = true
  loadError.value = ''
  try {
    const user = await meApi.get()
    applyInfo(user)
    updateUser(user)
  } catch (e) {
    loadError.value = e.message || '个人信息加载失败，请稍后重试'
  } finally {
    loadingProfile.value = false
  }
}

function resetProfile() {
  if (!info.value) return
  profile.realName = info.value.realName || ''
  profile.email = info.value.email || ''
  profile.phone = info.value.phone || ''
  profileErrors.realName = ''
  profileErrors.email = ''
  profileErrors.phone = ''
  profileError.value = ''
  profileSuccess.value = ''
}

function validateProfile() {
  const name = profile.realName.trim()
  profileErrors.realName = !name ? '请输入姓名' : name.length > 20 ? '姓名不能超过 20 个字' : ''
  const email = profile.email.trim()
  profileErrors.email = email && !EMAIL_RE.test(email) ? '邮箱格式不正确' : ''
  const phone = profile.phone.trim()
  profileErrors.phone = phone && !PHONE_RE.test(phone) ? '手机号格式不正确' : ''
  return !profileErrors.realName && !profileErrors.email && !profileErrors.phone
}

async function saveProfile() {
  if (savingProfile.value) return
  profileError.value = ''
  profileSuccess.value = ''
  if (!validateProfile()) return
  savingProfile.value = true
  try {
    const user = await meApi.update({
      realName: profile.realName.trim(),
      email: profile.email.trim(),
      phone: profile.phone.trim(),
    })
    applyInfo(user)
    updateUser(user)
    profileSuccess.value = '个人信息已保存'
    toast.success('个人信息已保存')
  } catch (e) {
    profileError.value = e.message || '保存失败，请稍后重试'
  } finally {
    savingProfile.value = false
  }
}

/* ---------- 修改密码 ---------- */
const pwd = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
const pwdErrors = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
const savingPwd = ref(false)
const pwdError = ref('')
const pwdSuccess = ref('')
const showPwd = ref(false)

function resetPasswordForm() {
  pwd.oldPassword = ''
  pwd.newPassword = ''
  pwd.confirmPassword = ''
  pwdErrors.oldPassword = ''
  pwdErrors.newPassword = ''
  pwdErrors.confirmPassword = ''
  pwdError.value = ''
}

function onNewPasswordInput() {
  pwdErrors.newPassword = ''
  pwdSuccess.value = ''
  if (pwd.confirmPassword) checkPwdConfirm()
}

function checkPwdConfirm() {
  if (!pwd.confirmPassword) {
    pwdErrors.confirmPassword = '请再次输入新密码'
  } else if (pwd.confirmPassword !== pwd.newPassword) {
    pwdErrors.confirmPassword = '两次输入的新密码不一致'
  } else {
    pwdErrors.confirmPassword = ''
  }
}

function validatePassword() {
  pwdErrors.oldPassword = pwd.oldPassword ? '' : '请输入原密码'
  if (!pwd.newPassword) {
    pwdErrors.newPassword = '请输入新密码'
  } else if (pwd.newPassword.length < 6 || pwd.newPassword.length > 20) {
    pwdErrors.newPassword = '新密码长度需为 6-20 位'
  } else if (pwd.newPassword === pwd.oldPassword) {
    pwdErrors.newPassword = '新密码不能与原密码相同'
  } else {
    pwdErrors.newPassword = ''
  }
  checkPwdConfirm()
  return !pwdErrors.oldPassword && !pwdErrors.newPassword && !pwdErrors.confirmPassword
}

async function savePassword() {
  if (savingPwd.value) return
  pwdError.value = ''
  pwdSuccess.value = ''
  if (!validatePassword()) return
  savingPwd.value = true
  try {
    await meApi.changePassword({
      oldPassword: pwd.oldPassword,
      newPassword: pwd.newPassword,
      confirmPassword: pwd.confirmPassword,
    })
    resetPasswordForm()
    pwdSuccess.value = '密码已修改，下次登录请使用新密码'
    toast.success('密码修改成功')
  } catch (e) {
    pwdError.value = e.message || '密码修改失败，请稍后重试'
  } finally {
    savingPwd.value = false
  }
}

onMounted(loadProfile)
</script>

<style scoped>
.account-page {
  padding: 30px 36px 60px;
  max-width: 1180px;
}

.acc-layout {
  display: grid;
  grid-template-columns: 232px minmax(0, 1fr);
  gap: 22px;
  align-items: start;
  margin-top: 22px;
}

.acc-nav {
  padding: 18px 12px 14px;
  position: sticky;
  top: 82px;
}

.acc-user {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 8px 14px;
  border-bottom: 1px solid var(--line);
}

.acc-avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  border-radius: 11px;
  background: var(--primary-soft);
  color: var(--primary);
  font-size: 15px;
  font-weight: 700;
  flex-shrink: 0;
}

.acc-user-meta {
  display: flex;
  flex-direction: column;
  min-width: 0;
  line-height: 1.35;
}

.acc-user-meta strong {
  font-size: 14px;
  font-weight: 600;
  color: var(--ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.acc-user-meta span {
  margin-top: 2px;
  font-size: 12px;
  color: var(--faint);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.acc-tabs {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 12px 0 4px;
}

.acc-tab {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  height: 42px;
  padding: 0 12px;
  border-radius: 9px;
  font-size: 14px;
  font-weight: 500;
  color: var(--ink-2);
  text-align: left;
  transition: background 0.15s ease, color 0.15s ease;
}

.acc-tab:hover {
  background: #f0f4f1;
  color: var(--ink);
}

.acc-tab.active {
  background: var(--primary-soft);
  color: var(--primary);
  font-weight: 600;
}

.acc-tab.active::before {
  content: '';
  position: absolute;
  left: 0;
  top: 11px;
  bottom: 11px;
  width: 3px;
  border-radius: 0 3px 3px 0;
  background: var(--primary);
}

.acc-nav-note {
  margin: 8px 8px 0;
  padding-top: 12px;
  border-top: 1px solid var(--line);
  font-size: 12px;
  line-height: 1.7;
  color: var(--faint);
}

.acc-content {
  padding: 26px 28px 28px;
  min-width: 0;
}

.acc-head h2 {
  font-size: 18px;
  font-weight: 700;
  color: var(--ink);
}

.acc-head p {
  margin-top: 5px;
  font-size: 13px;
  line-height: 1.7;
  color: var(--muted);
}

.acc-banner {
  margin-top: 18px;
}

.banner-retry {
  margin-left: auto;
  flex-shrink: 0;
}

.meta-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 1px;
  margin: 20px 0 4px;
  border: 1px solid var(--line);
  border-radius: 12px;
  background: var(--line);
  overflow: hidden;
}

.meta-grid > div {
  padding: 12px 16px;
  background: var(--surface-soft);
}

.meta-grid dt {
  font-size: 12px;
  color: var(--faint);
}

.meta-grid dd {
  margin: 4px 0 0;
  font-size: 14px;
  font-weight: 600;
  color: var(--ink);
  word-break: break-all;
}

.acc-form {
  display: flex;
  flex-direction: column;
  gap: 17px;
  max-width: 460px;
  margin-top: 22px;
}

.acc-form .input {
  height: 44px;
}

.label-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.label-row .link-btn {
  font-size: 12px;
}

.acc-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 4px;
}

.acc-skeleton {
  display: flex;
  flex-direction: column;
  gap: 14px;
  margin-top: 24px;
}

.acc-sk-line {
  height: 44px;
  border-radius: 10px;
}

.acc-sk-line.short {
  width: 62%;
}

@media (max-width: 860px) {
  .account-page {
    padding: 22px 18px 50px;
  }

  .acc-layout {
    grid-template-columns: 1fr;
  }

  .acc-nav {
    position: static;
    padding: 14px 14px 12px;
  }

  .acc-tabs {
    flex-direction: row;
    padding: 12px 0 0;
    gap: 4px;
  }

  .acc-tab {
    flex: 1;
    justify-content: center;
    gap: 7px;
    height: 40px;
    padding: 0 6px;
    font-size: 13px;
    white-space: nowrap;
  }

  .acc-tab.active::before {
    display: none;
  }

  .acc-nav-note {
    display: none;
  }

  .acc-content {
    padding: 20px 18px 22px;
  }

  .meta-grid {
    grid-template-columns: 1fr;
  }
}
</style>
