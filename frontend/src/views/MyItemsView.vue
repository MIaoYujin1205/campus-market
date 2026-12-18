<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'

import http, { fetchCsrf } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import {
  formatDateTime,
  itemConditionLabel,
  itemConditionType,
  itemStatusLabel,
  itemStatusType,
} from '@/utils/labels'

const router = useRouter()
const auth = useAuthStore()

const loading = ref(false)
const listError = ref('')
const items = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(12)
const pageSizes = [12, 24, 48]
const busyId = ref(null)
const busyAction = ref('')

function canEdit(item) {
  return !['DELETED', 'RESERVED', 'SOLD'].includes(item.status)
}

function canOffShelf(item) {
  return item.status === 'ON_SALE'
}

function canSubmit(item) {
  return item.status === 'OFF_SHELF' || item.status === 'REJECTED'
}

function canDelete(item) {
  return !['DELETED', 'RESERVED', 'SOLD'].includes(item.status)
}

function handleUnauthorized(error) {
  if (error.status !== 401) {
    return false
  }
  auth.setUser(null)
  ElMessage.warning('登录状态已失效，请重新登录')
  router.replace({ name: 'login', query: { redirect: '/my-items' } })
  return true
}

function fetchPage() {
  return http.get('/items/mine', {
    params: {
      page: page.value,
      size: pageSize.value,
    },
  })
}

async function loadItems() {
  loading.value = true
  listError.value = ''
  try {
    let data = await fetchPage()
    let list = data?.items ?? []
    let count = Number(data?.total ?? 0)

    // 删除商品后当前页可能变空，自动退到最后一个有效页。
    if (!list.length && page.value > 1 && count > 0) {
      page.value = Math.max(1, Math.ceil(count / pageSize.value))
      data = await fetchPage()
      list = data?.items ?? []
      count = Number(data?.total ?? 0)
    }

    items.value = list
    total.value = count
  } catch (error) {
    if (!handleUnauthorized(error)) {
      listError.value = error.message || '我的商品加载失败，请稍后再试'
    }
  } finally {
    loading.value = false
  }
}

function handlePageChange(newPage) {
  page.value = newPage
  loadItems()
}

function handleSizeChange(newSize) {
  pageSize.value = newSize
  page.value = 1
  loadItems()
}

async function confirmAction(message, title, confirmButtonText = '确定', type = 'warning') {
  try {
    await ElMessageBox.confirm(message, title, {
      type,
      confirmButtonText,
      cancelButtonText: '取消',
    })
    return true
  } catch {
    return false
  }
}

function reportError(error, fallback) {
  if (handleUnauthorized(error)) {
    return
  }
  ElMessage.error(error.message || fallback)
}

async function offShelfItem(item) {
  if (busyId.value) {
    return
  }
  const confirmed = await confirmAction(
    `下架后「${item.title}」将不再出现在商品广场；之后可以重新提交审核。是否下架？`,
    '下架商品',
    '下架',
  )
  if (!confirmed) {
    return
  }

  busyId.value = item.id
  busyAction.value = 'offShelf'
  try {
    await fetchCsrf()
    await http.post(`/items/${item.id}/off-shelf`)
    ElMessage.success('商品已下架')
    await loadItems()
  } catch (error) {
    reportError(error, '下架失败，请稍后再试')
  } finally {
    busyId.value = null
    busyAction.value = ''
  }
}

async function submitItem(item) {
  if (busyId.value) {
    return
  }
  const confirmed = await confirmAction(
    `重新提交后「${item.title}」会进入“待审核”，管理员通过后才会重新上架。是否继续？`,
    '重新提交审核',
    '重新提交',
    'info',
  )
  if (!confirmed) {
    return
  }

  busyId.value = item.id
  busyAction.value = 'submit'
  try {
    await fetchCsrf()
    await http.post(`/items/${item.id}/submit`)
    ElMessage.success('已重新提交审核')
    await loadItems()
  } catch (error) {
    reportError(error, '重新提交失败，请稍后再试')
  } finally {
    busyId.value = null
    busyAction.value = ''
  }
}

async function deleteItem(item) {
  if (busyId.value) {
    return
  }
  const confirmed = await confirmAction(
    `删除后「${item.title}」会从你的商品列表中移除，不能再自行恢复。是否删除？`,
    '删除商品',
    '删除商品',
  )
  if (!confirmed) {
    return
  }

  busyId.value = item.id
  busyAction.value = 'delete'
  try {
    await fetchCsrf()
    await http.delete(`/items/${item.id}`)
    ElMessage.success('商品已删除')
    await loadItems()
  } catch (error) {
    reportError(error, '删除失败，请稍后再试')
  } finally {
    busyId.value = null
    busyAction.value = ''
  }
}

onMounted(loadItems)
</script>

