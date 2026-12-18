<template>
  <div class="app-shell">
    <aside class="sidebar" :class="{ open: mobileOpen }">
      <div class="brand-row">
        <BrandMark :size="38" />
        <div class="brand-text">
          <strong>行囊清单</strong>
          <span>旅行行李规划</span>
        </div>
        <button type="button" class="sidebar-close" aria-label="关闭导航" @click="mobileOpen = false">
          <X :size="20" />
        </button>
      </div>

      <nav class="nav" aria-label="主导航">
        <p class="nav-label">工作区</p>
        <router-link
          v-for="item in navItems"
          :key="item.key"
          :to="item.to"
          class="nav-item"
          :class="{ active: activeNav === item.key }"
          @click="mobileOpen = false"
        >
          <component :is="item.icon" :size="19" :stroke-width="1.8" />
          <span>{{ item.label }}</span>
        </router-link>
      </nav>

      <div class="sidebar-tip">
        <p class="tip-title">出发前多看一眼</p>
        <p>液体单瓶不超过 100ml，充电宝随身携带、不托运。</p>
        <p class="tip-note">具体要求以所乘航空公司最新规定为准。</p>
      </div>

      <div class="sidebar-foot">
        <div class="user-card">
          <span class="avatar">{{ avatar }}</span>
          <router-link to="/account" class="user-meta" title="进入个人中心">
            <strong>{{ displayName }}</strong>
            <span>{{ roleLabel }} · @{{ state.user?.username }}</span>
          </router-link>
          <button type="button" class="logout-btn" title="退出登录" aria-label="退出登录" @click="handleLogout">
            <LogOut :size="18" />
          </button>
        </div>
      </div>
    </aside>

    <div v-if="mobileOpen" class="sidebar-mask" @click="mobileOpen = false"></div>

    <div class="main-area">
      <header class="topbar">
        <div class="topbar-left">
          <button type="button" class="menu-btn" aria-label="打开导航" @click="mobileOpen = true">
            <Menu :size="21" />
          </button>
          <span class="topbar-title">{{ topbarTitle }}</span>
        </div>
        <div class="topbar-right">
          <span class="today"><CalendarDays :size="16" />{{ today }}</span>
        </div>
      </header>

      <div class="main-content">
        <router-view v-slot="{ Component }">
          <Transition name="page" mode="out-in">
            <component :is="Component" :key="route.path" />
          </Transition>
        </router-view>
      </div>
    </div>

    <ConfirmHost />
    <ToastHost />
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  LayoutDashboard, Map, LibraryBig, Files, UserRound, LogOut, Menu, X, CalendarDays,
} from 'lucide-vue-next'
import BrandMark from './BrandMark.vue'
import ConfirmHost from './ConfirmHost.vue'
import ToastHost from './ToastHost.vue'
import { meApi } from '../api'
import { useAuth } from '../store/auth'
import { confirmDialog } from '../store/confirm'
import { avatarText, todayLabel } from '../utils/format'

const route = useRoute()
const router = useRouter()
const { state, clearSession, updateUser } = useAuth()

const mobileOpen = ref(false)
const today = todayLabel()

const navItems = [
  { key: 'dashboard', label: '工作台', to: '/dashboard', icon: LayoutDashboard },
  { key: 'trips', label: '我的旅行', to: '/trips', icon: Map },
  { key: 'items', label: '物品库', to: '/items', icon: LibraryBig },
  { key: 'templates', label: '模板与历史', to: '/templates', icon: Files },
  { key: 'account', label: '个人中心', to: '/account', icon: UserRound },
]

const activeNav = computed(() => {
  const path = route.path
  if (path.startsWith('/trips')) return 'trips'
  if (path.startsWith('/items')) return 'items'
  if (path.startsWith('/templates')) return 'templates'
  if (path.startsWith('/account')) return 'account'
  return 'dashboard'
})

const topbarTitle = computed(() => route.meta.topbar || route.meta.title || '工作台')
const displayName = computed(() => state.user?.realName || state.user?.username || '旅行者')
const avatar = computed(() => avatarText(displayName.value))
const roleLabel = computed(() => (state.user?.role === 'ADMIN' ? '管理员' : '普通用户'))

watch(
  () => route.fullPath,
  () => {
    mobileOpen.value = false
  }
)

onMounted(async () => {
  // 进入系统后用服务端最新资料校准本地登录态；401 由 axios 拦截器统一跳转登录
  try {
    const user = await meApi.get()
    updateUser(user)
  } catch (e) {
    // 网络异常时保留本地缓存的用户信息
  }
})

async function handleLogout() {
  const ok = await confirmDialog({
    title: '退出登录？',
    message: '退出后需要重新输入账号密码才能查看旅行清单。',
    confirmText: '退出登录',
  })
  if (!ok) return
  clearSession()
  router.push('/login')
}
</script>

