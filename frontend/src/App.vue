<script setup>
import { watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'

import { useAuthStore } from '@/stores/auth'
import { useNotificationStore } from '@/stores/notifications'

const auth = useAuthStore()
const notifications = useNotificationStore()
const router = useRouter()
const route = useRoute()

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
    <div class="demo-topbar">
      <span class="demo-topbar-dot"></span>
      演示项目：不接入真实支付、不处理真实资金；所有积分均为模拟积分，不可兑换真实货币。
    </div>

    <header class="site-header">
      <router-link class="brand" to="/" aria-label="校园集市首页">
        <span class="brand-mark">校</span>
        <span class="brand-text">
          <strong>校园集市</strong>
          <small>积分二手 · 求职作品集</small>
        </span>
      </router-link>

      <nav class="main-nav" aria-label="主导航">
        <router-link to="/">首页</router-link>
        <router-link to="/items">商品广场</router-link>
        <router-link v-if="auth.isLoggedIn" to="/items/new">发布商品</router-link>
        <router-link v-if="auth.isLoggedIn" to="/my-items">我的商品</router-link>
        <router-link v-if="auth.isLoggedIn" to="/orders">我的订单</router-link>
        <router-link v-if="auth.isLoggedIn" to="/points">积分账户</router-link>
        <router-link v-if="auth.isLoggedIn" to="/profile">个人中心</router-link>
        <router-link v-if="auth.isLoggedIn" to="/campus-verify">校园认证</router-link>
        <router-link v-if="auth.isAdmin" to="/admin">管理后台</router-link>
      </nav>

      <div class="account-area">
        <template v-if="auth.isLoggedIn">
          <router-link
            class="header-notify"
            to="/notifications"
            aria-label="查看消息通知"
            title="消息通知"
          >
            <span>通知</span>
            <span
              v-if="notifications.unreadCount > 0"
              class="header-notify-badge"
            >
              {{ notifications.unreadCount > 99 ? '99+' : notifications.unreadCount }}
            </span>
          </router-link>
          <span class="hello-user">你好，{{ auth.user.nickname }}</span>
          <el-tag size="small" :type="auth.isAdmin ? 'danger' : 'success'" effect="plain">
            {{ auth.isAdmin ? '管理员' : '同学' }}
          </el-tag>
          <el-button size="small" @click="handleLogout">退出</el-button>
        </template>
        <template v-else>
          <el-button size="small" @click="router.push('/login')">登录</el-button>
          <el-button size="small" type="primary" @click="router.push('/register')">注册</el-button>
        </template>
      </div>
    </header>

    <main class="page-container">
      <router-view />
    </main>

    <footer class="site-footer">
      <div>
        <strong>校园集市</strong>
        <span> · 高校二手物品交易平台作品集</span>
      </div>
      <div class="footer-meta">
        Java 21 · Spring Boot 4 · MyBatis-Plus · Vue 3 · Element Plus
      </div>
    </footer>
  </div>
</template>
