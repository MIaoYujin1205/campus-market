<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'

import http, { fetchCsrf } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import {
  campusStatusLabel,
  campusStatusType,
  formatDateTime,
  itemConditionLabel,
  itemConditionType,
  itemStatusLabel,
  itemStatusType,
} from '@/utils/labels'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const item = ref(null)
const loading = ref(true)
const loadError = ref('')
const activeImage = ref(0)
const acting = ref('')
const buying = ref(false)

const isOwner = computed(() => {
  const sellerId = item.value?.seller?.id
  return Boolean(auth.user?.id && sellerId && auth.user.id === sellerId)
})
const isAdmin = computed(() => auth.isAdmin)
const canEdit = computed(
  () =>
    isOwner.value &&
    !['DELETED', 'RESERVED', 'SOLD'].includes(item.value?.status),
)
const canOffShelf = computed(
  () => isOwner.value && item.value?.status === 'ON_SALE',
)
const canSubmit = computed(
  () =>
    isOwner.value &&
    ['OFF_SHELF', 'REJECTED'].includes(item.value?.status),
)
const canDelete = computed(
  () =>
    isOwner.value &&
    !['DELETED', 'RESERVED', 'SOLD'].includes(item.value?.status),
)
const canBuy = computed(
  () =>
    Boolean(auth.user?.id) &&
    !isOwner.value &&
    item.value?.status === 'ON_SALE',
)

const images = computed(() => item.value?.images ?? [])
const activeImageUrl = computed(() => {
  if (!images.value.length) {
    return ''
  }
  return images.value[activeImage.value]?.url || images.value[0]?.url || ''
})
const sellerInitial = computed(() => {
  const source = item.value?.seller?.nickname || '?'
  return Array.from(source.trim())[0]?.toUpperCase() ?? '?'
})

async function loadItem() {
  loading.value = true
  loadError.value = ''
  try {
    item.value = await http.get(`/items/${route.params.id}`)
    activeImage.value = 0
  } catch (error) {
    item.value = null
    loadError.value =
      error.status === 404
        ? '商品不存在或尚未公开。'
        : error.message || '商品详情加载失败，请稍后再试'
  } finally {
    loading.value = false
  }
}

function handleUnauthorized(error) {
  if (error.status !== 401) {
    return false
  }
  auth.setUser(null)
  ElMessage.warning('登录状态已失效，请重新登录')
  router.replace({ name: 'login', query: { redirect: route.fullPath } })
  return true
}

