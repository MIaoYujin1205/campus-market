<script setup>
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'

import http, { fetchCsrf } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import {
  campusStatusLabel,
  campusStatusType,
  formatDateTime,
} from '@/utils/labels'

const auth = useAuthStore()
const router = useRouter()

const studentFormRef = ref()
const codeFormRef = ref()
const sending = ref(false)
const verifying = ref(false)
const verification = ref(null)

const studentForm = reactive({
  studentId: '',
})

const codeForm = reactive({
  code: '',
})

const isVerified = computed(() => auth.user?.campusStatus === 'VERIFIED')

const studentRules = {
  studentId: [
    { required: true, message: '请输入学号', trigger: 'blur' },
    {
      pattern: /^[A-Za-z0-9-]{4,30}$/,
      message: '学号需为 4-30 位字母、数字或连字符',
      trigger: 'blur',
    },
  ],
}

const codeRules = {
  code: [
    { required: true, message: '请输入验证码', trigger: 'blur' },
    { pattern: /^[0-9]{6}$/, message: '验证码为 6 位数字', trigger: 'blur' },
  ],
}

function redirectIfUnauthorized(error) {
  if (error.status !== 401) {
    return false
  }
  auth.setUser(null)
  ElMessage.warning('登录状态已失效，请重新登录')
  router.push({ name: 'login', query: { redirect: '/campus-verify' } })
  return true
}

async function sendCode() {
  if (!studentFormRef.value) {
    return
  }
  try {
    await studentFormRef.value.validate()
  } catch {
    return
  }

  sending.value = true
  try {
    await fetchCsrf()
    const result = await http.post('/campus/verification-codes', {
      studentId: studentForm.studentId.trim(),
    })
    verification.value = result
    codeForm.code = ''
    ElMessage.success('演示验证码已生成')
  } catch (error) {
    if (!redirectIfUnauthorized(error)) {
      ElMessage.error(error.message || '验证码发送失败，请稍后再试')
    }
  } finally {
    sending.value = false
  }
}

function fillDemoCode() {
  if (verification.value?.demoCode) {
    codeForm.code = verification.value.demoCode
  }
}

async function copyDemoCode() {
  const code = verification.value?.demoCode
  if (!code) {
    return
  }
  try {
    await navigator.clipboard.writeText(code)
    ElMessage.success('验证码已复制')
  } catch {
    ElMessage.warning('当前浏览器不允许自动复制，请手动输入')
  }
}

async function verifyCode() {
  if (!codeFormRef.value || !verification.value) {
    return
  }
  try {
    await codeFormRef.value.validate()
  } catch {
    return
  }

  verifying.value = true
  try {
    await fetchCsrf()
    const updated = await http.post('/campus/verify', {
      verificationId: verification.value.verificationId,
      code: codeForm.code,
    })
    auth.setUser(updated)
    ElMessage.success('校园认证已完成')
    await router.push('/profile')
  } catch (error) {
    if (!redirectIfUnauthorized(error)) {
      ElMessage.error(error.message || '认证失败，请稍后再试')
    }
  } finally {
    verifying.value = false
  }
}
</script>