<template>
  <div class="my-items-page">
    <div class="page-head">
      <div class="page-intro">
        <h1>我的商品</h1>
        <p>
          管理你发布的闲置物品。发布或编辑后需要管理员审核；
          下架、重新提交和删除都会按当前状态显示对应操作。
        </p>
      </div>
      <div class="inline-actions page-head-actions">
        <el-button @click="router.push('/items')">商品广场</el-button>
        <el-button type="primary" @click="router.push('/items/new')">
          发布商品
        </el-button>
      </div>
    </div>

    <div class="note-box my-items-note">
      <strong>状态流转：</strong>
      待审核 →（管理员通过）在售；在售商品可以下架；已下架或审核驳回的商品可以重新提交审核。
      编辑任意未删除商品后都会重新进入“待审核”。
    </div>

    <div v-if="listError" class="card item-empty-card">
      <div class="empty-state">{{ listError }}</div>
      <div class="inline-actions item-empty-actions">
        <el-button type="primary" @click="loadItems">重试</el-button>
      </div>
    </div>

    <div v-else-if="loading && !items.length" class="card item-empty-card">
      <div class="empty-state">正在加载我的商品...</div>
    </div>

    <div v-else-if="!items.length" class="card item-empty-card">
      <div class="empty-state">你还没有发布过商品。</div>
      <div class="inline-actions item-empty-actions">
        <el-button type="primary" @click="router.push('/items/new')">
          发布第一件商品
        </el-button>
      </div>
    </div>

    <div v-else v-loading="loading" class="my-items-list">
      <article
        v-for="item in items"
        :key="item.id"
        class="card my-item-card"
      >
        <router-link
          class="my-item-cover-link"
          :to="{ name: 'item-detail', params: { id: item.id } }"
          :aria-label="`查看商品：${item.title}`"
        >
          <img
            v-if="item.coverUrl"
            class="my-item-cover"
            :src="item.coverUrl"
            :alt="item.title"
          />
          <div v-else class="my-item-cover item-cover-placeholder">暂无图片</div>
        </router-link>

        <div class="my-item-main">
          <div class="my-item-head">
            <router-link
              class="my-item-title-link"
              :to="{ name: 'item-detail', params: { id: item.id } }"
            >
              <h2 class="my-item-title">{{ item.title }}</h2>
            </router-link>
            <div class="tag-row">
              <el-tag :type="itemStatusType(item.status)" size="small" effect="light">
                {{ itemStatusLabel(item.status) }}
              </el-tag>
              <el-tag :type="itemConditionType(item.condition)" size="small" effect="plain">
                {{ itemConditionLabel(item.condition) }}
              </el-tag>
            </div>
          </div>

          <div class="my-item-meta">
            <span>{{ item.categoryName || '未分类' }}</span>
            <span v-if="item.campusLocation">交易地点：{{ item.campusLocation }}</span>
            <span>最近更新：{{ formatDateTime(item.updatedAt) }}</span>
          </div>

          <div
            v-if="item.status === 'REJECTED' && item.rejectReason"
            class="item-reject-note my-item-reason"
          >
            <strong>审核驳回：</strong>{{ item.rejectReason }}
          </div>
          <div
            v-if="['RESERVED', 'SOLD'].includes(item.status)"
            class="note-box my-item-trade-note"
          >
            <template v-if="item.status === 'RESERVED'">
              <strong>交易中：</strong>已有订单锁定该商品，暂时不能编辑或删除。
            </template>
            <template v-else>
              <strong>已售出：</strong>订单已完成，商品不再公开展示。
            </template>
            相关进度可在
            <router-link to="/orders">我的订单</router-link>
            查看。
          </div>

          <div class="my-item-footer">
            <span class="my-item-price">
              {{ item.pricePoints }}<small> 积分</small>
            </span>

            <div class="inline-actions my-item-actions">
              <el-button
                size="small"
                :disabled="Boolean(busyId)"
                @click="router.push({ name: 'item-detail', params: { id: item.id } })"
              >
                查看
              </el-button>
              <el-button
                v-if="canEdit(item)"
                size="small"
                type="primary"
                plain
                :disabled="Boolean(busyId)"
                @click="router.push({ name: 'item-edit', params: { id: item.id } })"
              >
                编辑
              </el-button>
              <el-button
                v-if="canOffShelf(item)"
                size="small"
                :loading="busyId === item.id && busyAction === 'offShelf'"
                :disabled="Boolean(busyId) && !(busyId === item.id && busyAction === 'offShelf')"
                @click="offShelfItem(item)"
              >
                下架
              </el-button>
              <el-button
                v-if="canSubmit(item)"
                size="small"
                type="success"
                plain
                :loading="busyId === item.id && busyAction === 'submit'"
                :disabled="Boolean(busyId) && !(busyId === item.id && busyAction === 'submit')"
                @click="submitItem(item)"
              >
                重新提交审核
              </el-button>
              <el-button
                v-if="canDelete(item)"
                size="small"
                type="danger"
                plain
                :loading="busyId === item.id && busyAction === 'delete'"
                :disabled="Boolean(busyId) && !(busyId === item.id && busyAction === 'delete')"
                @click="deleteItem(item)"
              >
                删除
              </el-button>
            </div>
          </div>
        </div>
      </article>
    </div>

    <div v-if="total > 0" class="table-pagination item-pagination">
      <el-pagination
        background
        layout="total, sizes, prev, pager, next"
        :current-page="page"
        :page-size="pageSize"
        :page-sizes="pageSizes"
        :total="total"
        @current-change="handlePageChange"
        @size-change="handleSizeChange"
      />
    </div>
  </div>
</template>
