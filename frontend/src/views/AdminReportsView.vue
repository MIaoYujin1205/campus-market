<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'

import http, { fetchCsrf } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import {
  formatDateTime,
  reportDecisionLabel,
  reportReasonLabel,
  reportStatusLabel,
  reportStatusType,
  reportTargetTypeLabel,
  reportTargetTypeType,
} from '@/utils/labels'

const auth = useAuthStore()
const router = useRouter()

const reports = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const status = ref('')
const targetType = ref('')
const loading = ref(false)
const loadError = ref('')

const statusOptions = [
  { value: '', label: '全部状态' },
  { value: 'PENDING', label: '待处理' },
  { value: 'UPHELD', label: '举报成立' },
  { value: 'DISMISSED', label: '举报不予成立' },
]
const targetTypeOptions = [
  { value: '', label: '全部对象类型' },
  { value: 'ITEM', label: '商品' },
  { value: 'USER', label: '用户' },
]

const dialog = reactive({
  visible: false,
  report: null,
  decision: 'UPHELD',
  note: '',
  submitting: false,
})

const dialogTitle = computed(() =>
  dialog.decision === 'UPHELD' ? '处理举报 · 举报成立' : '处理举报 · 不予成立',
)
const dialogHint = computed(() =>
  dialog.decision === 'UPHELD'
    ? '举报成立后，被举报对象所属用户会按演示规则扣减 5 信用分，并写入信用流水、管理员审计日志和举报人通知。举报不会自动下架商品或封禁账号。'
    : '不予成立不会扣减信用分；仍需填写处理说明并通知举报人。处理结果会写入管理员审计日志。',
)
const dialogSubmitText = computed(() =>
  dialog.decision === 'UPHELD' ? '确认成立' : '确认不予成立',
)

function handleAuthError(error) {
  if (error?.status === 401) {
    auth.setUser(null)
    router.replace({ name: 'login', query: { redirect: '/admin/reports' } })
    return true
  }
  return false
}

function isRelated(report) {
  if (!auth.user || !report) return false
  return (
    Number(report.reporterId) === Number(auth.user.id) ||
    Number(report.targetOwnerId) === Number(auth.user.id)
  )
}

function targetLink(report) {
  return report.targetType === 'ITEM' ? `/items/${report.targetId}` : `/users/${report.targetId}`
}

async function loadReports() {
  loading.value = true
  loadError.value = ''
  try {
    const data = await http.get('/admin/reports', {
      params: {
        status: status.value || undefined,
        targetType: targetType.value || undefined,
        page: page.value,
        size: size.value,
      },
    })
    reports.value = data.items ?? []
    total.value = Number(data.total ?? 0)
    page.value = Number(data.page ?? page.value)
    size.value = Number(data.size ?? size.value)
  } catch (error) {
    if (handleAuthError(error)) return
    loadError.value =
      error?.status === 403 ? '当前账号没有管理员权限。' : error?.message || '举报列表加载失败，请稍后再试'
  } finally {
    loading.value = false
  }
}

async function handleFilter() {
  page.value = 1
  await loadReports()
}

async function resetFilters() {
  status.value = ''
  targetType.value = ''
  page.value = 1
  await loadReports()
}

async function handlePage(nextPage) {
  page.value = nextPage
  await loadReports()
}

async function handleSize(nextSize) {
  size.value = nextSize
  page.value = 1
  await loadReports()
}

function openReviewDialog(report, decision) {
  dialog.visible = true
  dialog.report = report
  dialog.decision = decision
  dialog.note = ''
  dialog.submitting = false
}

async function submitReview() {
  if (dialog.submitting || !dialog.report) return
  const note = dialog.note.trim()
  if (!note) {
    ElMessage.warning('请填写处理说明')
    return
  }
  if (note.length > 300) {
    ElMessage.warning('处理说明不能超过 300 个字符')
    return
  }

  dialog.submitting = true
  try {
    await fetchCsrf()
    await http.post(`/admin/reports/${dialog.report.id}/review`, {
      decision: dialog.decision,
      note,
    })
    ElMessage.success(
      dialog.decision === 'UPHELD'
        ? '已确认举报成立，信用分与通知已按演示规则处理'
        : '已确认举报不予成立，已通知举报人',
    )
    dialog.visible = false
    await loadReports()
  } catch (error) {
    if (!handleAuthError(error)) {
      ElMessage.error(error?.message || '处理举报失败，请稍后再试')
      if (error?.status === 404 || error?.status === 409) {
        dialog.visible = false
        await loadReports()
      }
    }
  } finally {
    dialog.submitting = false
  }
}

