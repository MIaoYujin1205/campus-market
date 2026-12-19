import { createRouter, createWebHistory } from 'vue-router'

import { useAuthStore } from '@/stores/auth'
import { resolveNavigation } from '@/utils/access'

const routes = [
  {
    path: '/',
    name: 'home',
    component: () => import('@/views/HomeView.vue'),
    meta: { title: '首页' },
  },
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { title: '登录', guestOnly: true },
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/RegisterView.vue'),
    meta: { title: '注册', guestOnly: true },
  },
  {
    path: '/items',
    name: 'item-list',
    component: () => import('@/views/ItemListView.vue'),
    meta: { title: '商品广场' },
  },
  {
    path: '/items/new',
    name: 'item-new',
    component: () => import('@/views/ItemEditView.vue'),
    meta: { title: '发布商品', requiresAuth: true },
  },
  {
    path: '/items/:id/edit',
    name: 'item-edit',
    component: () => import('@/views/ItemEditView.vue'),
    meta: { title: '编辑商品', requiresAuth: true },
  },
  {
    path: '/items/:id',
    name: 'item-detail',
    component: () => import('@/views/ItemDetailView.vue'),
    meta: { title: '商品详情' },
  },
  {
    path: '/my-items',
    name: 'my-items',
    component: () => import('@/views/MyItemsView.vue'),
    meta: { title: '我的商品', requiresAuth: true },
  },
  {
    path: '/points',
    name: 'points',
    component: () => import('@/views/PointsView.vue'),
    meta: { title: '积分账户', requiresAuth: true },
  },
  {
    path: '/orders',
    name: 'orders',
    component: () => import('@/views/OrdersView.vue'),
    meta: { title: '我的订单', requiresAuth: true },
  },
  {
    path: '/notifications',
    name: 'notifications',
    component: () => import('@/views/NotificationsView.vue'),
    meta: { title: '消息通知', requiresAuth: true },
  },
  {
    path: '/credit',
    name: 'credit',
    component: () => import('@/views/CreditView.vue'),
    meta: { title: '信用记录', requiresAuth: true },
  },
  {
    path: '/users/:id',
    name: 'user-public',
    component: () => import('@/views/UserPublicView.vue'),
    meta: { title: '用户主页' },
  },
  {
    path: '/reports/new',
    name: 'report-new',
    component: () => import('@/views/ReportCreateView.vue'),
    meta: { title: '提交举报', requiresAuth: true },
  },
  {
    path: '/profile',
    name: 'profile',
    component: () => import('@/views/ProfileView.vue'),
    meta: { title: '个人中心', requiresAuth: true },
  },
  {
    path: '/campus-verify',
    name: 'campus-verify',
    component: () => import('@/views/CampusVerifyView.vue'),
    meta: { title: '校园认证', requiresAuth: true },
  },
  {
    path: '/admin',
    name: 'admin-dashboard',
    component: () => import('@/views/AdminDashboardView.vue'),
    meta: { title: '管理后台', requiresAuth: true, requiresAdmin: true },
  },
  {
    path: '/admin/reports',
    name: 'admin-reports',
    component: () => import('@/views/AdminReportsView.vue'),
    meta: { title: '举报处理', requiresAuth: true, requiresAdmin: true },
  },
  {
    path: '/admin/users',
    name: 'admin-users',
    component: () => import('@/views/AdminUsersView.vue'),
    meta: { title: '用户管理', requiresAuth: true, requiresAdmin: true },
  },
  {
    path: '/admin/items',
    name: 'admin-items',
    component: () => import('@/views/AdminItemsView.vue'),
    meta: { title: '商品审核', requiresAuth: true, requiresAdmin: true },
  },
  {
    path: '/admin/points',
    name: 'admin-points',
    component: () => import('@/views/AdminPointsView.vue'),
    meta: { title: '积分审核', requiresAuth: true, requiresAdmin: true },
  },
  {
    path: '/admin/orders',
    name: 'admin-orders',
    component: () => import('@/views/AdminOrdersView.vue'),
    meta: { title: '订单管理', requiresAuth: true, requiresAdmin: true },
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('@/views/NotFoundView.vue'),
    meta: { title: '页面不存在' },
  },
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
  scrollBehavior() {
    return { top: 0 }
  },
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()

  if (!auth.initialized) {
    await auth.bootstrap()
  }

  return resolveNavigation(to, auth)
})

router.afterEach((to) => {
  document.title = `${to.meta.title ?? '校园集市'} · 校园集市（演示）`
})

export default router