function reportError(error, fallback) {
  if (!handleUnauthorized(error)) {
    ElMessage.error(error.message || fallback)
  }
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

async function offShelf() {
  if (!item.value || acting.value) {
    return
  }
  const confirmed = await confirmAction(
    '下架后商品会从商品广场移除，之后可以编辑并重新提交审核。',
    '确认下架商品',
    '下架商品',
  )
  if (!confirmed) {
    return
  }

  acting.value = 'offShelf'
  try {
    await fetchCsrf()
    // 后端返回最新 ItemDetail，直接同步页面状态。
    item.value = await http.post(`/items/${item.value.id}/off-shelf`)
    ElMessage.success('商品已下架')
  } catch (error) {
    reportError(error, '下架失败，请稍后再试')
  } finally {
    acting.value = ''
  }
}

async function submitForReview() {
  if (!item.value || acting.value) {
    return
  }
  const confirmed = await confirmAction(
    '重新提交后商品进入待审核状态，管理员审核通过后才会重新上架。',
    '重新提交审核',
    '提交审核',
  )
  if (!confirmed) {
    return
  }

  acting.value = 'submit'
  try {
    await fetchCsrf()
    item.value = await http.post(`/items/${item.value.id}/submit`)
    ElMessage.success('商品已重新提交审核')
  } catch (error) {
    reportError(error, '提交审核失败，请稍后再试')
  } finally {
    acting.value = ''
  }
}

async function removeItem() {
  if (!item.value || acting.value) {
    return
  }
  const confirmed = await confirmAction(
    '删除后商品不再出现在商品广场和“我的商品”中（软删除），是否继续？',
    '确认删除商品',
    '删除商品',
  )
  if (!confirmed) {
    return
  }

  acting.value = 'delete'
  try {
    await fetchCsrf()
    await http.delete(`/items/${item.value.id}`)
    ElMessage.success('商品已删除')
    await router.push({ name: 'my-items' })
  } catch (error) {
    reportError(error, '删除失败，请稍后再试')
  } finally {
    acting.value = ''
  }
}

function goEdit() {
  if (item.value) {
    router.push({ name: 'item-edit', params: { id: item.value.id } })
  }
}

async function buyItem() {
  if (!item.value || buying.value) {
    return
  }
  const confirmed = await confirmAction(
    '下单后商品会进入交易中并锁定给当前买家，请在下单后 15 分钟内完成积分支付；未支付订单会自动取消。本操作只涉及模拟积分。',
    '确认使用模拟积分购买',
    '确认下单',
  )
  if (!confirmed) {
    return
  }
  buying.value = true
  try {
    await fetchCsrf()
    const order = await http.post('/orders', { itemId: item.value.id })
    ElMessage.success('订单已创建，请在 15 分钟内完成支付')
    await router.push({ name: 'orders', query: { id: order.id } })
  } catch (error) {
    reportError(error, '下单失败，请稍后再试')
    await loadItem()
  } finally {
    buying.value = false
  }
}

watch(
  () => route.params.id,
  () => {
    if (route.name === 'item-detail') {
      loadItem()
    }
  },
  { immediate: true },
)
</script>

<template>
  <div class="item-detail-page">
    <div class="item-back-row">
      <el-button text @click="router.push('/items')">
        ← 返回商品广场
      </el-button>
      <div class="inline-actions">
        <el-button
          v-if="isOwner"
          plain
          size="small"
          @click="router.push('/my-items')"
        >
          我的商品
        </el-button>
        <el-button
          v-if="isAdmin"
          plain
          size="small"
          @click="router.push('/admin/items')"
        >
          商品审核
        </el-button>
        <el-button
          v-if="isAdmin"
          plain
          size="small"
          @click="router.push('/admin/orders')"
        >
          订单管理
        </el-button>
        <el-button
          v-if="auth.isLoggedIn && !isOwner && item?.status === 'ON_SALE'"
          type="warning"
          plain
          size="small"
          @click="router.push({ path: '/reports/new', query: { targetType: 'ITEM', targetId: item?.id } })"
        >
          举报商品
        </el-button>
      </div>
    </div>

    <div v-if="loading" class="card item-empty-card">
      <div class="empty-state">正在加载商品详情...</div>
    </div>

    <div v-else-if="loadError" class="card item-empty-card">
      <div class="empty-state">{{ loadError }}</div>
      <div class="inline-actions item-empty-actions">
        <el-button type="primary" @click="router.push('/items')">
          返回商品广场
        </el-button>
      </div>
    </div>

    <template v-else-if="item">
      <div
        v-if="item.status === 'REJECTED'"
        class="item-reject-note item-top-alert"
      >
        <strong>审核驳回：</strong>{{ item.rejectReason || '未填写驳回原因' }}
      </div>
      <div
        v-else-if="item.status === 'PENDING'"
        class="note-box item-top-alert"
      >
        <strong>等待审核：</strong>
        商品已提交，管理员审核通过后才会出现在商品广场。
      </div>
      <div
        v-else-if="item.status === 'OFF_SHELF'"
        class="note-box item-top-alert"
      >
        <strong>已下架：</strong>
        卖家可以编辑后重新提交审核；当前商品不会出现在商品广场。
      </div>
      <div
        v-else-if="item.status === 'RESERVED'"
        class="note-box item-top-alert"
      >
        <strong>交易中：</strong>
        该商品已被买家下单锁定，订单完成或取消前不能编辑、下架或删除。
      </div>
      <div
        v-else-if="item.status === 'SOLD'"
        class="note-box item-top-alert"
      >
        <strong>已售出：</strong>
        订单已完成，商品不再出现在商品广场。
      </div>
      <div
        v-else-if="item.status === 'DELETED'"
        class="note-box item-top-alert"
      >
        <strong>已删除：</strong>
        该商品处于软删除状态，仅管理员仍可查看。
      </div>

      <div class="item-detail-grid">
        <section class="card item-media-card" aria-label="商品图片">
          <div class="item-main-image-frame">
            <img
              v-if="activeImageUrl"
              class="item-main-image"
              :src="activeImageUrl"
              :alt="item.title"
            />
            <div v-else class="item-cover-placeholder">暂无图片</div>
          </div>

          <div v-if="images.length > 1" class="item-thumb-list">
            <button
              v-for="(image, index) in images"
              :key="image.fileId"
              type="button"
              class="item-thumb-button"
              :class="{ active: index === activeImage }"
              :aria-label="`查看第 ${index + 1} 张图片`"
              @click="activeImage = index"
            >
              <img
                class="item-thumb-image"
                :src="image.url"
                :alt="`${item.title} 图片 ${index + 1}`"
              />
            </button>
          </div>
        </section>

        <section class="card item-summary-card">
          <div class="tag-row">
            <el-tag :type="itemStatusType(item.status)" effect="light">
              {{ itemStatusLabel(item.status) }}
            </el-tag>
            <el-tag
              :type="itemConditionType(item.condition)"
              effect="plain"
            >
              {{ itemConditionLabel(item.condition) }}
            </el-tag>
            <el-tag type="info" effect="plain">
              {{ item.categoryName || '未分类' }}
            </el-tag>
          </div>

          <h1 class="item-detail-title">{{ item.title }}</h1>

          <div class="item-price-line">
            <span class="item-price-number">{{ item.pricePoints }}</span>
            <span class="item-price-unit">模拟积分 · 不涉及真实资金</span>
          </div>

          <div class="item-meta-list">
            <div class="item-meta-row">
              <span>交易地点</span>
              <strong>{{ item.campusLocation || '未填写' }}</strong>
            </div>
            <div class="item-meta-row">
              <span>发布时间</span>
              <strong>{{ formatDateTime(item.createdAt) }}</strong>
            </div>
            <div class="item-meta-row">
              <span>最近更新</span>
              <strong>{{ formatDateTime(item.updatedAt) }}</strong>
            </div>
            <div class="item-meta-row">
              <span>卖家</span>
              <strong>{{ item.seller?.nickname || '未命名同学' }}</strong>
            </div>
          </div>

          <div v-if="isOwner" class="inline-actions item-owner-actions">
            <el-button
              v-if="canEdit"
              type="primary"
              :disabled="Boolean(acting)"
              @click="goEdit"
            >
              编辑商品
            </el-button>
            <el-button
              v-if="canOffShelf"
              plain
              :loading="acting === 'offShelf'"
              :disabled="Boolean(acting) && acting !== 'offShelf'"
              @click="offShelf"
            >
              下架
            </el-button>
            <el-button
              v-if="canSubmit"
              type="success"
              plain
              :loading="acting === 'submit'"
              :disabled="Boolean(acting) && acting !== 'submit'"
              @click="submitForReview"
            >
              重新提交审核
            </el-button>
            <el-button
              v-if="canDelete"
              type="danger"
              plain
              :loading="acting === 'delete'"
              :disabled="Boolean(acting) && acting !== 'delete'"
              @click="removeItem"
            >
              删除商品
            </el-button>
          </div>
          <div v-else class="item-buyer-box">
            <template v-if="canBuy">
              <p class="item-owner-tip">
                可用模拟积分购买：下单后商品进入交易中，支付后积分由平台托管；
                确认收货后才会结算给卖家。全程不涉及真实资金。
              </p>
              <el-button
                type="primary"
                :loading="buying"
                @click="buyItem"
              >
                用 {{ item.pricePoints }} 积分购买
              </el-button>
            </template>
            <template v-else-if="!auth.isLoggedIn && item.status === 'ON_SALE'">
              <p class="item-owner-tip">
                登录后可使用模拟积分购买；下单后请在 15 分钟内完成支付。
              </p>
              <el-button
                type="primary"
                plain
                @click="router.push({ name: 'login', query: { redirect: route.fullPath } })"
              >
                登录后购买
              </el-button>
            </template>
            <p v-else class="item-owner-tip">
              该商品当前不可购买，或您是该商品的卖家。
            </p>
          </div>
        </section>
      </div>

      <div class="item-detail-lower">
        <section class="card item-description-card">
          <div class="card-heading">
            <div>
              <h2>商品描述</h2>
              <p>卖家填写的商品介绍</p>
            </div>
          </div>
          <p class="item-description-text">{{ item.description }}</p>
        </section>

        <section class="card seller-card">
          <div class="card-heading">
            <div>
              <h2>卖家信息</h2>
              <p>仅展示公开资料</p>
            </div>
          </div>

          <div class="seller-profile">
            <div class="seller-avatar">{{ sellerInitial }}</div>
            <div>
              <h3>{{ item.seller?.nickname || '未命名同学' }}</h3>
              <el-tag
                :type="campusStatusType(item.seller?.campusStatus)"
                size="small"
                effect="plain"
              >
                {{ campusStatusLabel(item.seller?.campusStatus) }}
              </el-tag>
            </div>
          </div>

          <dl class="seller-facts">
            <div>
              <dt>学校</dt>
              <dd>{{ item.seller?.school || '未填写' }}</dd>
            </div>
            <div>
              <dt>信用分</dt>
              <dd>{{ item.seller?.creditScore ?? 100 }}</dd>
            </div>
          </dl>

          <div v-if="item.seller?.id" class="inline-actions item-seller-actions">
            <el-button
              type="primary"
              plain
              size="small"
              @click="router.push(`/users/${item.seller.id}`)"
            >
              查看卖家主页与评价
            </el-button>
          </div>

          <p class="seller-privacy">
            卖家联系方式不会在商品详情页公开。只有在订单支付成功后，
            才会向该订单的交易对方开放；未支付、已取消或已退款的订单不展示联系方式。
          </p>
        </section>
      </div>
    </template>
  </div>
</template>