onMounted(loadReports)
</script>

<template>
  <section class="admin-reports-page">
    <div class="page-head">
      <div class="page-intro">
        <h1>举报处理</h1>
        <p>
          管理员可以查看学生提交的举报并人工审核。举报成立会按演示规则扣减被举报对象所属用户的
          信用分并通知举报人；审核会写入管理员审计日志。管理员不能处理与自己相关的举报。
        </p>
      </div>
      <div class="inline-actions page-head-actions">
        <el-button plain @click="router.push('/admin')">总览</el-button>
        <el-button plain @click="router.push('/admin/users')">用户管理</el-button>
        <el-button plain @click="router.push('/admin/items')">商品审核</el-button>
        <el-button plain @click="router.push('/admin/points')">积分审核</el-button>
        <el-button plain @click="router.push('/admin/orders')">订单管理</el-button>
      </div>
    </div>

    <div class="note-box admin-reports-note">
      <strong>演示边界：</strong>
      举报仅是学习用模拟流程：不会通知被举报人，不会自动下架商品或封禁账号，也不涉及真实投诉或法律程序。
      “举报成立”只扣 5 演示信用分；每位用户每天最多提交 5 条举报。
    </div>

    <section class="card table-card admin-reports-card">
      <div class="table-toolbar admin-report-toolbar">
        <div class="admin-reports-filters">
          <el-select
            v-model="status"
            class="admin-report-status-select"
            aria-label="按举报状态筛选"
            placeholder="全部状态"
            @change="handleFilter"
          >
            <el-option
              v-for="option in statusOptions"
              :key="option.value"
              :label="option.label"
              :value="option.value"
            />
          </el-select>
          <el-select
            v-model="targetType"
            class="admin-report-type-select"
            aria-label="按举报对象类型筛选"
            placeholder="全部对象类型"
            @change="handleFilter"
          >
            <el-option
              v-for="option in targetTypeOptions"
              :key="option.value"
              :label="option.label"
              :value="option.value"
            />
          </el-select>
          <el-button :loading="loading" @click="loadReports">刷新</el-button>
          <el-button plain @click="resetFilters">重置筛选</el-button>
        </div>
        <span class="muted-text admin-report-total">共 {{ total }} 条举报</span>
      </div>

      <div v-if="loadError" class="note-box admin-report-error-note">
        <strong>加载失败：</strong>{{ loadError }}
        <el-button size="small" plain @click="loadReports">重试</el-button>
      </div>

      <el-table
        v-loading="loading"
        :data="reports"
        row-key="id"
        class="admin-table admin-reports-table"
        empty-text="暂无符合条件的举报"
      >
        <el-table-column type="expand" width="44">
          <template #default="{ row }">
            <div class="admin-report-detail">
              <div class="admin-order-expand-title">举报详情</div>
              <div class="admin-report-detail-grid">
                <span>举报编号</span><strong>#{{ row.id }}</strong>
                <span>举报人</span><span>{{ row.reporterNickname }}（用户 #{{ row.reporterId }}）</span>
                <span>被举报对象</span>
                <span>
                  {{ reportTargetTypeLabel(row.targetType) }}：{{ row.targetTitle || '—' }}
                  （#{{ row.targetId }}，归属 {{ row.targetOwnerNickname }}）
                </span>
                <span>提交时间</span><span>{{ formatDateTime(row.createdAt) }}</span>
                <span>处理状态</span><span>{{ reportStatusLabel(row.status) }}</span>
                <span>处理人</span>
                <span>{{ row.handledByNickname || '—' }}<template v-if="row.handledAt"> · {{ formatDateTime(row.handledAt) }}</template></span>
              </div>
              <div class="note-box admin-report-description">
                <strong>举报说明：</strong>{{ row.description }}
              </div>
              <div v-if="row.status !== 'PENDING'" class="note-box admin-report-handled-note">
                <strong>处理结果：</strong>{{ reportDecisionLabel(row.status) }}
                <br />
                <strong>处理说明：</strong>{{ row.handlerNote || '—' }}
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="举报人" min-width="115">
          <template #default="{ row }">
            <strong>{{ row.reporterNickname }}</strong>
            <div class="muted-text">用户 #{{ row.reporterId }}</div>
          </template>
        </el-table-column>

        <el-table-column label="被举报对象" min-width="205">
          <template #default="{ row }">
            <router-link :to="targetLink(row)" class="admin-report-target-link">
              <el-tag :type="reportTargetTypeType(row.targetType)" effect="plain" size="small">
                {{ reportTargetTypeLabel(row.targetType) }}
              </el-tag>
              <span>{{ row.targetTitle || '—' }}</span>
            </router-link>
            <div class="muted-text">
              归属：{{ row.targetOwnerNickname }}（用户 #{{ row.targetOwnerId }}）
            </div>
          </template>
        </el-table-column>

        <el-table-column label="原因" min-width="140">
          <template #default="{ row }">
            <el-tag type="info" effect="plain">{{ reportReasonLabel(row.reason) }}</el-tag>
          </template>
        </el-table-column>

        <el-table-column label="状态" width="112">
          <template #default="{ row }">
            <el-tag :type="reportStatusType(row.status)" effect="light">
              {{ reportStatusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="提交时间" min-width="142">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>

        <el-table-column label="操作" width="148" fixed="right">
          <template #default="{ row }">
            <span v-if="row.status !== 'PENDING'" class="muted-text">已处理</span>
            <span v-else-if="isRelated(row)" class="admin-report-self">参与举报，不能处理</span>
            <div v-else class="inline-actions admin-report-actions">
              <el-button
                type="primary"
                size="small"
                plain
                @click="openReviewDialog(row, 'UPHELD')"
              >
                举报成立
              </el-button>
              <el-button size="small" plain @click="openReviewDialog(row, 'DISMISSED')">
                驳回
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <div v-if="total > 0" class="table-pagination admin-report-pagination">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="size"
          :page-sizes="[10, 20, 50]"
          :total="total"
          layout="total, sizes, prev, pager, next"
          background
          @current-change="handlePage"
          @size-change="handleSize"
        />
      </div>
    </section>

    <el-dialog
      v-model="dialog.visible"
      :title="dialogTitle"
      width="560px"
      append-to-body
      :close-on-click-modal="false"
      class="admin-report-dialog"
    >
      <template v-if="dialog.report">
        <p class="order-dialog-tip">{{ dialogHint }}</p>

        <div class="admin-report-dialog-summary">
          <div>
            <span class="muted-text">被举报对象：</span>
            <strong>
              {{ reportTargetTypeLabel(dialog.report.targetType) }} ·
              {{ dialog.report.targetTitle || '—' }}
            </strong>
          </div>
          <div>
            <span class="muted-text">举报人：</span>{{ dialog.report.reporterNickname }}
            <span class="muted-text"> · 被举报归属：</span>{{ dialog.report.targetOwnerNickname }}
          </div>
          <div>
            <span class="muted-text">举报原因：</span>{{ reportReasonLabel(dialog.report.reason) }}
          </div>
          <div class="admin-report-dialog-description">
            <span class="muted-text">举报说明：</span>{{ dialog.report.description }}
          </div>
        </div>

        <el-form label-position="top">
          <el-form-item label="处理说明" required>
            <el-input
              v-model="dialog.note"
              type="textarea"
              :rows="4"
              maxlength="300"
              show-word-limit
              :placeholder="
                dialog.decision === 'UPHELD'
                  ? '请填写认定举报成立的依据和处理说明（1–300 字）'
                  : '请填写不予成立的理由和处理说明（1–300 字）'
              "
            />
          </el-form-item>
        </el-form>
      </template>

      <template #footer>
        <div class="inline-actions reject-dialog-actions">
          <el-button @click="dialog.visible = false">取消</el-button>
          <el-button
            :type="dialog.decision === 'UPHELD' ? 'danger' : 'primary'"
            :loading="dialog.submitting"
            @click="submitReview"
          >
            {{ dialogSubmitText }}
          </el-button>
        </div>
      </template>
    </el-dialog>
  </section>
</template>
