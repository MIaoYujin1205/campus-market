<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'

import http, { fetchCsrf } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import {
  formatDateTime,
  orderActionLabel,
  orderStatusLabel,
  orderStatusType,
} from '@/utils/labels'

const auth = useAuthStore()
const router = useRouter()

const status = ref('')
const keyword = ref('')
const appliedKeyword = ref('')
const page = ref(1)
const size = ref(20)
const total = ref(0)
const orders = ref([])
const loading = ref(false)
const loadError = ref('')
const actingKey = ref('')

const rejectDialog = reactive({
  visible: false,
  order: null,
  reason: '',
  submitting: false,
})

const statusOptions = [
  { value: '', label: '全部状态' },
  { value: 'CREATED', label: '待支付' },
  { value: 'PAID', label: '已支付' },
  { value: 'DELIVERED', label: '已交付' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'REFUNDING', label: '退款审核中' },
  { value: 'REFUNDED', label: '已退款' },
  { value: 'CANCELLED', label: '已取消' },
]

const rejectDialogTitle = computed(() => '驳回退款申请')
const rejectDialogOrderText = computed(() => {
  const order = rejectDialog.order
  if (!order) {
    return ''
  }
  return `订单 ${order.orderNo} · ${order.itemTitle} · 买家 ${order.buyerNickname} / 卖家 ${order.sellerNickname} · 申请退款 ${order.amount} 模拟积分`
})

function handleAuthError(error) {
  if (error?.status === 401) {
    auth.setUser(null)
    router.replace({ name: 'login', query: { redirect: '/admin/orders' } })
    return true
  }
  if (error?.status === 403) {
    loadError.value = '当前账号没有管理员权限，无法访问订单管理。'
    return true
  }
  return false
}

