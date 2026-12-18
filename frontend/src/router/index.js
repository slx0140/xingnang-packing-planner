import { createRouter, createWebHistory } from 'vue-router'
import { getToken } from '../store/auth'

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/LoginView.vue'),
    meta: { public: true, title: '登录' },
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('../views/RegisterView.vue'),
    meta: { public: true, title: '注册' },
  },
  {
    path: '/',
    component: () => import('../components/AppLayout.vue'),
    children: [
      { path: '', redirect: '/dashboard' },
      {
        path: 'dashboard',
        name: 'dashboard',
        component: () => import('../views/DashboardView.vue'),
        meta: { title: '工作台', topbar: '工作台' },
      },
      {
        path: 'trips',
        name: 'trips',
        component: () => import('../views/TripsView.vue'),
        meta: { title: '我的旅行', topbar: '我的旅行' },
      },
      {
        path: 'trips/new',
        name: 'trip-create',
        component: () => import('../views/TripFormView.vue'),
        meta: { title: '新建旅行', topbar: '我的旅行 / 新建旅行' },
      },
      {
        path: 'trips/:id/edit',
        name: 'trip-edit',
        component: () => import('../views/TripFormView.vue'),
        meta: { title: '编辑旅行', topbar: '我的旅行 / 编辑旅行' },
      },
      {
        path: 'trips/:id/preview',
        name: 'trip-preview',
        component: () => import('../views/TripPreviewView.vue'),
        meta: { title: '清单预览', topbar: '我的旅行 / 清单预览' },
      },
      {
        path: 'trips/:id/review',
        name: 'trip-review',
        component: () => import('../views/ReviewView.vue'),
        meta: { title: '旅行复盘', topbar: '我的旅行 / 复盘' },
      },
      {
        path: 'trips/:id',
        name: 'trip-workspace',
        component: () => import('../views/TripWorkspaceView.vue'),
        meta: { title: '清单工作台', topbar: '我的旅行 / 清单工作台' },
      },
      {
        path: 'items',
        name: 'items',
        component: () => import('../views/ItemsView.vue'),
        meta: { title: '物品库', topbar: '公共物品库' },
      },
      {
        path: 'templates',
        name: 'templates',
        component: () => import('../views/TemplatesView.vue'),
        meta: { title: '模板与历史', topbar: '模板与历史' },
      },
      {
        path: 'account',
        name: 'account',
        component: () => import('../views/AccountView.vue'),
        meta: { title: '个人中心', topbar: '个人中心' },
      },
      {
        path: ':pathMatch(.*)*',
        name: 'not-found',
        component: () => import('../views/NotFoundView.vue'),
        meta: { title: '页面不存在', topbar: '页面不存在' },
      },
    ],
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) return savedPosition
    return { top: 0 }
  },
})

router.beforeEach((to) => {
  const token = getToken()
  if (to.meta.public) {
    if (token && (to.path === '/login' || to.path === '/register')) return '/dashboard'
    return true
  }
  if (!token) {
    return { path: '/login', query: to.fullPath && to.fullPath !== '/dashboard' ? { redirect: to.fullPath } : {} }
  }
  return true
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · 行囊清单` : '行囊清单'
})

export default router
