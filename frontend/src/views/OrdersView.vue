<script setup>
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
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
const route = useRoute()
const router = useRouter()

const initialRole = route.query.role === 'seller' ? 'seller' : 'buyer'
const initialId = Number(route.query.id)
const focusedOrderId = ref(Number.isFinite(initialId) && initialId > 0 ? initialId : null)

const role = ref(initialRole)
const status = ref('')
const page = ref(1)
const size = ref(10)
const total = ref(0)
const orders = ref([])
const loading = ref(false)
const loadError = ref('')
const actingKey = ref('')

const refundDialog = reactive({
  visible: false,
  order: null,
  mode: 'request',
  reason: '',
  submitting: false,
})

const reviewDialog = reactive({
  visible: false,
  order: null,
  rating: 0,
  content: '',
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

const refundDialogTitle = computed(() =>
  refundDialog.mode === 'request' ? '申请退款' : '驳回退款申请',
)
const refundDialogHint = computed(() =>
  refundDialog.mode === 'request'
    ? '退款申请提交后由卖家或管理员审核。同意后托管积分会退回您的可用余额；驳回后会恢复申请前的订单状态。'
    : '驳回退款申请必须填写原因。驳回后订单会恢复到申请退款前的状态，商品仍为交易中。',
)
const refundSubmitText = computed(() =>
  refundDialog.mode === 'request' ? '提交退款申请' : '确认驳回',
)
const refundPlaceholder = computed(() =>
  refundDialog.mode === 'request'
    ? '请说明退款原因，例如商品与描述不符、无法完成交付等（1–300 字）'
    : '请说明驳回原因，例如商品实际成色与描述一致、可继续交付等（1–300 字）',
)
const reviewTargetLabel = computed(() => (role.value === 'buyer' ? '卖家' : '买家'))

function handleAuthError(error) {
  if (error?.status === 401) {
    auth.setUser(null)
    router.replace({ name: 'login', query: { redirect: '/orders' } })
    return true
  }
  return false
}

async function loadOrders({ focus = false } = {}) {
  loading.value = true
  loadError.value = ''
  try {
    const data = await http.get('/orders', {
      params: {
        role: role.value,
        status: status.value || undefined,
        page: page.value,
        size: size.value,
      },
    })
    const items = data.items ?? []
    total.value = Number(data.total ?? 0)

    if (items.length === 0 && page.value > 1 && total.value > 0) {
      page.value = Math.max(1, Math.ceil(total.value / size.value))
      await loadOrders({ focus })
      return
    }

    page.value = Number(data.page ?? page.value)
    size.value = Number(data.size ?? size.value)
    orders.value = items

    if (focus && focusedOrderId.value) {
      await nextTick()
      const target = document.querySelector(
        `[data-order-id="${focusedOrderId.value}"]`,
      )
      target?.scrollIntoView({ behavior: 'smooth', block: 'center' })
    }
  } catch (error) {
    if (!handleAuthError(error)) {
      loadError.value = error?.message || '订单加载失败，请稍后再试。'
    }
  } finally {
    loading.value = false
  }
}

async function switchRole(nextRole) {
  if (role.value === nextRole) {
    return
  }
  role.value = nextRole
  focusedOrderId.value = null
  page.value = 1
  await loadOrders()
}

function handleStatusChange() {
  page.value = 1
  loadOrders()
}

function resetFilters() {
  status.value = ''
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

async function payOrder(order) {
  if (actingKey.value) {
    return
  }
  const ok = await confirmAction(
    `确认使用 ${order.amount} 模拟积分支付订单 ${order.orderNo}？支付后积分会转入平台托管，直到您确认收货；不会产生真实扣款。`,
    '支付订单',
    '确认支付',
  )
  if (!ok) {
    return
  }
  actingKey.value = `${order.id}:pay`
  try {
    await fetchCsrf()
    await http.post(`/orders/${order.id}/pay`)
    ElMessage.success('支付成功，模拟积分已进入平台托管')
    await loadOrders()
  } catch (error) {
    actionError(error, '订单支付失败，请稍后再试')
  } finally {
    actingKey.value = ''
  }
}

async function cancelOrder(order) {
  if (actingKey.value) {
    return
  }
  const ok = await confirmAction(
    '取消后订单将关闭，锁定商品会恢复在售。只有在未支付且未超时的订单上可以取消。',
    '取消订单',
    '取消订单',
  )
  if (!ok) {
    return
  }
  actingKey.value = `${order.id}:cancel`
  try {
    await fetchCsrf()
    await http.post(`/orders/${order.id}/cancel`)
    ElMessage.success('订单已取消，商品已恢复在售')
    await loadOrders()
  } catch (error) {
    actionError(error, '订单取消失败，请稍后再试')
  } finally {
    actingKey.value = ''
  }
}

async function deliverOrder(order) {
  if (actingKey.value) {
    return
  }
  const ok = await confirmAction(
    '确认已将商品交付给买家？交付后买家可以确认收货；若买家申请退款，您需要处理退款申请。',
    '标记已交付',
    '确认已交付',
  )
  if (!ok) {
    return
  }
  actingKey.value = `${order.id}:deliver`
  try {
    await fetchCsrf()
    await http.post(`/orders/${order.id}/deliver`)
    ElMessage.success('已标记为已交付，等待买家确认收货')
    await loadOrders()
  } catch (error) {
    actionError(error, '标记交付失败，请稍后再试')
  } finally {
    actingKey.value = ''
  }
}

async function confirmReceipt(order) {
  if (actingKey.value) {
    return
  }
  const ok = await confirmAction(
    `确认已经收到商品？确认后平台托管的 ${order.amount} 模拟积分会结算给卖家，订单将完成。`,
    '确认收货',
    '确认收货',
  )
  if (!ok) {
    return
  }
  actingKey.value = `${order.id}:confirm`
  try {
    await fetchCsrf()
    await http.post(`/orders/${order.id}/confirm`)
    ElMessage.success('已确认收货，托管模拟积分已结算给卖家')
    await loadOrders()
  } catch (error) {
    actionError(error, '确认收货失败，请稍后再试')
  } finally {
    actingKey.value = ''
  }
}

async function approveRefund(order) {
  if (actingKey.value) {
    return
  }
  const ok = await confirmAction(
    `同意退款后，平台托管的 ${order.amount} 模拟积分会退回给买家，商品会恢复在售。`,
    '同意退款',
    '同意退款',
  )
  if (!ok) {
    return
  }
  actingKey.value = `${order.id}:approve-refund`
  try {
    await fetchCsrf()
    await http.post(`/orders/${order.id}/refund-review`, {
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

function openRefundDialog(order, mode) {
  refundDialog.visible = true
  refundDialog.order = order
  refundDialog.mode = mode
  refundDialog.reason = ''
}

async function submitRefundDialog() {
  if (refundDialog.submitting) {
    return
  }
  const reason = refundDialog.reason.trim()
  if (!reason) {
    ElMessage.warning(
      refundDialog.mode === 'request'
        ? '请填写退款原因'
        : '驳回退款申请时必须填写原因',
    )
    return
  }
  if (reason.length > 300) {
    ElMessage.warning('原因不能超过 300 个字符')
    return
  }
  refundDialog.submitting = true
  const order = refundDialog.order
  try {
    await fetchCsrf()
    if (refundDialog.mode === 'request') {
      await http.post(`/orders/${order.id}/refund-request`, { reason })
      ElMessage.success('退款申请已提交，等待卖家或管理员处理')
    } else {
      await http.post(`/orders/${order.id}/refund-review`, {
        decision: 'REJECT',
        reason,
      })
      ElMessage.success('已驳回退款申请，订单已恢复原状态')
    }
    refundDialog.visible = false
    await loadOrders()
  } catch (error) {
    actionError(error, '提交失败，请稍后再试')
  } finally {
    refundDialog.submitting = false
  }
}

function hasReviewed(order) {
  return role.value === 'buyer' ? Boolean(order.buyerReviewed) : Boolean(order.sellerReviewed)
}

function openReviewDialog(order) {
  reviewDialog.order = order
  reviewDialog.rating = 0
  reviewDialog.content = ''
  reviewDialog.visible = true
}

async function submitReviewDialog() {
  if (reviewDialog.submitting || !reviewDialog.order) {
    return
  }
  if (!reviewDialog.rating) {
    ElMessage.warning('请选择评分')
    return
  }
  const content = reviewDialog.content.trim()
  if (content.length > 300) {
    ElMessage.warning('评价内容不能超过 300 个字符')
    return
  }
  reviewDialog.submitting = true
  const order = reviewDialog.order
  try {
    await fetchCsrf()
    await http.post(`/orders/${order.id}/review`, {
      rating: reviewDialog.rating,
      content,
    })
    ElMessage.success('评价已提交，信用分与通知已同步更新')
    reviewDialog.visible = false
    await loadOrders()
  } catch (error) {
    actionError(error, '评价提交失败，请稍后再试')
    if (error?.status === 404 || error?.status === 409) {
      reviewDialog.visible = false
    }
  } finally {
    reviewDialog.submitting = false
  }
}

function contactText(contact) {
  if (!contact) {
    return ''
  }
  const parts = []
  if (contact.wechat) parts.push(`微信：${contact.wechat}`)
  if (contact.qq) parts.push(`QQ：${contact.qq}`)
  if (contact.phone) parts.push(`手机：${contact.phone}`)
  return parts.join(' · ')
}

function statusHint(order) {
  if (role.value === 'buyer') {
    switch (order.status) {
      case 'CREATED':
        return '请在 15 分钟内支付；超时未支付将自动取消并释放商品。'
      case 'PAID':
        return '已支付，积分在平台托管；等待卖家交付。如未收到商品，可申请退款。'
      case 'DELIVERED':
        return '卖家已标记交付。请核对商品后确认收货；交付满 7 天会自动确认并结算给卖家。'
      case 'REFUNDING':
        return '退款申请等待卖家或管理员处理；处理期间托管积分暂不结算。'
      case 'COMPLETED':
        return '订单已完成，托管积分已结算给卖家。可以评价本次交易。'
      case 'REFUNDED':
        return '退款已完成，托管积分已退回您的可用余额。'
      case 'CANCELLED':
        return '订单已取消，商品已恢复在售，未扣除任何积分。'
      default:
        return ''
    }
  }
  switch (order.status) {
    case 'CREATED':
      return '等待买家支付；未支付订单 15 分钟后自动取消并释放商品。'
    case 'PAID':
      return '买家已支付，积分在平台托管。请交付商品并标记已交付。'
    case 'DELIVERED':
      return '已标记交付，等待买家确认收货；交付满 7 天后会自动确认并结算。'
    case 'REFUNDING':
      return '买家申请退款，请同意或驳回并填写原因。'
    case 'COMPLETED':
      return '订单已完成，托管积分已结算至您的可用余额。可以评价本次交易。'
    case 'REFUNDED':
      return '退款已完成，订单结束，商品已恢复在售。'
    case 'CANCELLED':
      return '订单已取消，商品已恢复在售，未发生积分支付。'
    default:
      return ''
  }
}

function hasContact(order) {
  return Boolean(contactText(order.buyerContact) || contactText(order.sellerContact))
}

function orderTimes(order) {
  const times = [`创建 ${formatDateTime(order.createdAt)}`]
  if (order.paidAt) times.push(`支付 ${formatDateTime(order.paidAt)}`)
  if (order.deliveredAt) times.push(`交付 ${formatDateTime(order.deliveredAt)}`)
  if (order.completedAt) times.push(`完成 ${formatDateTime(order.completedAt)}`)
  if (order.cancelledAt) times.push(`取消 ${formatDateTime(order.cancelledAt)}`)
  if (order.refundedAt) times.push(`退款 ${formatDateTime(order.refundedAt)}`)
  return times
}

onMounted(() => loadOrders({ focus: Boolean(focusedOrderId.value) }))
</script>

<template>
  <section class="orders-page">
    <div class="page-head">
      <div class="page-intro">
        <h1>我的订单</h1>
        <p>
          这里展示您作为买家或卖家的模拟积分订单。下单后商品会先进入交易中，
          支付后积分由平台托管，确认收货后结算给卖家；全程不涉及真实资金。
        </p>
      </div>
      <div class="inline-actions page-head-actions">
        <el-button plain @click="router.push('/items')">去商品广场</el-button>
        <el-button type="primary" @click="router.push('/points')">查看积分账户</el-button>
      </div>
    </div>

    <div class="note-box order-demo-note">
      <strong>演示用途：</strong>
      订单中的“支付”“退款”只变更模拟积分账户。平台托管是指模拟积分转入平台
      ESCROW 账户；订单取消或全额退款时会退回，其他情况不会变成真实资金。
      已完成订单的买卖双方可相互评价一次；评价会影响演示信用分，并发送站内通知。
    </div>

    <div class="card order-toolbar">
      <div class="order-role-tabs" role="tablist" aria-label="订单角色">
        <button
          class="order-role-tab"
          :class="{ active: role === 'buyer' }"
          type="button"
          role="tab"
          :aria-selected="role === 'buyer'"
          @click="switchRole('buyer')"
        >
          我买到的
        </button>
        <button
          class="order-role-tab"
          :class="{ active: role === 'seller' }"
          type="button"
          role="tab"
          :aria-selected="role === 'seller'"
          @click="switchRole('seller')"
        >
          我卖出的
        </button>
      </div>

      <div class="order-filter-row">
        <el-select
          v-model="status"
          class="order-status-select"
          aria-label="按订单状态筛选"
          placeholder="全部状态"
          @change="handleStatusChange"
        >
          <el-option
            v-for="option in statusOptions"
            :key="option.value"
            :label="option.label"
            :value="option.value"
          />
        </el-select>
        <el-button plain @click="resetFilters">重置筛选</el-button>
        <el-button :loading="loading" @click="loadOrders()">刷新</el-button>
        <span class="muted-text order-total-text">共 {{ total }} 条订单</span>
      </div>
    </div>

    <div v-if="loadError" class="note-box order-error-note">
      <strong>加载失败：</strong>{{ loadError }}
      <el-button size="small" plain @click="loadOrders()">重试</el-button>
    </div>

    <div v-if="loading" class="empty-state order-loading">正在加载订单...</div>

    <template v-else-if="!loadError">
      <div v-if="orders.length === 0" class="card empty-state order-empty">
        <template v-if="role === 'buyer'">
          <p>还没有买到的订单。去商品广场看看其他同学发布的闲置物品吧。</p>
          <div class="inline-actions order-empty-actions">
            <el-button type="primary" @click="router.push('/items')">去商品广场</el-button>
          </div>
        </template>
        <template v-else>
          <p>还没有卖出的订单。发布一件商品，等待同学下单。</p>
          <div class="inline-actions order-empty-actions">
            <el-button type="primary" @click="router.push('/items/new')">发布商品</el-button>
          </div>
        </template>
      </div>

      <div v-else class="order-list">
        <article
          v-for="order in orders"
          :key="order.id"
          class="card order-card"
          :class="{ 'order-card-focused': order.id === focusedOrderId }"
          :data-order-id="order.id"
        >
          <div class="order-card-head">
            <div class="order-head-main">
              <span class="order-no">订单号 {{ order.orderNo }}</span>
              <span class="order-role-label">
                {{ role === 'buyer' ? '我是买家' : '我是卖家' }}
              </span>
            </div>
            <el-tag :type="orderStatusType(order.status)" effect="light" round>
              {{ orderStatusLabel(order.status) }}
            </el-tag>
          </div>

          <div class="order-card-body">
            <div class="order-cover-wrap">
              <img
                v-if="order.itemCoverUrl"
                class="order-cover"
                :src="order.itemCoverUrl"
                :alt="order.itemTitle"
              />
              <div v-else class="order-cover-placeholder">暂无图片</div>
            </div>

            <div class="order-main-info">
              <h2 class="order-title">{{ order.itemTitle }}</h2>
              <div class="order-parties">
                <span>
                  卖家：<router-link :to="`/users/${order.sellerId}`">{{ order.sellerNickname }}</router-link>
                </span>
                <span>
                  买家：<router-link :to="`/users/${order.buyerId}`">{{ order.buyerNickname }}</router-link>
                </span>
              </div>
              <p class="order-hint">{{ statusHint(order) }}</p>
              <div
                v-if="order.cancelReason"
                class="note-box order-cancel-note"
              >
                <strong>取消原因：</strong>{{ order.cancelReason }}
              </div>
              <div
                v-if="order.refundReason"
                class="note-box order-refund-note"
              >
                <strong>退款申请：</strong>{{ order.refundReason }}
                <template v-if="order.refundReviewNote">
                  <br />
                  <strong>审核说明：</strong>{{ order.refundReviewNote }}
                </template>
              </div>
            </div>

            <div class="order-price-side">
              <div class="order-amount">{{ order.amount }} <small>积分</small></div>
              <div class="order-times">
                <span v-for="item in orderTimes(order)" :key="item">{{ item }}</span>
              </div>
            </div>
          </div>

          <div v-if="hasContact(order)" class="order-contact-box">
            <h3>交易联系方式</h3>
            <p class="muted-text">
              只有在订单支付成功后才向交易双方展示，用于本笔订单的线下交付沟通。
            </p>
            <div class="order-contact-grid">
              <div>
                <span class="order-contact-label">卖家联系方式</span>
                <span>{{ contactText(order.sellerContact) || '卖家未填写联系方式' }}</span>
              </div>
              <div>
                <span class="order-contact-label">买家联系方式</span>
                <span>{{ contactText(order.buyerContact) || '买家未填写联系方式' }}</span>
              </div>
            </div>
          </div>
          <p v-else-if="order.status === 'CREATED'" class="muted-text order-contact-hint">
            支付成功后，这里会展示交易双方的联系方式；未支付订单不展示。
          </p>

          <details v-if="order.logs?.length" class="order-logs">
            <summary>查看订单状态日志（{{ order.logs.length }}）</summary>
            <ol class="order-log-list">
              <li v-for="log in order.logs" :key="log.id" class="order-log-item">
                <div class="order-log-head">
                  <strong>{{ orderActionLabel(log.action) }}</strong>
                  <span class="order-log-transition">
                    {{ log.fromStatus ? `${orderStatusLabel(log.fromStatus)} → ` : '' }}{{ orderStatusLabel(log.toStatus) }}
                  </span>
                  <span class="muted-text">{{ formatDateTime(log.createdAt) }}</span>
                </div>
                <p class="order-log-note">
                  {{ log.note || '—' }}
                  <span class="muted-text">
                    · {{ log.operatorId == null ? '系统' : (log.operatorId === order.buyerId ? '买家操作' : log.operatorId === order.sellerId ? '卖家操作' : '管理员操作') }}
                  </span>
                </p>
              </li>
            </ol>
          </details>

          <div v-if="role === 'buyer'" class="inline-actions order-actions">
            <template v-if="order.status === 'CREATED'">
              <el-button
                type="primary"
                :loading="isActing(order, 'pay')"
                :disabled="Boolean(actingKey) && !isActing(order, 'pay')"
                @click="payOrder(order)"
              >
                支付积分
              </el-button>
              <el-button
                plain
                :loading="isActing(order, 'cancel')"
                :disabled="Boolean(actingKey) && !isActing(order, 'cancel')"
                @click="cancelOrder(order)"
              >
                取消订单
              </el-button>
            </template>
            <template v-else-if="order.status === 'PAID' || order.status === 'DELIVERED'">
              <el-button
                v-if="order.status === 'DELIVERED'"
                type="primary"
                :loading="isActing(order, 'confirm')"
                :disabled="Boolean(actingKey) && !isActing(order, 'confirm')"
                @click="confirmReceipt(order)"
              >
                确认收货
              </el-button>
              <el-button
                plain
                :disabled="Boolean(actingKey)"
                @click="openRefundDialog(order, 'request')"
              >
                申请退款
              </el-button>
            </template>
            <span v-else-if="order.status === 'REFUNDING'" class="muted-text">
              等待卖家或管理员处理退款申请。
            </span>
            <template v-if="order.status === 'COMPLETED'">
              <el-button
                v-if="!hasReviewed(order)"
                type="primary"
                plain
                :disabled="Boolean(actingKey)"
                @click="openReviewDialog(order)"
              >
                评价卖家
              </el-button>
              <span v-else class="muted-text order-reviewed-text">已评价卖家</span>
              <router-link class="order-review-link" :to="`/users/${order.sellerId}`">
                查看卖家主页
              </router-link>
            </template>
          </div>
          <div v-else class="inline-actions order-actions">
            <template v-if="order.status === 'PAID'">
              <el-button
                type="primary"
                :loading="isActing(order, 'deliver')"
                :disabled="Boolean(actingKey) && !isActing(order, 'deliver')"
                @click="deliverOrder(order)"
              >
                标记已交付
              </el-button>
            </template>
            <template v-else-if="order.status === 'REFUNDING'">
              <el-button
                type="primary"
                :loading="isActing(order, 'approve-refund')"
                :disabled="Boolean(actingKey) && !isActing(order, 'approve-refund')"
                @click="approveRefund(order)"
              >
                同意退款
              </el-button>
              <el-button
                plain
                :disabled="Boolean(actingKey)"
                @click="openRefundDialog(order, 'reject')"
              >
                驳回退款
              </el-button>
            </template>
            <span v-else-if="order.status === 'CREATED'" class="muted-text">
              等待买家支付；超时未支付会自动取消。
            </span>
            <template v-if="order.status === 'COMPLETED'">
              <el-button
                v-if="!hasReviewed(order)"
                type="primary"
                plain
                :disabled="Boolean(actingKey)"
                @click="openReviewDialog(order)"
              >
                评价买家
              </el-button>
              <span v-else class="muted-text order-reviewed-text">已评价买家</span>
              <router-link class="order-review-link" :to="`/users/${order.buyerId}`">
                查看买家主页
              </router-link>
            </template>
          </div>
        </article>
      </div>

      <div v-if="total > 0" class="table-pagination order-pagination">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="size"
          :page-sizes="[5, 10, 20]"
          :total="total"
          layout="total, sizes, prev, pager, next"
          background
          @current-change="handlePage"
          @size-change="handleSize"
        />
      </div>
    </template>

    <el-dialog
      v-model="refundDialog.visible"
      :title="refundDialogTitle"
      width="500px"
      append-to-body
      :close-on-click-modal="false"
    >
      <p class="order-dialog-tip">{{ refundDialogHint }}</p>
      <el-form label-position="top">
        <el-form-item label="原因说明" required>
          <el-input
            v-model="refundDialog.reason"
            type="textarea"
            :rows="4"
            maxlength="300"
            show-word-limit
            :placeholder="refundPlaceholder"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="inline-actions reject-dialog-actions">
          <el-button @click="refundDialog.visible = false">取消</el-button>
          <el-button
            type="primary"
            :loading="refundDialog.submitting"
            @click="submitRefundDialog"
          >
            {{ refundSubmitText }}
          </el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog
      v-model="reviewDialog.visible"
      :title="`评价${reviewTargetLabel}`"
      width="500px"
      append-to-body
      :close-on-click-modal="false"
    >
      <template v-if="reviewDialog.order">
        <p class="order-dialog-tip">
          本次评价提交给“{{ reviewDialog.order.itemTitle }}”订单的{{ reviewTargetLabel }}。
          每笔已完成订单每人只能评价一次，提交后不能修改。
          4–5 星使对方信用分 +1，3 星不变，1–2 星 −2；这只是演示规则。
        </p>
        <el-form label-position="top">
          <el-form-item label="评分" required>
            <el-rate
              v-model="reviewDialog.rating"
              :disabled="reviewDialog.submitting"
              show-text
              :texts="['非常差', '较差', '一般', '满意', '非常满意']"
            />
          </el-form-item>
          <el-form-item label="文字评价（选填）">
            <el-input
              v-model="reviewDialog.content"
              type="textarea"
              :rows="4"
              maxlength="300"
              show-word-limit
              :disabled="reviewDialog.submitting"
              placeholder="可以描述商品成色、交付体验等，最多 300 个字符"
            />
          </el-form-item>
        </el-form>
      </template>
      <template #footer>
        <div class="inline-actions reject-dialog-actions">
          <el-button :disabled="reviewDialog.submitting" @click="reviewDialog.visible = false">
            取消
          </el-button>
          <el-button
            type="primary"
            :loading="reviewDialog.submitting"
            @click="submitReviewDialog"
          >
            提交评价
          </el-button>
        </div>
      </template>
    </el-dialog>
  </section>
</template>
