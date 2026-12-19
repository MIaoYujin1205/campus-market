<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'

import http, { fetchCsrf } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import {
  campusStatusLabel,
  campusStatusType,
  formatDateTime,
  roleLabel,
  roleType,
  userStatusLabel,
  userStatusType,
} from '@/utils/labels'

const auth = useAuthStore()
const router = useRouter()

const loading = ref(false)
const busyId = ref(null)
const users = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(10)
const appliedKeyword = ref('')
const filters = reactive({ keyword: '' })

function isSelf(row) {
  return row.id === auth.user?.id
}

function isProtectedAdmin(row) {
  return row.role === 'ADMIN'
}

async function loadUsers() {
  loading.value = true
  try {
    const data = await http.get('/admin/users', {
      params: {
        page: page.value,
        size: pageSize.value,
        keyword: appliedKeyword.value || undefined,
      },
    })
    users.value = data?.items ?? []
    total.value = Number(data?.total ?? 0)
  } catch (error) {
    if (error.status === 401) {
      auth.setUser(null)
      ElMessage.warning('登录状态已失效，请重新登录')
      await router.push({ name: 'login', query: { redirect: '/admin/users' } })
    } else if (error.status === 403) {
      ElMessage.error('当前账号没有管理员权限')
    } else {
      ElMessage.error(error.message || '用户列表加载失败，请稍后再试')
    }
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  appliedKeyword.value = filters.keyword.trim()
  page.value = 1
  loadUsers()
}

function resetSearch() {
  filters.keyword = ''
  appliedKeyword.value = ''
  page.value = 1
  loadUsers()
}

function handlePageChange(newPage) {
  page.value = newPage
  loadUsers()
}

function handleSizeChange(newSize) {
  pageSize.value = newSize
  page.value = 1
  loadUsers()
}

async function changeStatus(row) {
  if (isSelf(row) || isProtectedAdmin(row) || busyId.value) {
    return
  }

  const nextStatus = row.status === 'ACTIVE' ? 'BANNED' : 'ACTIVE'
  const isBan = nextStatus === 'BANNED'
  const actionLabel = isBan ? '封禁' : '解封'
  const consequence = isBan
    ? '封禁后，该用户已有会话会在下一次请求时失效，并且无法继续登录。'
    : '解封后，该用户可以重新登录并恢复使用账号。'

  try {
    await ElMessageBox.confirm(
      `${consequence}是否${actionLabel}用户「${row.nickname}」（${row.email}）？`,
      `确认${actionLabel}用户`,
      {
        type: isBan ? 'warning' : 'info',
        confirmButtonText: `${actionLabel}账号`,
        cancelButtonText: '取消',
      },
    )
  } catch {
    return
  }

  busyId.value = row.id
  try {
    await fetchCsrf()
    const updated = await http.patch(`/admin/users/${row.id}/status`, {
      status: nextStatus,
    })
    // 后端会写入 admin_audit_logs；这里只更新当前行，避免分页位置跳动。
    users.value = users.value.map((item) => (item.id === updated.id ? updated : item))
    ElMessage.success(`已${actionLabel}用户「${updated.nickname}」`)
  } catch (error) {
    if (error.status === 401) {
      auth.setUser(null)
      ElMessage.warning('登录状态已失效，请重新登录')
      await router.push({ name: 'login', query: { redirect: '/admin/users' } })
    } else {
      ElMessage.error(error.message || `${actionLabel}失败，请稍后再试`)
    }
  } finally {
    busyId.value = null
  }
}

onMounted(loadUsers)
</script>

<template>
  <div>
    <div class="page-head">
      <div class="page-intro">
        <h1>用户管理</h1>
        <p>
          管理员可以按昵称或邮箱搜索用户，并演示封禁 / 解封。每次状态变更都会写入
          admin_audit_logs；管理员账号与当前登录账号不能被修改。
        </p>
      </div>
      <div class="inline-actions page-head-actions">
        <el-button type="primary" plain @click="router.push('/admin')">总览</el-button>
        <el-button plain @click="router.push('/admin/reports')">举报处理</el-button>
        <el-button plain @click="router.push('/admin/items')">商品审核</el-button>
        <el-button plain @click="router.push('/admin/points')">积分审核</el-button>
        <el-button plain @click="router.push('/admin/orders')">订单管理</el-button>
      </div>
    </div>

    <div class="note-box admin-note">
      <strong>演示边界：</strong>
      这里管理的是演示账号，不涉及真实资金和真实校园身份。封禁不是“删除”，
      而是把账号状态改为 BANNED；被禁止用户已有的 Session 会立即失效。
    </div>

    <section class="table-card">
      <div class="table-toolbar">
        <div class="inline-actions admin-filters">
          <el-input
            v-model="filters.keyword"
            clearable
            placeholder="搜索昵称或邮箱"
            aria-label="搜索昵称或邮箱"
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          >
            <template #append>
              <el-button :loading="loading" @click="handleSearch">搜索</el-button>
            </template>
          </el-input>
          <el-button v-if="appliedKeyword" @click="resetSearch">重置</el-button>
        </div>
        <span class="muted-text">
          共 {{ total }} 位用户
          <template v-if="appliedKeyword"> · 当前搜索“{{ appliedKeyword }}”</template>
        </span>
      </div>

      <el-table
        v-loading="loading"
        class="admin-table"
        :data="users"
        row-key="id"
        empty-text="没有找到匹配的用户"
      >
        <el-table-column label="用户" min-width="230">
          <template #default="{ row }">
            <div class="admin-user-cell">
              <strong>{{ row.nickname }}</strong>
              <span>#{{ row.id }} · {{ row.email }}</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="角色" width="64">
          <template #default="{ row }">
            <el-tag :type="roleType(row.role)" size="small" effect="plain">
              {{ roleLabel(row.role) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="账号状态" width="88">
          <template #default="{ row }">
            <el-tag :type="userStatusType(row.status)" size="small" effect="light">
              {{ userStatusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="校园认证" width="88">
          <template #default="{ row }">
            <el-tag :type="campusStatusType(row.campusStatus)" size="small" effect="plain">
              {{ campusStatusLabel(row.campusStatus) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="学号掩码" width="96">
          <template #default="{ row }">
            <span class="admin-mono">{{ row.studentIdMasked || '—' }}</span>
          </template>
        </el-table-column>

        <el-table-column label="学校" width="120" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.school || '—' }}
          </template>
        </el-table-column>

        <el-table-column label="信用分" width="68" align="center">
          <template #default="{ row }">
            {{ row.creditScore ?? 100 }}
          </template>
        </el-table-column>

        <el-table-column label="注册时间" width="146">
          <template #default="{ row }">
            {{ formatDateTime(row.createdAt) }}
          </template>
        </el-table-column>

        <el-table-column label="操作" width="84" fixed="right" align="center">
          <template #default="{ row }">
            <span v-if="isSelf(row)" class="muted-text">当前账号</span>
            <span v-else-if="isProtectedAdmin(row)" class="muted-text">受保护</span>
            <el-button
              v-else-if="row.status === 'ACTIVE'"
              size="small"
              type="danger"
              plain
              :loading="busyId === row.id"
              @click="changeStatus(row)"
            >
              封禁
            </el-button>
            <el-button
              v-else
              size="small"
              type="success"
              plain
              :loading="busyId === row.id"
              @click="changeStatus(row)"
            >
              解封
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="table-pagination">
        <el-pagination
          background
          layout="total, sizes, prev, pager, next"
          :current-page="page"
          :page-size="pageSize"
          :page-sizes="[10, 20, 50]"
          :total="total"
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </section>
  </div>
</template>
