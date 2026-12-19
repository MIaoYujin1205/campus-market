<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'

import http, { fetchCsrf } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import {
  campusStatusLabel,
  campusStatusType,
  formatDateTime,
  roleLabel,
  roleType,
} from '@/utils/labels'

const auth = useAuthStore()
const router = useRouter()

const profileFormRef = ref()
const contactFormRef = ref()
const savingProfile = ref(false)
const savingContact = ref(false)
const loadingPublic = ref(false)
const publicProfile = ref(null)
const publicError = ref('')

const me = computed(() => auth.user ?? {})
const initial = computed(() => {
  const source = me.value.nickname || me.value.email || '?'
  return Array.from(source.trim())[0]?.toUpperCase() ?? '?'
})

const profileForm = reactive({
  nickname: '',
  school: '',
  major: '',
  grade: '',
  bio: '',
})

const contactForm = reactive({
  wechat: '',
  qq: '',
  phone: '',
})

const profileRules = {
  nickname: [
    { required: true, message: '昵称不能为空', trigger: 'blur' },
    { min: 2, max: 20, message: '昵称长度需为 2-20 个字符', trigger: 'blur' },
  ],
  school: [{ max: 80, message: '学校名称不能超过 80 个字符', trigger: 'blur' }],
  major: [{ max: 80, message: '专业名称不能超过 80 个字符', trigger: 'blur' }],
  grade: [{ max: 20, message: '年级不能超过 20 个字符', trigger: 'blur' }],
  bio: [{ max: 200, message: '个人简介不能超过 200 个字符', trigger: 'blur' }],
}

const contactRules = {
  wechat: [{ max: 50, message: '微信号不能超过 50 个字符', trigger: 'blur' }],
  qq: [{ max: 20, message: 'QQ 号不能超过 20 个字符', trigger: 'blur' }],
  phone: [{ max: 20, message: '手机号不能超过 20 个字符', trigger: 'blur' }],
}

function clean(value) {
  return (value ?? '').trim()
}

function syncForms(user) {
  if (!user) {
    return
  }
  profileForm.nickname = user.nickname ?? ''
  profileForm.school = user.school ?? ''
  profileForm.major = user.major ?? ''
  profileForm.grade = user.grade ?? ''
  profileForm.bio = user.bio ?? ''
  contactForm.wechat = user.contactWechat ?? ''
  contactForm.qq = user.contactQq ?? ''
  contactForm.phone = user.contactPhone ?? ''
}

async function loadPublicProfile() {
  if (!auth.user) {
    return
  }
  loadingPublic.value = true
  publicError.value = ''
  try {
    publicProfile.value = await http.get(`/users/${auth.user.id}`)
  } catch (error) {
    publicError.value = error.message || '公开主页加载失败'
  } finally {
    loadingPublic.value = false
  }
}

function redirectIfUnauthorized(error) {
  if (error.status !== 401) {
    return false
  }
  auth.setUser(null)
  ElMessage.warning('登录状态已失效，请重新登录')
  router.push({ name: 'login', query: { redirect: '/profile' } })
  return true
}

async function saveProfile() {
  if (!profileFormRef.value) {
    return
  }
  try {
    await profileFormRef.value.validate()
  } catch {
    return
  }

  savingProfile.value = true
  try {
    await fetchCsrf()
    const updated = await http.patch('/users/me', {
      nickname: clean(profileForm.nickname),
      school: clean(profileForm.school),
      major: clean(profileForm.major),
      grade: clean(profileForm.grade),
      bio: clean(profileForm.bio),
    })
    auth.setUser(updated)
    syncForms(updated)
    ElMessage.success('个人资料已更新')
    await loadPublicProfile()
  } catch (error) {
    if (!redirectIfUnauthorized(error)) {
      ElMessage.error(error.message || '保存失败，请稍后再试')
    }
  } finally {
    savingProfile.value = false
  }
}

async function saveContact() {
  if (!contactFormRef.value) {
    return
  }
  try {
    await contactFormRef.value.validate()
  } catch {
    return
  }

  savingContact.value = true
  try {
    await fetchCsrf()
    const updated = await http.put('/users/me/contact', {
      wechat: clean(contactForm.wechat),
      qq: clean(contactForm.qq),
      phone: clean(contactForm.phone),
    })
    auth.setUser(updated)
    syncForms(updated)
    ElMessage.success('联系方式已更新')
  } catch (error) {
    if (!redirectIfUnauthorized(error)) {
      ElMessage.error(error.message || '保存失败，请稍后再试')
    }
  } finally {
    savingContact.value = false
  }
}