async function loadOrders() {
  loading.value = true
  loadError.value = ''
  try {
    const data = await http.get('/admin/orders', {
      params: {
        status: status.value || undefined,
        keyword: appliedKeyword.value || undefined,
        page: page.value,
        size: size.value,
      },
    })
    const items = data.items ?? []
    total.value = Number(data.total ?? 0)

    if (items.length === 0 && page.value > 1 && total.value > 0) {
      page.value = Math.max(1, Math.ceil(total.value / size.value))
      await loadOrders()
      return
    }

    page.value = Number(data.page ?? page.value)
    size.value = Number(data.size ?? size.value)
    orders.value = items
  } catch (error) {
    if (!handleAuthError(error)) {
      loadError.value = error?.message || '订单加载失败，请稍后再试。'
    }
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  appliedKeyword.value = keyword.value.trim()
  page.value = 1
  loadOrders()
}

function handleReset() {
  status.value = ''
  keyword.value = ''
  appliedKeyword.value = ''
  page.value = 1
  loadOrders()
}

async function handlePage(nextPage) {
  page.value = nextPage
  await loadOrders()
}

async function handleSize(nextSize) {
  size.value = nextSize
  page.value = 1
  await loadOrders()
}

function isParticipant(order) {
  const userId = Number(auth.user?.id)
  return Number(order.buyerId) === userId || Number(order.sellerId) === userId
}

function isActing(order, action) {
  return actingKey.value === `${order.id}:${action}`
}

async function confirmAction(message, title, confirmButtonText) {
  try {
    await ElMessageBox.confirm(message, title, {
      type: 'warning',
      confirmButtonText,
      cancelButtonText: '取消',
    })
    return true
  } catch {
    return false
  }
}

function actionError(error, fallback) {
  if (handleAuthError(error)) {
    return
  }
  ElMessage.error(error?.message || fallback)
  if (error?.status === 404 || error?.status === 409) {
    loadOrders()
  }
}

async function approveRefund(order) {
  if (actingKey.value) {
    return
  }
  const ok = await confirmAction(
    `确认同意该退款申请？审核通过后，平台托管的 ${order.amount} 模拟积分将退回买家，商品会恢复在售，订单变为已退款。此操作会写入管理员审计日志。`,
    '同意退款申请',
    '确认通过',
  )
  if (!ok) {
    return
  }
  actingKey.value = `${order.id}:approve-refund`
  try {
    await fetchCsrf()
    await http.post(`/admin/orders/${order.id}/refund-review`, {
      decision: 'APPROVE',
      reason: '',
    })
    ElMessage.success('已同意退款，模拟积分已退回买家')
    await loadOrders()
  } catch (error) {
    actionError(error, '同意退款失败，请稍后再试')
  } finally {
    actingKey.value = ''
  }
}

function openRejectDialog(order) {
  rejectDialog.visible = true
  rejectDialog.order = order
  rejectDialog.reason = ''
}

async function submitReject() {
  if (rejectDialog.submitting) {
    return
  }
  const reason = rejectDialog.reason.trim()
  if (!reason) {
    ElMessage.warning('驳回退款申请时必须填写原因')
    return
  }
  if (reason.length > 300) {
    ElMessage.warning('驳回原因不能超过 300 个字符')
    return
  }
  rejectDialog.submitting = true
  const order = rejectDialog.order
  try {
    await fetchCsrf()
    await http.post(`/admin/orders/${order.id}/refund-review`, {
      decision: 'REJECT',
      reason,
    })
    ElMessage.success('已驳回退款申请，订单已恢复原状态')
    rejectDialog.visible = false
    await loadOrders()
  } catch (error) {
    actionError(error, '驳回退款失败，请稍后再试')
  } finally {
    rejectDialog.submitting = false
  }
}

function orderLogOperator(log, order) {
  if (log.operatorId == null) {
    return '系统'
  }
  if (log.operatorId === order.buyerId) {
    return '买家操作'
  }
  if (log.operatorId === order.sellerId) {
    return '卖家操作'
  }
  return '管理员操作'
}

onMounted(loadOrders)
</script>

<template>
  <section class="admin-orders-page">
    <div class="page-head">
      <div class="page-intro">
        <h1>订单管理</h1>
        <p>
          管理员可以查看全部模拟积分订单并处理退款申请。审核通过或驳回都会写入审计日志；
          管理员不能审核自己作为买家或卖家参与的订单。
        </p>
      </div>
      <div class="inline-actions page-head-actions">
        <el-button type="primary" plain @click="router.push('/admin')">总览</el-button>
        <el-button plain @click="router.push('/admin/reports')">举报处理</el-button>
        <el-button plain @click="router.push('/admin/users')">用户管理</el-button>
        <el-button plain @click="router.push('/admin/items')">商品审核</el-button>
        <el-button plain @click="router.push('/admin/points')">积分审核</el-button>
      </div>
    </div>

    <div class="note-box admin-note">
      <strong>演示边界：</strong>
      订单中的积分与资金全部为模拟。通过退款后，托管的模拟积分退回买家且商品恢复在售；
      驳回必须填写原因并恢复申请退款前的订单状态。在这里不会发起真实退款、打款或资金结算。
    </div>

    <div class="card table-card admin-orders-card">
      <div class="table-toolbar admin-order-toolbar">
        <div class="inline-actions admin-orders-filters">
          <el-select
            v-model="status"
            class="admin-order-status"
            aria-label="按订单状态筛选"
            placeholder="全部状态"
            @change="handleSearch"
          >
            <el-option
              v-for="option in statusOptions"
              :key="option.value"
              :label="option.label"
              :value="option.value"
            />
          </el-select>
          <el-input
            v-model="keyword"
            class="admin-order-keyword"
            placeholder="搜索订单号"
            clearable
            @keyup.enter="handleSearch"
          />
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button plain @click="handleReset">重置</el-button>
        </div>
        <span class="muted-text">共 {{ total }} 条订单</span>
      </div>

      <div v-if="loadError" class="note-box admin-order-error-note">
        <strong>加载失败：</strong>{{ loadError }}
        <el-button size="small" plain @click="loadOrders">重试</el-button>
      </div>

      <el-table
        v-loading="loading"
        :data="orders"
        class="admin-table admin-orders-table"
        row-key="id"
      >
        <el-table-column type="expand" width="44">
          <template #default="{ row }">
            <div class="admin-order-detail">
              <div class="admin-order-detail-grid">
                <div>
                  <span class="admin-order-detail-label">订单 ID</span>
                  <span>#{{ row.id }}</span>
                </div>
                <div>
                  <span class="admin-order-detail-label">创建时间</span>
                  <span>{{ formatDateTime(row.createdAt) }}</span>
                </div>
                <div v-if="row.paidAt">
                  <span class="admin-order-detail-label">支付时间</span>
                  <span>{{ formatDateTime(row.paidAt) }}</span>
                </div>
                <div v-if="row.deliveredAt">
                  <span class="admin-order-detail-label">交付时间</span>
                  <span>{{ formatDateTime(row.deliveredAt) }}</span>
                </div>
                <div v-if="row.completedAt">
                  <span class="admin-order-detail-label">完成时间</span>
                  <span>{{ formatDateTime(row.completedAt) }}</span>
                </div>
                <div v-if="row.cancelledAt">
                  <span class="admin-order-detail-label">取消时间</span>
                  <span>{{ formatDateTime(row.cancelledAt) }}</span>
                </div>
                <div v-if="row.refundedAt">
                  <span class="admin-order-detail-label">退款时间</span>
                  <span>{{ formatDateTime(row.refundedAt) }}</span>
                </div>
              </div>

              <div v-if="row.cancelReason" class="note-box admin-order-reason-box">
                <strong>取消原因：</strong>{{ row.cancelReason }}
              </div>
              <div v-if="row.refundReason" class="note-box admin-order-reason-box">
                <strong>退款申请：</strong>{{ row.refundReason }}
                <template v-if="row.refundReviewNote">
                  <br />
                  <strong>审核说明：</strong>{{ row.refundReviewNote }}
                </template>
              </div>

              <h4 class="admin-order-expand-title">
                订单状态日志（{{ row.logs?.length ?? 0 }}）
              </h4>
              <ol v-if="row.logs?.length" class="order-log-list">
                <li v-for="log in row.logs" :key="log.id" class="order-log-item">
                  <div class="order-log-head">
                    <strong>{{ orderActionLabel(log.action) }}</strong>
                    <span class="order-log-transition">
                      {{ log.fromStatus ? `${orderStatusLabel(log.fromStatus)} → ` : '' }}{{ orderStatusLabel(log.toStatus) }}
                    </span>
                    <span class="muted-text">{{ formatDateTime(log.createdAt) }}</span>
                  </div>
                  <p class="order-log-note">
                    {{ log.note || '—' }}
                    <span class="muted-text">· {{ orderLogOperator(log, row) }}</span>
                  </p>
                </li>
              </ol>
              <p v-else class="muted-text">暂无状态日志。</p>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="订单号" min-width="160">
          <template #default="{ row }">
            <span class="admin-order-no">{{ row.orderNo }}</span>
          </template>
        </el-table-column>

        <el-table-column label="商品" min-width="210">
          <template #default="{ row }">
            <div class="admin-order-item">
              <img
                v-if="row.itemCoverUrl"
                class="admin-order-cover"
                :src="row.itemCoverUrl"
                :alt="row.itemTitle"
              />
              <div v-else class="admin-order-cover-placeholder">无图</div>
              <span class="admin-order-title">{{ row.itemTitle }}</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="买家 / 卖家" min-width="120">
          <template #default="{ row }">
            <div class="admin-order-party">
              <span>{{ row.buyerNickname }} <small>（买家）</small></span>
              <span>{{ row.sellerNickname }} <small>（卖家）</small></span>
              <el-tag
                v-if="isParticipant(row)"
                size="small"
                type="warning"
                effect="plain"
              >
                我参与的交易
              </el-tag>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="积分" width="76" align="right">
          <template #default="{ row }">
            <span class="admin-order-amount">{{ row.amount }}</span>
          </template>
        </el-table-column>

        <el-table-column label="状态" width="104">
          <template #default="{ row }">
            <el-tag :type="orderStatusType(row.status)" effect="light" round>
              {{ orderStatusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="创建时间" min-width="140">
          <template #default="{ row }">
            <span class="muted-text">{{ formatDateTime(row.createdAt) }}</span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="128" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 'REFUNDING'">
              <div
                v-if="isParticipant(row)"
                class="admin-order-self"
              >
                参与交易，不能审核
              </div>
              <div v-else class="inline-actions admin-order-actions">
                <el-button
                  size="small"
                  type="primary"
                  plain
                  :loading="isActing(row, 'approve-refund')"
                  :disabled="Boolean(actingKey) && !isActing(row, 'approve-refund')"
                  @click="approveRefund(row)"
                >
                  同意退款
                </el-button>
                <el-button
                  size="small"
                  type="danger"
                  plain
                  :disabled="Boolean(actingKey)"
                  @click="openRejectDialog(row)"
                >
                  驳回退款
                </el-button>
              </div>
            </template>
            <span v-else class="muted-text">—</span>
          </template>
        </el-table-column>

        <template #empty>
          <div class="empty-state admin-order-empty">
            {{ loading ? '正在加载订单...' : '当前筛选条件下没有订单。' }}
          </div>
        </template>
      </el-table>

      <div v-if="total > 0" class="table-pagination admin-orders-pagination">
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
    </div>

    <el-dialog
      v-model="rejectDialog.visible"
      :title="rejectDialogTitle"
      width="520px"
      append-to-body
      :close-on-click-modal="false"
    >
      <p class="reject-dialog-tip">
        {{ rejectDialogOrderText }}
      </p>
      <p class="muted-text admin-reject-hint">
        驳回后订单会回到申请退款前的状态，商品保持交易中，不会退回模拟积分。
        驳回原因会告知买家并写入状态日志及管理员审计日志。
      </p>
      <el-form label-position="top">
        <el-form-item label="驳回原因" required>
          <el-input
            v-model="rejectDialog.reason"
            type="textarea"
            :rows="4"
            maxlength="300"
            show-word-limit
            placeholder="请说明需要买家或卖家补充的内容，例如商品实际成色与描述一致、可继续交付等（1–300 字）"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="inline-actions reject-dialog-actions">
          <el-button @click="rejectDialog.visible = false">取消</el-button>
          <el-button
            type="primary"
            :loading="rejectDialog.submitting"
            @click="submitReject"
          >
            确认驳回
          </el-button>
        </div>
      </template>
    </el-dialog>
  </section>
</template>
