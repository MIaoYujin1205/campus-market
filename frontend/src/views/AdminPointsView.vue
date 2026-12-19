<script setup>
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'

import http, { fetchCsrf } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import {
  formatDateTime,
  pointsRequestStatusLabel,
  pointsRequestStatusType,
} from '@/utils/labels'

const router = useRouter()
const auth = useAuthStore()

const activeType = ref('recharges')
const loading = ref(false)
const list = ref([])
const page = reactive({ page: 1, size: 20, total: 0 })
const filters = reactive({ status: '', keyword: '' })
const busyId = ref(null)
const busyAction = ref('')

const rejectDialog = reactive({ visible: false, reason: '' })
const rejectFormRef = ref(null)
const rejectRow = ref(null)

const typeName = computed(() => (activeType.value === 'recharges' ? '充值' : '提现'))
const currentPath = computed(() =>
  activeType.value === 'recharges' ? '/admin/points/recharges' : '/admin/points/withdrawals',
)
const rejectRules = {
  reason: [
    { required: true, message: '驳回时必须填写驳回原因', trigger: 'blur' },
    { max: 300, message: '驳回原因不能超过 300 字', trigger: 'blur' },
  ],
}
const statusOptions = [
  { value: '', label: '全部状态' },
  { value: 'PENDING', label: '待审核' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' },
]

function formatPoints(value) {
  return Number(value ?? 0).toLocaleString('zh-CN')
}

function isSelf(row) {
  return Number(row.userId) === Number(auth.user?.id)
}

async function redirectToLogin() {
  auth.setUser(null)
  await router.replace({ name: 'login', query: { redirect: '/admin/points' } })
}

async function handleError(error) {
  if (error?.status === 401) {
    await redirectToLogin()
    return
  }
  if (error?.status === 403) {
    ElMessage.error('无管理员权限，无法访问积分审核')
    return
  }
  ElMessage.error(error?.message || '操作失败，请稍后重试')
}

async function loadList() {
  loading.value = true
  try {
    const data = await http.get(currentPath.value, {
      params: {
        status: filters.status || undefined,
        keyword: filters.keyword.trim() || undefined,
        page: page.page,
        size: page.size,
      },
    })
    list.value = data.items ?? []
    page.page = data.page ?? page.page
    page.size = data.size ?? page.size
    page.total = data.total ?? 0
    if (!list.value.length && page.total > 0 && page.page > 1) {
      page.page -= 1
      await loadList()
    }
  } catch (error) {
    await handleError(error)
  } finally {
    loading.value = false
  }
}

async function switchType(type) {
  if (activeType.value === type) {
    return
  }
  activeType.value = type
  filters.status = ''
  filters.keyword = ''
  page.page = 1
  await loadList()
}

async function handleSearch() {
  page.page = 1
  await loadList()
}

async function handleReset() {
  filters.status = ''
  filters.keyword = ''
  page.page = 1
  await loadList()
}

async function handlePage(pageNumber) {
  page.page = pageNumber
  await loadList()
}

async function handleSize(size) {
  page.size = size
  page.page = 1
  await loadList()
}

async function approve(row) {
  if (busyId.value) {
    return
  }
  const isRecharge = activeType.value === 'recharges'
  const message = isRecharge
    ? `确认通过 ${row.userNickname} 的模拟充值申请 ${formatPoints(row.amount)} 积分？通过后会向可用积分发放，充值积分不可提现；不产生真实扣款。`
    : `确认通过 ${row.userNickname} 的模拟提现申请 ${formatPoints(row.amount)} 积分？通过后冻结积分记为模拟提现完成；不产生真实打款。`
  try {
    await ElMessageBox.confirm(message, `通过模拟${typeName.value}申请`, {
      confirmButtonText: '确认通过',
      cancelButtonText: '取消',
      type: 'warning',
    })
  } catch {
    return
  }
  busyId.value = row.id
  busyAction.value = 'approve'
  try {
    await fetchCsrf()
    await http.post(`${currentPath.value}/${row.id}/review`, { decision: 'APPROVE', reason: '' })
    ElMessage.success(`已通过该模拟${typeName.value}申请`)
    await loadList()
  } catch (error) {
    await handleError(error)
  } finally {
    busyId.value = null
    busyAction.value = ''
  }
}

async function openReject(row) {
  rejectRow.value = row
  rejectDialog.reason = ''
  rejectDialog.visible = true
  await nextTick()
  rejectFormRef.value?.clearValidate()
}

async function submitReject() {
  if (!rejectFormRef.value || !rejectRow.value || busyId.value) {
    return
  }
  try {
    await rejectFormRef.value.validate()
  } catch {
    return
  }
  busyId.value = rejectRow.value.id
  busyAction.value = 'reject'
  try {
    await fetchCsrf()
    await http.post(`${currentPath.value}/${rejectRow.value.id}/review`, {
      decision: 'REJECT',
      reason: rejectDialog.reason.trim(),
    })
    ElMessage.success(`已驳回该模拟${typeName.value}申请`)
    rejectDialog.visible = false
    await loadList()
  } catch (error) {
    await handleError(error)
  } finally {
    busyId.value = null
    busyAction.value = ''
  }
}

onMounted(loadList)
</script>

<template>
  <section class="admin-points-page">
    <div class="page-head">
      <div class="page-intro">
        <h1>积分审核</h1>
        <p>
          管理员审核学生的模拟充值、模拟提现申请。审核通过或驳回都会写入审计日志；
          充值积分不可提现，只有演示销售所得可申请提现，审核人不能审核自己的申请。
        </p>
      </div>
      <div class="inline-actions page-head-actions">
        <el-button type="primary" plain @click="router.push('/admin')">总览</el-button>
        <el-button plain @click="router.push('/admin/reports')">举报处理</el-button>
        <el-button plain @click="router.push('/admin/items')">商品审核</el-button>
        <el-button plain @click="router.push('/admin/users')">用户管理</el-button>
        <el-button plain @click="router.push('/admin/orders')">订单管理</el-button>
      </div>
    </div>

    <div class="note-box admin-note">
      <strong>演示声明：</strong>
      所有充值、提现申请均为模拟，不产生真实扣款或真实打款。通过充值申请后才会发放模拟积分；
      通过提现申请只是把已冻结的模拟积分记为提现完成；驳回提现会把冻结积分解冻回可用余额。
      充值积分不计入可提现额度，用户之间不能直接转账。
    </div>

    <div class="admin-points-type-tabs" role="tablist" aria-label="审核类型">
      <button
        class="admin-points-type-tab"
        :class="{ active: activeType === 'recharges' }"
        role="tab"
        :aria-selected="activeType === 'recharges'"
        type="button"
        @click="switchType('recharges')"
      >
        模拟充值审核
      </button>
      <button
        class="admin-points-type-tab"
        :class="{ active: activeType === 'withdrawals' }"
        role="tab"
        :aria-selected="activeType === 'withdrawals'"
        type="button"
        @click="switchType('withdrawals')"
      >
        模拟提现审核
      </button>
    </div>

    <div class="table-card">
      <div class="table-toolbar admin-points-toolbar">
        <div class="inline-actions admin-points-filters">
          <el-select
            v-model="filters.status"
            clearable
            placeholder="全部状态"
            class="admin-points-status"
            aria-label="按申请状态筛选"
          >
            <el-option
              v-for="option in statusOptions"
              :key="option.value"
              :label="option.label"
              :value="option.value"
            />
          </el-select>
          <el-input
            v-model="filters.keyword"
            clearable
            placeholder="搜索用户昵称或邮箱"
            class="admin-points-keyword"
            aria-label="搜索用户昵称或邮箱"
            @keyup.enter="handleSearch"
          />
          <el-button type="primary" :loading="loading" @click="handleSearch">搜索</el-button>
          <el-button plain @click="handleReset">重置</el-button>
        </div>
        <span class="muted-text">共 {{ page.total }} 条{{ typeName }}申请</span>
      </div>

      <div class="admin-points-table-wrap">
        <el-table
          v-loading="loading"
          :data="list"
          stripe
          class="admin-table admin-points-table"
          row-key="id"
        >
          <el-table-column label="申请人" min-width="200">
            <template #default="{ row }">
              <div class="admin-points-user">
                <strong>{{ row.userNickname }}</strong>
                <span class="muted-text">#{{ row.userId }} · {{ row.userEmail }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="申请积分" width="90">
            <template #default="{ row }">{{ formatPoints(row.amount) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="95">
            <template #default="{ row }">
              <el-tag :type="pointsRequestStatusType(row.status)" effect="plain">
                {{ pointsRequestStatusLabel(row.status) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="提交时间" width="140">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="审核时间" width="140">
            <template #default="{ row }">{{ formatDateTime(row.reviewedAt) }}</template>
          </el-table-column>
          <el-table-column label="驳回原因" min-width="165">
            <template #default="{ row }">
              <span v-if="row.status === 'REJECTED' && row.rejectReason" class="admin-points-reason">
                {{ row.rejectReason }}
              </span>
              <span v-else class="muted-text">—</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="132" fixed="right">
            <template #default="{ row }">
              <span v-if="isSelf(row)" class="muted-text admin-points-self">当前账号申请</span>
              <div v-else-if="row.status === 'PENDING'" class="inline-actions admin-points-actions">
                <el-button
                  type="success"
                  plain
                  size="small"
                  :loading="busyId === row.id && busyAction === 'approve'"
                  :disabled="busyId !== null"
                  @click="approve(row)"
                >
                  通过
                </el-button>
                <el-button
                  type="danger"
                  plain
                  size="small"
                  :loading="busyId === row.id && busyAction === 'reject'"
                  :disabled="busyId !== null"
                  @click="openReject(row)"
                >
                  驳回
                </el-button>
              </div>
              <span v-else class="muted-text">—</span>
            </template>
          </el-table-column>
          <template #empty>
            <div class="empty-state">当前筛选条件下没有{{ typeName }}申请。</div>
          </template>
        </el-table>
      </div>

      <el-pagination
        v-if="page.total > 0"
        :current-page="page.page"
        :page-size="page.size"
        :page-sizes="[10, 20, 50]"
        :total="page.total"
        layout="total, sizes, prev, pager, next"
        background
        class="table-pagination admin-points-pagination"
        @current-change="handlePage"
        @size-change="handleSize"
      />
    </div>

    <el-dialog
      v-model="rejectDialog.visible"
      :title="`驳回模拟${typeName}申请`"
      width="520px"
      destroy-on-close
    >
      <div class="reject-dialog-tip">
        申请人：<strong>{{ rejectRow?.userNickname }}（{{ rejectRow?.userEmail }}）</strong>，申请
        <strong>{{ formatPoints(rejectRow?.amount) }}</strong> 积分。
        驳回后，用户会在“积分账户”中看到原因；充值申请不会发放积分，提现申请的冻结积分会解冻。
      </div>
      <el-form ref="rejectFormRef" :model="rejectDialog" :rules="rejectRules" label-position="top">
        <el-form-item label="驳回原因" prop="reason">
          <el-input
            v-model="rejectDialog.reason"
            type="textarea"
            :rows="4"
            maxlength="300"
            show-word-limit
            placeholder="请说明驳回原因（1–300 字），用户可在积分账户中看到。"
            aria-label="驳回原因"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="inline-actions reject-dialog-actions">
          <el-button :disabled="busyId !== null" @click="rejectDialog.visible = false">取消</el-button>
          <el-button
            type="danger"
            :loading="busyId === rejectRow?.id && busyAction === 'reject'"
            :disabled="busyId !== null"
            @click="submitReject"
          >
            确认驳回
          </el-button>
        </div>
      </template>
    </el-dialog>
  </section>
</template>
