<script setup>
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'

import { useAuthStore } from '@/stores/auth'
import { useNotificationStore } from '@/stores/notifications'

const auth = useAuthStore()
const notifications = useNotificationStore()
const router = useRouter()
const route = useRoute()
const menu = ref(null)

function closeMenu() {
  if (menu.value) menu.value.open = false
}

watch(() => route.fullPath, closeMenu)

watch(
  () => [auth.isLoggedIn, route.fullPath],
  ([loggedIn]) => {
    if (loggedIn) {
      notifications.refreshUnreadCount()
    } else {
      notifications.reset()
    }
  },
  { immediate: true },
)

async function handleLogout() {
  try {
    await auth.logout()
    ElMessage.success('已退出登录')
  } catch (error) {
    ElMessage.warning(error.message)
  } finally {
    router.push('/')
  }
}
</script>

<template>
  <div class="app-shell">
    <header class="market-header">
      <div class="market-bar">
        <router-link class="market-brand" to="/" aria-label="校园集市首页">
          <img src="/favicon.svg" alt="" width="38" height="38" />
          校园集市
        </router-link>
        <nav class="market-nav" aria-label="主导航">
          <router-link to="/">首页</router-link>
          <router-link to="/items">商品广场</router-link>
          <router-link to="/orders">我的订单</router-link>
          <router-link to="/points">积分账户</router-link>
          <router-link v-if="auth.isAdmin" to="/admin">管理后台</router-link>
        </nav>
        <div class="market-tools">
          <template v-if="auth.isLoggedIn">
            <router-link class="header-notify" to="/notifications" aria-label="查看消息通知" title="消息通知">
              <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                <path d="M5 10a7 7 0 1 1 14 0c0 5 2 5 2 7H3c0-2 2-2 2-7M10 20q2 3 4 0"/>
              </svg>
              <span v-if="notifications.unreadCount > 0" class="header-notify-badge">
                {{ notifications.unreadCount > 99 ? '99+' : notifications.unreadCount }}
              </span>
            </router-link>
            <details ref="menu" class="user-popover" @keydown.esc="closeMenu"
              @focusout="!$event.currentTarget.contains($event.relatedTarget) && closeMenu()">
              <summary aria-label="账户菜单">
                <span>{{ Array.from(auth.user.nickname)[0] }}</span>
                <strong>{{ auth.user.nickname }}</strong>
                <svg width="14" height="14" viewBox="0 0 16 16" aria-hidden="true">
                  <path d="M3 6l5 5 5-5" fill="none" stroke="currentColor" stroke-width="1.8"/>
                </svg>
              </summary>
              <div class="user-panel" @click="closeMenu">
                <router-link to="/profile">个人中心</router-link>
                <router-link to="/my-items">我的商品</router-link>
                <router-link to="/campus-verify">校园认证</router-link>
                <router-link to="/credit">信用记录</router-link>
                <button type="button" @click="handleLogout">退出登录</button>
              </div>
            </details>
          </template>
          <template v-else>
            <router-link to="/login">登录</router-link>
            <router-link class="signup-link" to="/register">注册</router-link>
          </template>
          <router-link class="publish-link" to="/items/new">
            <svg width="18" height="18" viewBox="0 0 18 18" aria-hidden="true">
              <path d="M9 2v14M2 9h14" stroke="currentColor" stroke-linecap="round" stroke-width="2"/>
            </svg>
            发布闲置
          </router-link>
        </div>
      </div>
    </header>
    <main class="page-container" @click="closeMenu">
      <router-view />
    </main>
    <footer class="market-footer">
      <div>
        <strong>校园集市</strong>
        <span>公开体验环境 · 仅使用模拟积分，不涉及真实支付。请勿填写真实个人信息。</span>
      </div>
      <router-link to="/items">浏览商品 ↗</router-link>
    </footer>
  </div>
</template>
