<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'

import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const formRef = ref()
const loading = ref(false)

const form = reactive({
  email: '',
  password: '',
})

const rules = {
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '邮箱格式不正确', trigger: 'blur' },
    { max: 120, message: '邮箱过长', trigger: 'blur' },
  ],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

const demoAccounts = [
  {
    label: '管理员',
    email: 'admin@demo.edu.cn',
    password: 'Admin@123456',
    hint: '审核商品、处理退款与举报',
  },
  {
    label: '已认证同学',
    email: 'alice@demo.edu.cn',
    password: 'Alice@123456',
    hint: '浏览好物、下单与查看积分',
  },
  {
    label: '未认证同学',
    email: 'bob@demo.edu.cn',
    password: 'Bob@123456',
    hint: '发布商品或体验模拟校园认证',
  },
]

onMounted(() => {
  // 注册成功后跳转到登录页，带上邮箱方便用户少输一次。
  if (typeof route.query.email === 'string') {
    form.email = route.query.email
  }
})

function fillDemo(account) {
  form.email = account.email
  form.password = account.password
}

function defaultTarget() {
  return auth.isAdmin ? '/admin' : '/'
}

function resolveRedirect() {
  const raw = Array.isArray(route.query.redirect) ? route.query.redirect[0] : route.query.redirect
  // 只允许站内路径，避免开放重定向（//evil.example 也不行）。
  if (typeof raw === 'string' && raw.startsWith('/') && !raw.startsWith('//')) {
    return raw
  }
  return defaultTarget()
}

async function handleSubmit() {
  if (!formRef.value) {
    return
  }
  try {
    await formRef.value.validate()
  } catch {
    return
  }

  loading.value = true
  try {
    await auth.login({
      email: form.email.trim(),
      password: form.password,
    })
    ElMessage.success(`欢迎回来，${auth.user.nickname}`)
    await router.push(resolveRedirect())
  } catch (error) {
    ElMessage.error(error.message || '登录失败，请稍后再试')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <section class="auth-page">
    <div class="auth-card">
      <h1 class="auth-title">欢迎回来</h1>
      <p class="auth-subtitle">登录校园集市，继续浏览和管理你的闲置。</p>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-position="top"
        class="auth-form"
        @submit.prevent
      >
        <el-form-item label="邮箱" prop="email">
          <el-input
            v-model="form.email"
            size="large"
            placeholder="name@demo.edu.cn"
            autocomplete="username"
            @keyup.enter="handleSubmit"
          />
        </el-form-item>

        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            size="large"
            type="password"
            show-password
            placeholder="请输入密码"
            autocomplete="current-password"
            @keyup.enter="handleSubmit"
          />
        </el-form-item>

        <el-button
          type="primary"
          class="auth-submit"
          :loading="loading"
          @click="handleSubmit"
        >
          登录
        </el-button>
      </el-form>

      <p class="auth-footer">
        还没有账号？
        <router-link to="/register">立即注册</router-link>
      </p>
    </div>

    <aside class="auth-side">
      <h2>选一个身份体验</h2>
      <p>点击填入账号，再按登录即可体验。所有积分都为模拟积分。</p>
      <div
        v-for="account in demoAccounts"
        :key="account.email"
        class="demo-account-row"
      >
        <div>
          <strong>{{ account.label }}</strong>
          <p class="demo-hint">{{ account.hint }}</p>
        </div>
        <el-button
          class="demo-fill-button"
          size="small"
          @click="fillDemo(account)"
        >
          填入
        </el-button>
      </div>

      <p class="side-tip">体验账号由访客共享，请勿填写真实个人信息。</p>
    </aside>
  </section>
</template>