<style scoped>
.app-shell {
  min-height: 100vh;
  background: var(--bg);
}

.sidebar {
  position: fixed;
  inset: 0 auto 0 0;
  z-index: 60;
  display: flex;
  flex-direction: column;
  width: 238px;
  padding: 22px 14px 16px;
  background: #fbfcfa;
  border-right: 1px solid var(--line);
}

.brand-row {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 2px 8px 24px;
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
  min-width: 0;
}

.brand-text strong {
  font-size: 17px;
  font-weight: 700;
  letter-spacing: 0.02em;
  color: var(--primary-deep);
}

.brand-text span {
  margin-top: 3px;
  font-size: 11.5px;
  color: var(--muted);
  letter-spacing: 0.06em;
}

.sidebar-close {
  display: none;
  margin-left: auto;
  width: 32px;
  height: 32px;
  align-items: center;
  justify-content: center;
  border-radius: 8px;
  color: var(--muted);
}

.nav {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.nav-label {
  padding: 0 12px 8px;
  font-size: 11.5px;
  font-weight: 600;
  color: var(--faint);
  letter-spacing: 0.1em;
}

.nav-item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 11px;
  height: 44px;
  padding: 0 12px;
  border-radius: 10px;
  color: var(--ink-2);
  font-size: 14px;
  font-weight: 500;
  transition: background 0.16s ease, color 0.16s ease;
}

.nav-item:hover {
  background: #f0f4f1;
  color: var(--ink);
}

.nav-item.active {
  background: var(--primary-soft);
  color: var(--primary);
  font-weight: 600;
}

.nav-item.active::before {
  content: '';
  position: absolute;
  left: 0;
  top: 12px;
  bottom: 12px;
  width: 3px;
  border-radius: 0 3px 3px 0;
  background: var(--primary);
}

.nav-item svg {
  flex-shrink: 0;
}

.nav-count {
  margin-left: auto;
  min-width: 22px;
  height: 20px;
  padding: 0 6px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 5px;
  background: rgba(14, 86, 74, 0.1);
  font-size: 11.5px;
  font-weight: 600;
}

.sidebar-tip {
  margin: auto 6px 16px;
  padding: 14px 14px 13px;
  border-radius: 12px;
  background: #f3f6f3;
  border: 1px solid #e8ede9;
  color: var(--muted);
  font-size: 12px;
  line-height: 1.65;
}

.tip-title {
  margin-bottom: 4px;
  color: var(--ink-2);
  font-weight: 600;
  font-size: 12.5px;
}

.tip-note {
  margin-top: 4px;
  color: var(--faint);
  font-size: 11.5px;
}

.sidebar-foot {
  padding-top: 14px;
  border-top: 1px solid var(--line);
}

.user-card {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 6px 6px 4px;
}

.avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: var(--primary-soft);
  color: var(--primary);
  font-size: 14px;
  font-weight: 700;
  flex-shrink: 0;
}

.user-meta {
  display: flex;
  flex-direction: column;
  min-width: 0;
  line-height: 1.35;
  color: inherit;
}

.user-meta:hover strong {
  color: var(--primary);
}

.user-meta strong {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-meta span {
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--faint);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.logout-btn {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 8px;
  color: var(--faint);
  flex-shrink: 0;
  transition: all 0.16s ease;
}

.logout-btn:hover {
  background: var(--danger-soft);
  color: var(--danger);
}

.main-area {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
  margin-left: 238px;
  min-width: 0;
}

.topbar {
  position: sticky;
  top: 0;
  z-index: 30;
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 60px;
  padding: 0 36px;
  background: var(--bg);
  border-bottom: 1px solid var(--line);
}

.topbar-left {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.topbar-title {
  font-size: 13.5px;
  font-weight: 500;
  color: var(--muted);
  letter-spacing: 0.01em;
}

.menu-btn {
  display: none;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  margin-left: -6px;
  border-radius: 9px;
  color: var(--ink);
}

.today {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 13px;
  color: var(--muted);
  white-space: nowrap;
}

.main-content {
  flex: 1 1 auto;
  min-width: 0;
}

.sidebar-mask {
  position: fixed;
  inset: 0;
  z-index: 55;
  background: rgba(9, 28, 24, 0.42);
}

@media (max-width: 980px) {
  .sidebar {
    transform: translateX(-100%);
    transition: transform 0.24s ease;
    box-shadow: 16px 0 40px rgba(10, 32, 27, 0.14);
    width: 256px;
  }

  .sidebar.open {
    transform: translateX(0);
  }

  .sidebar-close {
    display: inline-flex;
  }

  .main-area {
    margin-left: 0;
  }

  .menu-btn {
    display: inline-flex;
  }

  .topbar {
    padding: 0 22px;
  }
}

@media (max-width: 760px) {
  .topbar {
    padding: 0 16px;
  }
}
</style>
