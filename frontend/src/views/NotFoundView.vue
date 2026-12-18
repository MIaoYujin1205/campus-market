<script setup>
import { useRouter } from 'vue-router'

import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()
</script>

<template>
  <section class="not-found">
    <div class="not-found-code">404</div>
    <h1>这个页面不存在</h1>
    <p>
      你访问的地址可能写错了，或者它属于尚未实现的后续阶段。
      阶段一目前只包含账户、个人资料、模拟校园认证和用户管理。
    </p>
    <div class="not-found-actions">
      <el-button type="primary" @click="router.push('/')">返回首页</el-button>
      <el-button v-if="auth.isLoggedIn" @click="router.push('/profile')">
        去个人中心
      </el-button>
    </div>
  </section>
</template>
