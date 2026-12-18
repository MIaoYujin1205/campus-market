import { defineStore } from 'pinia'

import http, { fetchCsrf } from '@/api/http'

/**
 * 全局登录状态。Session 存在 HttpOnly Cookie 中，前端拿不到 JSESSIONID；
 * 这里只保存后端返回的用户资料，用于导航显示和路由守卫。
 */
export const useAuthStore = defineStore('auth', {
  state: () => ({
    user: null,
    initialized: false,
  }),

  getters: {
    isLoggedIn: (state) => Boolean(state.user),
    isAdmin: (state) => state.user?.role === 'ADMIN',
  },

  actions: {
    async bootstrap() {
      if (this.initialized) {
        return
      }
      try {
        await fetchCsrf()
        this.user = await http.get('/auth/me')
      } catch {
        // 未登录（或后端不可用）时保持未认证状态，由页面自行提示。
        this.user = null
      } finally {
        this.initialized = true
      }
    },

    async login(payload) {
      // GET /auth/csrf 会确保匿名会话和 XSRF-TOKEN Cookie 已存在；
      // 这样即使应用启动时后端尚未就绪，登录也不会因缺少 CSRF 令牌而失败。
      await fetchCsrf()
      this.user = await http.post('/auth/login', payload)
      this.initialized = true
      return this.user
    },

    async register(payload) {
      await fetchCsrf()
      return http.post('/auth/register', payload)
    },

    async logout() {
      try {
        await fetchCsrf()
        await http.post('/auth/logout')
      } finally {
        this.user = null
      }
    },

    setUser(user) {
      this.user = user
    },
  },
})