<template>
  <div>
    <div class="page-intro">
      <h1>模拟校园认证</h1>
      <p>
        通过“学号 + 邮箱验证码”展示一个最小认证流程。这是模拟实现，不连接学校系统，
        也不发送真实邮件；演示模式下验证码会直接显示在页面上。
      </p>
    </div>

    <section v-if="isVerified" class="stack">
      <div class="card">
        <div class="card-heading">
          <div>
            <h2>你已经完成校园认证</h2>
            <p>下方是当前账号的认证信息；原始学号不会保存在数据库中。</p>
          </div>
          <el-tag :type="campusStatusType(auth.user.campusStatus)" effect="plain">
            {{ campusStatusLabel(auth.user.campusStatus) }}
          </el-tag>
        </div>

        <div class="profile-preview">
          <div class="profile-preview-row">
            <span>认证状态</span>
            <strong>{{ campusStatusLabel(auth.user.campusStatus) }}</strong>
          </div>
          <div class="profile-preview-row">
            <span>学号掩码</span>
            <strong>{{ auth.user.studentIdMasked || '—' }}</strong>
          </div>
          <div class="profile-preview-row">
            <span>账号邮箱</span>
            <strong>{{ auth.user.email }}</strong>
          </div>
          <div class="profile-preview-row">
            <span>认证方式</span>
            <strong>模拟学号 + 邮箱验证码</strong>
          </div>
          <div class="note-box">
            学号只保存 HMAC-SHA256 哈希和脱敏掩码；公开主页不会展示学号、邮箱或联系方式。
            完成认证后，个人主页的校园认证标签会变为“已认证”。
          </div>
        </div>

        <div class="form-actions">
          <el-button type="primary" @click="router.push('/profile')">
            返回个人中心
          </el-button>
        </div>
      </div>
    </section>

    <div v-else class="verify-grid">
      <section class="card">
        <div class="verify-steps">
          <div class="verify-step">
            <span class="verify-step-number">1</span>
            <span>输入学号，选择一个可用学号，例如 <strong>20230001</strong> 或 <strong>20230002</strong>。</span>
          </div>
          <div class="verify-step">
            <span class="verify-step-number">2</span>
            <span>点击发送验证码。演示模式不会发送真实邮件，验证码会显示在下方。</span>
          </div>
          <div class="verify-step">
            <span class="verify-step-number">3</span>
            <span>填入 6 位验证码并确认认证，成功后学号会以掩码形式出现在个人主页。</span>
          </div>
        </div>

        <el-form
          ref="studentFormRef"
          :model="studentForm"
          :rules="studentRules"
          label-position="top"
          class="auth-form"
        >
          <el-form-item label="学号" prop="studentId">
            <el-input
              v-model="studentForm.studentId"
              size="large"
              maxlength="30"
              placeholder="例如：20230001"
              autocomplete="off"
              @keyup.enter="sendCode"
            />
          </el-form-item>

          <div class="inline-actions">
            <el-button
              type="primary"
              :loading="sending"
              @click="sendCode"
            >
              {{ verification ? '重新发送演示验证码' : '发送演示验证码' }}
            </el-button>
            <span class="muted-text">同一用户 60 秒内只能发送一次，验证码 10 分钟内有效。</span>
          </div>
        </el-form>

        <template v-if="verification">
          <div class="demo-code-box">
            <div>
              <span>
                演示验证码 · 学号 {{ verification.maskedStudentId }} · {{ verification.email }}
              </span>
              <strong>{{ verification.demoCode }}</strong>
              <span>
                有效期至 {{ formatDateTime(verification.expiresAt) }}，最多可尝试
                {{ verification.maxAttempts }} 次。
              </span>
            </div>
            <div class="inline-actions">
              <el-button size="small" @click="copyDemoCode">复制</el-button>
              <el-button size="small" type="primary" @click="fillDemoCode">填入</el-button>
            </div>
          </div>

          <el-form
            ref="codeFormRef"
            :model="codeForm"
            :rules="codeRules"
            label-position="top"
            class="auth-form"
          >
            <el-form-item label="验证码" prop="code">
              <el-input
                v-model="codeForm.code"
                size="large"
                maxlength="6"
                placeholder="6 位数字"
                autocomplete="one-time-code"
                @keyup.enter="verifyCode"
              />
            </el-form-item>

            <div class="inline-actions">
              <el-button
                type="primary"
                :loading="verifying"
                @click="verifyCode"
              >
                确认认证
              </el-button>
              <span class="muted-text">
                修改学号后需要重新发送验证码；旧验证码会失效。
              </span>
            </div>
          </el-form>
        </template>
      </section>

      <div class="stack">
        <div class="note-box">
          <strong>演示声明：</strong>
          当前验证码直接返回给页面，是为了在不接入真实邮件服务的情况下完整演示流程。
          真实上线必须接入学校授权的核验方式或真实邮箱验证码，并且绝不能把验证码
          返回给客户端。
        </div>

        <section class="card">
          <div class="card-heading">
            <div>
              <h2>阶段一验证的规则</h2>
              <p>这些规则都有后端测试覆盖，而不是只靠前端限制。</p>
            </div>
          </div>

          <div class="verify-steps">
            <div class="verify-step">
              <span class="verify-step-number">✓</span>
              <span>验证码 10 分钟有效，最多 5 次尝试；失败次数会持久化。</span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">✓</span>
              <span>同一用户 60 秒内不能重复发送；同一 IP 每小时最多 30 次。</span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">✓</span>
              <span>学号规范化后计算 HMAC-SHA256，唯一约束防止一个学号被多个账号认证。</span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">✓</span>
              <span>原始学号不存入 users 表，只保存哈希和保留首尾的掩码。</span>
            </div>
            <div class="verify-step">
              <span class="verify-step-number">✓</span>
              <span>错误响应不暴露“学号是否已存在”的细节之外的信息；学习边界已在文档中说明。</span>
            </div>
          </div>
        </section>
      </div>
    </div>
  </div>
</template>
