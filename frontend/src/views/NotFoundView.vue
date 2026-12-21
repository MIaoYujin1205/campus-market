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
    <p>地址可能有误，或页面已移除。回首页看看其他好物吧。</p>
    <div class="not-found-actions">
      <el-button type="primary" @click="router.push('/')">返回首页</el-button>
      <el-button v-if="auth.isLoggedIn" @click="router.push('/profile')">
        去个人中心
      </el-button>
    </div>
  </section>
</template>
