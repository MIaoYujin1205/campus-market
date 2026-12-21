<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'

import http, { fetchCsrf } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import {
  campusStatusLabel,
  campusStatusType,
  itemConditionLabel,
  itemStatusLabel,
  itemStatusType,
  reportReasonLabel,
  reportTargetTypeLabel,
} from '@/utils/labels'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const targetType = computed(() => {
  const value = String(route.query.targetType || '').toUpperCase()
  return ['ITEM', 'USER'].includes(value) ? value : ''
})

const targetId = computed(() => {
  const raw = Number(route.query.targetId)
  return Number.isInteger(raw) && raw > 0 ? raw : null
})

const validQuery = computed(() => Boolean(targetType.value && targetId.value))
const targetLabel = computed(() =>
  targetType.value ? reportTargetTypeLabel(targetType.value) : '举报对象',
)

const target = ref(null)
const targetLoading = ref(true)
const loadError = ref('')
const submitting = ref(false)
const submitted = ref(false)
const submittedReport = ref(null)

const form = reactive({
  reason: '',
  description: '',
})

const reasonOptions = [
  { value: 'FAKE_DESCRIPTION', label: '描述不符或虚假信息' },
  { value: 'PROHIBITED_ITEM', label: '疑似违禁物品' },
  { value: 'FRAUD', label: '疑似诈骗或诱导站外交易' },
  { value: 'HARASSMENT', label: '骚扰、辱骂或人身攻击' },
  { value: 'OTHER', label: '其他问题' },
]

const targetTitle = computed(() => {
  if (!target.value) return ''
  return targetType.value === 'ITEM' ? target.value.title : target.value.nickname
})

const targetCover = computed(() => target.value?.images?.[0]?.url || '')
const targetInitial = computed(() =>
  (target.value?.nickname || '?').slice(0, 1).toUpperCase(),
)

const selfTarget = computed(() => {
  if (!target.value) return false
  if (targetType.value === 'USER') {
    return Number(auth.user?.id) === Number(target.value.id)
  }
  return Number(auth.user?.id) === Number(target.value.seller?.id)
})

const targetPath = computed(() => {
  if (!targetId.value) return '/items'
  return targetType.value === 'ITEM' ? `/items/${targetId.value}` : `/users/${targetId.value}`
})

const descriptionLength = computed(() => form.description.trim().length)
const descriptionHint = computed(() => {
  if (descriptionLength.value === 0) return '请用 5–500 个字符说明具体情况'
  if (descriptionLength.value < 5) return `还差 ${5 - descriptionLength.value} 个字符`
  return `已填写 ${descriptionLength.value} 个有效字符（最多 500）`
})

function handleAuthError(error) {
  if (error?.status === 401) {
    auth.setUser(null)
    router.replace({ name: 'login', query: { redirect: route.fullPath } })
    return true
  }
  return false
}

async function loadTarget() {
  submitted.value = false
  submittedReport.value = null
  target.value = null
  loadError.value = ''
  if (!validQuery.value) {
    targetLoading.value = false
    loadError.value = '举报链接参数不完整，请从商品详情页或用户主页的举报入口进入。'
    return
  }
  targetLoading.value = true
  try {
    const path =
      targetType.value === 'ITEM' ? `/items/${targetId.value}` : `/users/${targetId.value}`
    const data = await http.get(path)
    if (targetType.value === 'ITEM' && data.status !== 'ON_SALE') {
      loadError.value = '只能举报公开在售的商品。'
      return
    }
    target.value = data
  } catch (error) {
    loadError.value = error?.message || '举报对象不存在或当前不可见'
  } finally {
    targetLoading.value = false
  }
}

async function submitReport() {
  if (submitting.value) {
    return
  }
  if (!validQuery.value || !target.value || selfTarget.value) {
    return
  }
  if (!form.reason) {
    ElMessage.warning('请选择举报原因')
    return
  }
  const description = form.description.trim()
  if (description.length < 5 || description.length > 500) {
    ElMessage.warning('举报说明需为 5 到 500 个字符')
    return
  }

  submitting.value = true
  try {
    await fetchCsrf()
    const data = await http.post('/reports', {
      targetType: targetType.value,
      targetId: targetId.value,
      reason: form.reason,
      description,
    })
    submittedReport.value = data
    submitted.value = true
    ElMessage.success('举报已提交，等待管理员处理')
  } catch (error) {
    if (error?.status === 404) {
      target.value = null
      loadError.value = '举报对象已不可见，请返回上一页。'
    } else if (!handleAuthError(error)) {
      ElMessage.error(error?.message || '举报提交失败，请稍后再试')
    }
  } finally {
    submitting.value = false
  }
}

watch([targetType, targetId], loadTarget, { immediate: true })
</script>

