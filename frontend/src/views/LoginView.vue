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
    hint: '搜索用户、封禁 / 解封、查看审计记录',
  },
  {
    label: '已认证同学',
    email: 'alice@demo.edu.cn',
    password: 'Alice@123456',
    hint: '个人资料、联系方式、公开主页预览',
  },
  {
    label: '未认证同学',
    email: 'bob@demo.edu.cn',
    password: 'Bob@123456',
    hint: '体验学号 + 邮箱验证码的模拟校园认证',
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
  return auth.isAdmin ? '/admin/users' : '/profile'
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
      <p class="auth-subtitle">
        登录后可以编辑个人资料、设置联系方式、完成模拟校园认证；
        管理员账号还可以进入用户管理后台。
      </p>

      <el-alert
        class="login-alert"
        type="info"
        :closable="false"
        show-icon
        title="演示环境：不接入真实支付，不处理真实资金；所有积分均为模拟积分。"
      />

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
      <h2>演示账号</h2>
      <p>
        本地 local profile 启动时会自动创建以下账号。点击“填入”可以一键填充，
        然后直接点击登录。
      </p>

      <div
        v-for="account in demoAccounts"
        :key="account.email"
        class="demo-account-row"
      >
        <div>
          <strong>{{ account.label }}</strong>
          <code>{{ account.email }} / {{ account.password }}</code>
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

      <p class="side-tip">
        如果账号不可用，请确认后端使用 local profile 启动，并且
        <code>app.seed-demo-data=true</code>。
      </p>
    </aside>
  </section>
</template>
