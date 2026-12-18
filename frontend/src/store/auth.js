import { computed } from 'vue'
import { defineStore } from 'pinia'

const TOKEN_KEY = 'xingnang_token'
const USER_KEY = 'xingnang_user'

function readUser() {
  try {
    const raw = localStorage.getItem(USER_KEY)
    return raw ? JSON.parse(raw) : null
  } catch (e) {
    return null
  }
}

/**
 * 登录态（Pinia）：token 与用户信息持久化到 localStorage，刷新页面后自动恢复。
 */
export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem(TOKEN_KEY) || '',
    user: readUser(),
  }),
  getters: {
    isLoggedIn: (state) => Boolean(state.token),
    isAdmin: (state) => Boolean(state.user && state.user.role === 'ADMIN'),
  },
  actions: {
    setSession(token, user) {
      this.token = token
      this.user = user
      localStorage.setItem(TOKEN_KEY, token)
      localStorage.setItem(USER_KEY, JSON.stringify(user))
    },
    updateUser(user) {
      this.user = user
      localStorage.setItem(USER_KEY, JSON.stringify(user))
    },
    clearSession() {
      this.token = ''
      this.user = null
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
    },
  },
})

export function getToken() {
  return useAuthStore().token
}

export function setSession(token, user) {
  useAuthStore().setSession(token, user)
}

export function updateUser(user) {
  useAuthStore().updateUser(user)
}

export function clearSession() {
  useAuthStore().clearSession()
}

/** 兼容已有页面的调用方式：返回 { state, isAdmin, setSession, updateUser, clearSession } */
export function useAuth() {
  const store = useAuthStore()
  return {
    state: store,
    isAdmin: computed(() => store.isAdmin),
    setSession: store.setSession,
    updateUser: store.updateUser,
    clearSession: store.clearSession,
  }
}