<template>
  <section class="report-create-page">
    <div class="page-head">
      <div class="page-intro">
        <h1>提交举报</h1>
        <p>
          请如实说明问题，平台管理员会人工审核。提交后不要重复提交同一举报；
          处理结果会通过站内通知告知你。
        </p>
      </div>
      <div class="inline-actions page-head-actions">
        <el-button plain @click="router.back()">返回上一页</el-button>
      </div>
    </div>

    <div class="note-box report-create-note">
      <strong>演示用途：</strong>
      举报和信用分规则只用于本项目的学习与展示，不构成真实投诉、法律认定或信用记录。
      举报成立会按规则扣除对方 5 信用分并通知你，不会自动下架商品或封禁账号，
      需由管理员人工判断。每人每天最多提交 5 条举报。
    </div>

    <div v-if="targetLoading" class="card empty-state report-target-loading">
      正在核验举报对象...
    </div>

    <div v-else-if="loadError" class="card empty-state report-target-error">
      <p>{{ loadError }}</p>
      <div class="inline-actions report-target-error-actions">
        <el-button type="primary" plain @click="router.push('/items')">去商品广场</el-button>
      </div>
    </div>

    <template v-else-if="target">
      <section v-if="submitted" class="card report-success-card">
        <h2>举报已提交，等待管理员处理</h2>
        <p>
          你已举报该{{ reportTargetTypeLabel(submittedReport?.targetType || targetType) }}：
          <strong>{{ submittedReport?.targetTitle || targetTitle }}</strong>。
          举报编号 #{{ submittedReport?.id }}，原因为
          “{{ reportReasonLabel(submittedReport?.reason || form.reason) }}”。
        </p>
        <p class="muted-text">
          管理员处理后，你会在站内通知里收到结果；举报内容与处理说明仅管理员可见。
        </p>
        <div class="inline-actions report-success-actions">
          <el-button type="primary" @click="router.push('/notifications')">查看通知</el-button>
          <el-button plain @click="router.push(targetPath)">返回{{ targetLabel }}页面</el-button>
        </div>
      </section>

      <template v-else>
        <section class="card report-target-card">
          <div class="report-target-head">
            <h2>被举报{{ targetLabel }}</h2>
            <el-tag type="info" effect="plain">#{{ targetId }}</el-tag>
          </div>

          <div v-if="targetType === 'ITEM'" class="report-target-body">
            <div class="report-target-cover-wrap">
              <img
                v-if="targetCover"
                :src="targetCover"
                :alt="target.title"
                class="report-target-cover"
              />
              <div v-else class="report-target-cover-placeholder">暂无图片</div>
            </div>
            <div class="report-target-info">
              <h3>{{ target.title }}</h3>
              <div class="tag-row">
                <el-tag :type="itemStatusType(target.status)" effect="light">
                  {{ itemStatusLabel(target.status) }}
                </el-tag>
                <el-tag type="info" effect="plain">
                  {{ itemConditionLabel(target.condition) }}
                </el-tag>
              </div>
              <p class="report-target-price">{{ target.pricePoints }} 模拟积分</p>
              <p class="muted-text">
                卖家：{{ target.seller?.nickname || '未命名同学' }} ·
                交易地点：{{ target.campusLocation || '未填写' }}
              </p>
              <el-button link type="primary" @click="router.push(targetPath)">
                查看商品详情
              </el-button>
            </div>
          </div>

          <div v-else class="report-target-body report-target-user">
            <div class="report-target-avatar">{{ targetInitial }}</div>
            <div class="report-target-info">
              <h3>{{ target.nickname }}</h3>
              <div class="tag-row">
                <el-tag :type="campusStatusType(target.campusStatus)" effect="plain">
                  {{ campusStatusLabel(target.campusStatus) }}
                </el-tag>
                <el-tag type="info" effect="plain">信用分 {{ target.creditScore ?? 100 }}</el-tag>
              </div>
              <p class="muted-text">
                {{ target.school || '未填写学校' }} · {{ target.major || '未填写专业' }}
              </p>
              <el-button link type="primary" @click="router.push(targetPath)">
                查看用户主页
              </el-button>
            </div>
          </div>
        </section>

        <div v-if="selfTarget" class="note-box report-self-warning">
          <strong>提示：</strong>不能举报自己或自己发布的商品。请返回上一页选择其他对象。
        </div>

        <section v-else class="card report-form-card">
          <div class="card-heading">
            <div>
              <h2>填写举报说明</h2>
              <p>请尽量提供具体、可核实的信息，管理员会据此人工判断。</p>
            </div>
          </div>

          <el-form label-position="top" class="report-form" @submit.prevent>
            <el-form-item label="举报原因" required>
              <el-select
                v-model="form.reason"
                placeholder="请选择举报原因"
                class="report-reason-select"
                aria-label="举报原因"
              >
                <el-option
                  v-for="option in reasonOptions"
                  :key="option.value"
                  :label="option.label"
                  :value="option.value"
                />
              </el-select>
            </el-form-item>

            <el-form-item label="补充说明" required>
              <el-input
                v-model="form.description"
                type="textarea"
                :rows="6"
                maxlength="500"
                show-word-limit
                placeholder="请说明举报的具体情况，例如与描述不符之处、诱导站外交易的具体内容等（5–500 字）"
              />
              <p class="report-description-hint muted-text">{{ descriptionHint }}</p>
            </el-form-item>

            <div class="inline-actions report-form-actions">
              <el-button plain @click="router.push(targetPath)">取消</el-button>
              <el-button
                type="primary"
                :loading="submitting"
                :disabled="submitting"
                @click="submitReport"
              >
                提交举报
              </el-button>
            </div>
          </el-form>
        </section>
      </template>
    </template>
  </section>
</template>