onMounted(async () => {
  if (!auth.user) {
    return
  }
  syncForms(auth.user)
  await loadPublicProfile()
})
</script>

<template>
  <div>
    <div class="page-intro">
      <h1>个人中心</h1>
      <p>
        管理你的个人资料与联系方式。公开主页刻意不展示邮箱、学号和联系方式，
        方便你理解这个项目在隐私边界上的设计。
      </p>
    </div>

    <div class="profile-grid">
      <aside class="profile-summary">
        <div class="avatar-lg">{{ initial }}</div>
        <h2 class="profile-name">{{ me.nickname || '未命名同学' }}</h2>
        <p class="profile-email">{{ me.email }}</p>

        <div class="tag-row">
          <el-tag :type="roleType(me.role)" effect="plain">
            {{ roleLabel(me.role) }}
          </el-tag>
          <el-tag :type="campusStatusType(me.campusStatus)" effect="plain">
            {{ campusStatusLabel(me.campusStatus) }}
          </el-tag>
        </div>

        <div class="profile-credit">
          信用分 <strong>{{ me.creditScore ?? 100 }}</strong>
          <span class="muted-text">演示规则：4–5 星 +1、3 星不变、1–2 星 −2，举报成立 −5</span>
        </div>

        <div class="profile-meta">
          <div class="profile-meta-row">
            <span>学号</span>
            <strong>{{ me.studentIdMasked || '未认证' }}</strong>
          </div>
          <div class="profile-meta-row">
            <span>学校</span>
            <strong>{{ me.school || '未填写' }}</strong>
          </div>
          <div class="profile-meta-row">
            <span>专业</span>
            <strong>{{ me.major || '未填写' }}</strong>
          </div>
          <div class="profile-meta-row">
            <span>年级</span>
            <strong>{{ me.grade || '未填写' }}</strong>
          </div>
          <div class="profile-meta-row">
            <span>注册时间</span>
            <strong>{{ formatDateTime(me.createdAt) }}</strong>
          </div>
        </div>

        <div class="profile-actions">
          <el-button plain @click="router.push('/credit')">查看我的信用记录</el-button>
          <el-button plain @click="router.push(`/users/${me.id}`)">查看我的公开主页</el-button>
          <el-button
            v-if="me.campusStatus !== 'VERIFIED'"
            type="primary"
            @click="router.push('/campus-verify')"
          >
            去完成模拟校园认证
          </el-button>
          <el-button
            v-if="auth.isAdmin"
            type="primary"
            plain
            @click="router.push('/admin')"
          >
            进入管理后台总览
          </el-button>
          <el-button
            v-if="auth.isAdmin"
            plain
            @click="router.push('/admin/reports')"
          >
            进入举报处理后台
          </el-button>
          <el-button
            v-if="auth.isAdmin"
            plain
            @click="router.push('/admin/users')"
          >
            进入用户管理后台
          </el-button>
          <el-button
            v-if="auth.isAdmin"
            plain
            @click="router.push('/admin/items')"
          >
            进入商品审核后台
          </el-button>
          <el-button
            v-if="auth.isAdmin"
            plain
            @click="router.push('/admin/points')"
          >
            进入积分审核后台
          </el-button>
          <el-button
            v-if="auth.isAdmin"
            plain
            @click="router.push('/admin/orders')"
          >
            进入订单管理后台
          </el-button>
        </div>
      </aside>

      <div class="stack">
        <section class="card">
          <div class="card-heading">
            <div>
              <h2>编辑个人资料</h2>
              <p>昵称会展示在公开主页；学校、专业、年级和简介均为选填。</p>
            </div>
          </div>

          <el-form
            ref="profileFormRef"
            :model="profileForm"
            :rules="profileRules"
            label-position="top"
            class="auth-form"
          >
            <div class="form-grid">
              <el-form-item label="昵称" prop="nickname">
                <el-input
                  v-model="profileForm.nickname"
                  maxlength="20"
                  show-word-limit
                  placeholder="2-20 个字符"
                />
              </el-form-item>

              <el-form-item label="学校" prop="school">
                <el-input
                  v-model="profileForm.school"
                  maxlength="80"
                  placeholder="例如：示例大学"
                />
              </el-form-item>

              <el-form-item label="专业" prop="major">
                <el-input
                  v-model="profileForm.major"
                  maxlength="80"
                  placeholder="例如：软件工程"
                />
              </el-form-item>

              <el-form-item label="年级" prop="grade">
                <el-input
                  v-model="profileForm.grade"
                  maxlength="20"
                  placeholder="例如：2023 级"
                />
              </el-form-item>

              <el-form-item label="个人简介" prop="bio" class="form-grid-full">
                <el-input
                  v-model="profileForm.bio"
                  type="textarea"
                  :rows="3"
                  maxlength="200"
                  show-word-limit
                  placeholder="一句话介绍自己，例如：喜欢二手书和数码产品，支持校内自提。"
                />
              </el-form-item>
            </div>

            <div class="form-actions">
              <el-button
                type="primary"
                :loading="savingProfile"
                @click="saveProfile"
              >
                保存个人资料
              </el-button>
            </div>
          </el-form>
        </section>

        <section class="card">
          <div class="card-heading">
            <div>
              <h2>联系方式</h2>
              <p>联系方式仅本人可见；后续订单支付成功后，才会向交易对方展示。</p>
            </div>
          </div>

          <div class="note-box contact-note">
            这是阶段一的最小联系方式模型：只保存你主动填写的微信 / QQ / 手机号，
            公开主页接口 <code>GET /users/{id}</code> 不会返回这些字段。
          </div>

          <el-form
            ref="contactFormRef"
            :model="contactForm"
            :rules="contactRules"
            label-position="top"
            class="auth-form"
          >
            <div class="form-grid">
              <el-form-item label="微信号" prop="wechat">
                <el-input
                  v-model="contactForm.wechat"
                  maxlength="50"
                  placeholder="选填"
                />
              </el-form-item>

              <el-form-item label="QQ 号" prop="qq">
                <el-input
                  v-model="contactForm.qq"
                  maxlength="20"
                  placeholder="选填"
                />
              </el-form-item>

              <el-form-item label="手机号" prop="phone" class="form-grid-full">
                <el-input
                  v-model="contactForm.phone"
                  maxlength="20"
                  placeholder="选填；演示项目，建议不要填写真实敏感信息"
                />
              </el-form-item>
            </div>

            <div class="form-actions">
              <el-button
                type="primary"
                :loading="savingContact"
                @click="saveContact"
              >
                保存联系方式
              </el-button>
            </div>
          </el-form>
        </section>

        <section class="card">
          <div class="card-heading">
            <div>
              <h2>公开主页预览</h2>
              <p>
                其他登录或未登录用户通过公开接口看到的内容。这里不会出现邮箱、学号、
                联系方式和账号状态。
              </p>
            </div>
            <el-button
              size="small"
              :loading="loadingPublic"
              @click="loadPublicProfile"
            >
              刷新
            </el-button>
          </div>

          <div v-if="publicError" class="empty-state">{{ publicError }}</div>
          <div v-else-if="publicProfile" class="profile-preview">
            <div class="profile-preview-row">
              <span>昵称</span>
              <strong>{{ publicProfile.nickname }}</strong>
            </div>
            <div class="profile-preview-row">
              <span>校园认证</span>
              <strong>
                <el-tag :type="campusStatusType(publicProfile.campusStatus)" size="small" effect="plain">
                  {{ campusStatusLabel(publicProfile.campusStatus) }}
                </el-tag>
              </strong>
            </div>
            <div class="profile-preview-row">
              <span>学校</span>
              <strong>{{ publicProfile.school || '未填写' }}</strong>
            </div>
            <div class="profile-preview-row">
              <span>专业</span>
              <strong>{{ publicProfile.major || '未填写' }}</strong>
            </div>
            <div class="profile-preview-row">
              <span>年级</span>
              <strong>{{ publicProfile.grade || '未填写' }}</strong>
            </div>
            <div class="profile-preview-row">
              <span>信用分</span>
              <strong>{{ publicProfile.creditScore ?? 100 }}</strong>
            </div>
            <div class="profile-preview-row">
              <span>个人简介</span>
              <strong>{{ publicProfile.bio || '未填写' }}</strong>
            </div>
            <div class="note-box">
              公开主页只包含昵称、校园认证状态、学校、专业、年级、信用分、简介和注册时间。
            </div>
          </div>
          <div v-else class="empty-state">正在加载公开主页...</div>
        </section>
      </div>
    </div>
  </div>
</template>
