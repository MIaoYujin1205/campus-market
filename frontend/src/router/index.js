import { createRouter, createWebHistory } from 'vue-router'

import { useAuthStore } from '@/stores/auth'
import AdminOrdersView from '@/views/AdminOrdersView.vue'
import AdminItemsView from '@/views/AdminItemsView.vue'
import AdminPointsView from '@/views/AdminPointsView.vue'
import AdminUsersView from '@/views/AdminUsersView.vue'
import CampusVerifyView from '@/views/CampusVerifyView.vue'
import HomeView from '@/views/HomeView.vue'
import ItemDetailView from '@/views/ItemDetailView.vue'
import ItemEditView from '@/views/ItemEditView.vue'
import ItemListView from '@/views/ItemListView.vue'
import LoginView from '@/views/LoginView.vue'
import MyItemsView from '@/views/MyItemsView.vue'
import NotFoundView from '@/views/NotFoundView.vue'
import OrdersView from '@/views/OrdersView.vue'
import PointsView from '@/views/PointsView.vue'
import ProfileView from '@/views/ProfileView.vue'
import RegisterView from '@/views/RegisterView.vue'

const routes = [
  {
    path: '/',
    name: 'home',
    component: HomeView,
    meta: { title: '首页' },
  },
  {
    path: '/login',
    name: 'login',
    component: LoginView,
    meta: { title: '登录', guestOnly: true },
  },
  {
    path: '/register',
    name: 'register',
    component: RegisterView,
    meta: { title: '注册', guestOnly: true },
  },
  {
    path: '/items',
    name: 'item-list',
    component: ItemListView,
    meta: { title: '商品广场' },
  },
  {
    path: '/items/new',
    name: 'item-new',
    component: ItemEditView,
    meta: { title: '发布商品', requiresAuth: true },
  },
  {
    path: '/items/:id/edit',
    name: 'item-edit',
    component: ItemEditView,
    meta: { title: '编辑商品', requiresAuth: true },
  },
  {
    path: '/items/:id',
    name: 'item-detail',
    component: ItemDetailView,
    meta: { title: '商品详情' },
  },
  {
    path: '/my-items',
    name: 'my-items',
    component: MyItemsView,
    meta: { title: '我的商品', requiresAuth: true },
  },
  {
    path: '/points',
    name: 'points',
    component: PointsView,
    meta: { title: '积分账户', requiresAuth: true },
  },
  {
    path: '/orders',
    name: 'orders',
    component: OrdersView,
    meta: { title: '我的订单', requiresAuth: true },
  },
  {
    path: '/profile',
    name: 'profile',
    component: ProfileView,
    meta: { title: '个人中心', requiresAuth: true },
  },
  {
    path: '/campus-verify',
    name: 'campus-verify',
    component: CampusVerifyView,
    meta: { title: '校园认证', requiresAuth: true },
  },
  {
    path: '/admin/users',
    name: 'admin-users',
    component: AdminUsersView,
    meta: { title: '用户管理', requiresAuth: true, requiresAdmin: true },
  },
  {
    path: '/admin/items',
    name: 'admin-items',
    component: AdminItemsView,
    meta: { title: '商品审核', requiresAuth: true, requiresAdmin: true },
  },
  {
    path: '/admin/points',
    name: 'admin-points',
    component: AdminPointsView,
    meta: { title: '积分审核', requiresAuth: true, requiresAdmin: true },
  },
  {
    path: '/admin/orders',
    name: 'admin-orders',
    component: AdminOrdersView,
    meta: { title: '订单管理', requiresAuth: true, requiresAdmin: true },
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: NotFoundView,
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

  if (to.meta.requiresAuth && !auth.isLoggedIn) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (to.meta.requiresAdmin && !auth.isAdmin) {
    return { name: 'home' }
  }
  if (to.meta.guestOnly && auth.isLoggedIn) {
    return { name: 'home' }
  }
  return true
})

router.afterEach((to) => {
  document.title = `${to.meta.title ?? '校园集市'} · 校园集市（演示）`
})

export default router
