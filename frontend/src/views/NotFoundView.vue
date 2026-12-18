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
      当前已覆盖账户、商品发布与审核、积分账本、模拟充值提现与订单交易；
      评价、举报与部署仍在后续阶段。
    </p>
    <div class="not-found-actions">
      <el-button type="primary" @click="router.push('/')">返回首页</el-button>
      <el-button v-if="auth.isLoggedIn" @click="router.push('/profile')">
        去个人中心
      </el-button>
    </div>
  </section>
</template>
