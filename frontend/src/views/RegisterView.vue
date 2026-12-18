<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'

import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()

const formRef = ref()
const loading = ref(false)

const form = reactive({
  email: '',
  nickname: '',
  password: '',
  confirmPassword: '',
})

const rules = {
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '邮箱格式不正确', trigger: 'blur' },
    { max: 120, message: '邮箱过长', trigger: 'blur' },
  ],
  nickname: [
    { required: true, message: '请输入昵称', trigger: 'blur' },
    { min: 2, max: 20, message: '昵称长度需为 2-20 个字符', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    {
      pattern: /^(?=.*[A-Za-z])(?=.*\d)[\x21-\x7E]{8,64}$/,
      message: '密码需为 8-64 位，同时包含字母和数字，仅允许英文半角字符',
      trigger: 'blur',
    },
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== form.password) {
          callback(new Error('两次输入的密码不一致'))
          return
        }
        callback()
      },
      trigger: ['blur', 'change'],
    },
  ],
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
    await auth.register({
      email: form.email.trim(),
      nickname: form.nickname.trim(),
      password: form.password,
    })
    ElMessage.success('注册成功，请使用新账号登录')
    await router.push({
      name: 'login',
      query: { email: form.email.trim() },
    })
  } catch (error) {
    ElMessage.error(error.message || '注册失败，请稍后再试')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <section class="auth-page">
    <div class="auth-card">
      <h1 class="auth-title">创建账号</h1>
      <p class="auth-subtitle">
        注册只创建账号，不会自动登录。下一步在登录页使用你的邮箱和密码登录，
        然后就可以编辑个人资料、设置联系方式、完成模拟校园认证。
      </p>

      <el-alert
        class="login-alert"
        type="info"
        :closable="false"
        show-icon
        title="本演示不采集手机号和学号；学号在校园认证页面单独提交，并且只保存哈希与掩码。"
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
            placeholder="name@example.com"
            autocomplete="email"
          />
        </el-form-item>

        <el-form-item label="昵称" prop="nickname">
          <el-input
            v-model="form.nickname"
            size="large"
            placeholder="2-20 个字符，例如：林小满"
            maxlength="20"
            show-word-limit
            autocomplete="nickname"
          />
        </el-form-item>

        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            size="large"
            type="password"
            show-password
            placeholder="8-64 位，同时包含字母和数字"
            autocomplete="new-password"
          />
        </el-form-item>

        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input
            v-model="form.confirmPassword"
            size="large"
            type="password"
            show-password
            placeholder="再次输入密码"
            autocomplete="new-password"
            @keyup.enter="handleSubmit"
          />
        </el-form-item>

        <el-button
          type="primary"
          class="auth-submit"
          :loading="loading"
          @click="handleSubmit"
        >
          注册
        </el-button>
      </el-form>

      <p class="auth-footer">
        已经有账号？
        <router-link to="/login">返回登录</router-link>
      </p>
    </div>

    <aside class="auth-side">
      <h2>关于这个演示项目</h2>
      <p>
        这是一个面向求职作品集的校园二手交易平台。阶段一先把账号体系、
        权限边界和隐私保护做扎实，后续阶段再接入商品、积分与订单。
      </p>

      <ul class="side-list">
        <li>密码使用 BCrypt 哈希后保存，不存明文。</li>
        <li>登录态放在 HttpOnly Session Cookie 中，前端拿不到会话标识。</li>
        <li>所有写请求都需要 CSRF 令牌。</li>
        <li>学号只保存 HMAC-SHA256 哈希和脱敏掩码，不保存原始学号。</li>
        <li>演示模式不发送真实邮件，验证码直接显示在页面上。</li>
      </ul>

      <p class="side-tip">
        注册完成后请返回登录页；校园认证是登录后的独立步骤，避免把学号
        和密码放在同一个注册表单里收集。
      </p>
    </aside>
  </section>
</template>
