<script setup>
import { nextTick, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'

import http, { fetchCsrf } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import {
  campusStatusLabel,
  formatDateTime,
  itemConditionLabel,
  itemStatusLabel,
  itemStatusType,
} from '@/utils/labels'

const router = useRouter()
const auth = useAuthStore()

const loading = ref(false)
const items = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(20)
const pageSizes = [10, 20, 50]
const filters = reactive({ keyword: '', status: '' })
const applied = reactive({ keyword: '', status: '' })
const busyId = ref(null)
const busyAction = ref('')

const rejectDialogVisible = ref(false)
const rejectTarget = ref(null)
const rejectSubmitting = ref(false)
const rejectFormRef = ref()
const rejectForm = reactive({ reason: '' })

const rejectRules = {
  reason: [
    { required: true, message: '请填写驳回原因', trigger: 'blur' },
    { max: 300, message: '驳回原因不能超过 300 个字符', trigger: 'blur' },
  ],
}

const statusOptions = [
  { value: '', label: '全部（不含已删除）' },
  { value: 'PENDING', label: '待审核' },
  { value: 'ON_SALE', label: '在售' },
  { value: 'OFF_SHELF', label: '已下架' },
  { value: 'REJECTED', label: '审核驳回' },
  { value: 'RESERVED', label: '交易中' },
  { value: 'SOLD', label: '已售出' },
  { value: 'DELETED', label: '已删除' },
]

function isOwn(item) {
  return item.sellerId === auth.user?.id
}

function canReview(item) {
  return item.status === 'PENDING' && !isOwn(item)
}

function handleUnauthorized(error) {
  if (error.status !== 401) {
    return false
  }
  auth.setUser(null)
  ElMessage.warning('登录状态已失效，请重新登录')
  router.replace({ name: 'login', query: { redirect: '/admin/items' } })
  return true
}

function reportError(error, fallback) {
  if (handleUnauthorized(error)) {
    return
  }
  if (error.status === 403) {
    ElMessage.error('当前账号没有管理员权限')
    return
  }
  ElMessage.error(error.message || fallback)
}

function fetchPage() {
  return http.get('/admin/items', {
    params: {
      status: applied.status || undefined,
      keyword: applied.keyword || undefined,
      page: page.value,
      size: pageSize.value,
    },
  })
}

async function loadItems() {
  loading.value = true
  try {
    let data = await fetchPage()
    let list = data?.items ?? []
    let count = Number(data?.total ?? 0)

    // 审核后当前筛选页可能变空，自动退到最后一个有效页。
    if (!list.length && page.value > 1 && count > 0) {
      page.value = Math.max(1, Math.ceil(count / pageSize.value))
      data = await fetchPage()
      list = data?.items ?? []
      count = Number(data?.total ?? 0)
    }

    items.value = list
    total.value = count
  } catch (error) {
    reportError(error, '商品列表加载失败，请稍后再试')
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  applied.keyword = filters.keyword.trim()
  applied.status = filters.status
  page.value = 1
  loadItems()
}

function resetFilters() {
  filters.keyword = ''
  filters.status = ''
  applied.keyword = ''
  applied.status = ''
  page.value = 1
  loadItems()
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

async function approveItem(item) {
  if (!canReview(item) || busyId.value) {
    return
  }

  try {
    await ElMessageBox.confirm(
      `通过后「${item.title}」会立即出现在商品广场，是否确认通过审核？`,
      '通过商品审核',
      {
        type: 'warning',
        confirmButtonText: '确认通过',
        cancelButtonText: '取消',
      },
    )
  } catch {
    return
  }

  busyId.value = item.id
  busyAction.value = 'approve'
  try {
    await fetchCsrf()
    await http.post(`/admin/items/${item.id}/review`, {
      decision: 'APPROVE',
      reason: '',
    })
    ElMessage.success('商品已通过审核并上架')
    await loadItems()
  } catch (error) {
    reportError(error, '审核操作失败，请稍后再试')
  } finally {
    busyId.value = null
    busyAction.value = ''
  }
}

function openReject(item) {
  if (!canReview(item) || busyId.value) {
    return
  }
  rejectTarget.value = item
  rejectForm.reason = ''
  rejectDialogVisible.value = true
  nextTick(() => rejectFormRef.value?.clearValidate())
}

function handleRejectClosed() {
  rejectTarget.value = null
  rejectForm.reason = ''
}

async function submitReject() {
  if (!rejectTarget.value || rejectSubmitting.value) {
    return
  }

  try {
    await rejectFormRef.value.validate()
  } catch {
    return
  }

  const reason = rejectForm.reason.trim()
  if (!reason) {
    ElMessage.warning('请填写驳回原因')
    return
  }

  rejectSubmitting.value = true
  try {
    await fetchCsrf()
    await http.post(`/admin/items/${rejectTarget.value.id}/review`, {
      decision: 'REJECT',
      reason,
    })
    ElMessage.success('商品已驳回，卖家可以在“我的商品”中查看原因')
    rejectDialogVisible.value = false
    await loadItems()
  } catch (error) {
    reportError(error, '驳回操作失败，请稍后再试')
  } finally {
    rejectSubmitting.value = false
  }
}

onMounted(loadItems)
</script>

<template>
  <div class="admin-items-page">
    <div class="page-head">
      <div class="page-intro">
        <h1>商品审核</h1>
        <p>
          审核同学发布的商品。通过后商品立即上架；驳回时必须填写原因，
          卖家会在“我的商品”中看到。管理员不能审核自己发布的商品。
        </p>
      </div>
      <div class="inline-actions page-head-actions">
        <el-button type="primary" plain @click="router.push('/admin')">
          总览
        </el-button>
        <el-button plain @click="router.push('/admin/reports')">
          举报处理
        </el-button>
        <el-button plain @click="router.push('/admin/users')">
          用户管理
        </el-button>
        <el-button plain @click="router.push('/admin/points')">
          积分审核
        </el-button>
        <el-button plain @click="router.push('/admin/orders')">
          订单管理
        </el-button>
      </div>
    </div>

    <div class="note-box admin-note">
      <strong>演示边界：</strong>
      商品价格单位为模拟积分，不涉及真实资金和真实交易。审核通过或驳回都会写入
      admin_audit_logs；已删除商品需要选择“已删除”状态筛选后查看。
    </div>

    <section class="table-card">
      <div class="table-toolbar">
        <div class="inline-actions admin-filters admin-item-filters">
          <el-select
            v-model="filters.status"
            aria-label="按商品状态筛选"
            style="width: 190px"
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
            v-model="filters.keyword"
            clearable
            maxlength="80"
            placeholder="搜索商品标题"
            aria-label="搜索商品标题"
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          >
            <template #append>
              <el-button :loading="loading" @click="handleSearch">搜索</el-button>
            </template>
          </el-input>
          <el-button v-if="applied.keyword || applied.status" @click="resetFilters">
            重置
          </el-button>
        </div>
        <span class="muted-text">
          共 {{ total }} 件商品
          <template v-if="applied.keyword"> · 搜索“{{ applied.keyword }}”</template>
          <template v-if="applied.status">
            · 状态：{{ itemStatusLabel(applied.status) }}
          </template>
        </span>
      </div>

      <el-table
        v-loading="loading"
        class="admin-table"
        :data="items"
        row-key="id"
        empty-text="没有找到符合条件的商品"
      >
        <el-table-column label="商品" min-width="300">
          <template #default="{ row }">
            <div class="admin-item-cell">
              <router-link
                class="admin-item-cover-link"
                :to="{ name: 'item-detail', params: { id: row.id } }"
                :aria-label="`查看商品：${row.title}`"
              >
                <img
                  v-if="row.coverUrl"
                  class="admin-item-cover"
                  :src="row.coverUrl"
                  :alt="row.title"
                />
                <span v-else class="admin-item-cover admin-item-cover-placeholder">
                  暂无
                </span>
              </router-link>
              <div class="admin-item-info">
                <router-link
                  class="admin-item-title"
                  :to="{ name: 'item-detail', params: { id: row.id } }"
                >
                  {{ row.title }}
                </router-link>
                <span class="admin-item-sub">
                  #{{ row.id }} · {{ row.categoryName || '未分类' }} · {{ itemConditionLabel(row.condition) }}
                </span>
                <span
                  v-if="row.status === 'REJECTED' && row.rejectReason"
                  class="admin-item-reason"
                >
                  驳回原因：{{ row.rejectReason }}
                </span>
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="卖家" min-width="140">
          <template #default="{ row }">
            <div class="admin-item-seller">
              <strong>{{ row.sellerNickname || '未命名同学' }}</strong>
              <span>
                #{{ row.sellerId }} ·
                {{ campusStatusLabel(row.sellerCampusStatus) }} ·
                信用 {{ row.sellerCreditScore ?? 100 }}
              </span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="状态" width="96">
          <template #default="{ row }">
            <el-tag :type="itemStatusType(row.status)" size="small" effect="light">
              {{ itemStatusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="积分" width="88" align="right">
          <template #default="{ row }">
            <span class="admin-item-price">{{ row.pricePoints }}</span>
          </template>
        </el-table-column>

        <el-table-column label="提交时间" width="150">
          <template #default="{ row }">
            <span class="admin-mono">{{ formatDateTime(row.createdAt) }}</span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="150" fixed="right" align="center">
          <template #default="{ row }">
            <span v-if="row.status !== 'PENDING'" class="muted-text">—</span>
            <span v-else-if="isOwn(row)" class="muted-text">当前账号发布</span>
            <div v-else class="inline-actions admin-item-actions">
              <el-button
                size="small"
                type="success"
                plain
                :loading="busyId === row.id && busyAction === 'approve'"
                :disabled="Boolean(busyId) && busyId !== row.id"
                @click="approveItem(row)"
              >
                通过
              </el-button>
              <el-button
                size="small"
                type="danger"
                plain
                :disabled="Boolean(busyId)"
                @click="openReject(row)"
              >
                驳回
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <div class="table-pagination">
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
    </section>

    <el-dialog
      v-model="rejectDialogVisible"
      title="驳回商品"
      width="520px"
      :close-on-click-modal="false"
      :close-on-press-escape="!rejectSubmitting"
      @closed="handleRejectClosed"
    >
      <p class="reject-dialog-tip">
        驳回商品「{{ rejectTarget?.title }}」后，卖家会在“我的商品”中看到原因，
        并可以修改后重新提交审核。
      </p>

      <el-form
        ref="rejectFormRef"
        :model="rejectForm"
        :rules="rejectRules"
        label-position="top"
      >
        <el-form-item label="驳回原因" prop="reason">
          <el-input
            v-model="rejectForm.reason"
            type="textarea"
            :rows="4"
            maxlength="300"
            show-word-limit
            placeholder="请说明需要卖家修改的问题，例如图片不清晰、描述不完整等"
          />
        </el-form-item>
      </el-form>

      <template #footer>
        <div class="inline-actions reject-dialog-actions">
          <el-button :disabled="rejectSubmitting" @click="rejectDialogVisible = false">
            取消
          </el-button>
          <el-button type="danger" :loading="rejectSubmitting" @click="submitReject">
            确认驳回
          </el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>
