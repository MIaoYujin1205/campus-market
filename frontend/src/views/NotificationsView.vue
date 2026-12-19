<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'

import http, { fetchCsrf } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { useNotificationStore } from '@/stores/notifications'
import { formatDateTime, notificationTypeLabel, notificationTypeType } from '@/utils/labels'

const auth = useAuthStore()
const router = useRouter()
const notificationStore = useNotificationStore()

const unreadOnly = ref(false)
const page = ref(1)
const size = ref(10)
const total = ref(0)
const items = ref([])
const loading = ref(false)
const loadError = ref('')
const actingId = ref(null)
const actingAll = ref(false)

const hasUnread = computed(() => notificationStore.unreadCount > 0)
const emptyText = computed(() =>
  unreadOnly.value ? '没有未读通知，所有消息都已看过。' : '还没有站内通知。',
)

function handleAuthError(error) {
  if (error?.status === 401) {
    auth.setUser(null)
    router.replace({ name: 'login', query: { redirect: '/notifications' } })
    return true
  }
  return false
}

async function refreshUnreadCount() {
  try {
    const data = await http.get('/notifications/unread-count')
    notificationStore.setUnreadCount(data.count)
  } catch {
    // 未读角标是附加信息，加载失败不阻断通知列表。
  }
}

async function loadNotifications() {
  loading.value = true
  loadError.value = ''
  try {
    const data = await http.get('/notifications', {
      params: {
        unreadOnly: unreadOnly.value ? true : undefined,
        page: page.value,
        size: size.value,
      },
    })
    const list = data.items ?? []
    total.value = Number(data.total ?? 0)

    if (list.length === 0 && page.value > 1 && total.value > 0) {
      page.value = Math.max(1, Math.ceil(total.value / size.value))
      await loadNotifications()
      return
    }

    page.value = Number(data.page ?? page.value)
    size.value = Number(data.size ?? size.value)
    items.value = list
    await refreshUnreadCount()
  } catch (error) {
    if (!handleAuthError(error)) {
      loadError.value = error?.message || '通知加载失败，请稍后再试。'
    }
  } finally {
    loading.value = false
  }
}

async function switchFilter(next) {
  if (unreadOnly.value === next) {
    return
  }
  unreadOnly.value = next
  page.value = 1
  await loadNotifications()
}

async function handlePage(nextPage) {
  page.value = nextPage
  await loadNotifications()
}

async function handleSize(nextSize) {
  size.value = nextSize
  page.value = 1
  await loadNotifications()
}

async function markRead(item) {
  if (item.readAt || actingId.value) {
    return true
  }
  actingId.value = item.id
  try {
    await fetchCsrf()
    await http.post(`/notifications/${item.id}/read`)
    ElMessage.success('已标为已读')
    await loadNotifications()
    return true
  } catch (error) {
    if (!handleAuthError(error)) {
      ElMessage.error(error?.message || '操作失败，请稍后再试')
      if (error?.status === 404) {
        await loadNotifications()
      }
    }
    return false
  } finally {
    actingId.value = null
  }
}

async function markAllRead() {
  if (actingAll.value || !hasUnread.value) {
    return
  }
  actingAll.value = true
  try {
    await fetchCsrf()
    const data = await http.post('/notifications/read-all')
    const updated = Number(data?.updated ?? 0)
    ElMessage.success(updated > 0 ? `已将 ${updated} 条通知标为已读` : '没有未读通知需要处理')
    await loadNotifications()
  } catch (error) {
    if (!handleAuthError(error)) {
      ElMessage.error(error?.message || '全部已读操作失败，请稍后再试')
    }
  } finally {
    actingAll.value = false
  }
}

async function openNotification(item) {
  if (!item.link || !item.link.startsWith('/')) {
    return
  }
  if (!item.readAt) {
    const ok = await markRead(item)
    if (!ok) {
      return
    }
  }
  await router.push(item.link)
}

onMounted(loadNotifications)
</script>

<template>
  <section class="notifications-page">
    <div class="page-head">
      <div class="page-intro">
        <h1>消息通知</h1>
        <p>
          订单、评价、举报与模拟充提的站内提醒都会出现在这里。通知只发送给相关账号，
          仅用于站内流程提示，不发送短信、邮件或微信消息。
        </p>
      </div>
      <div class="inline-actions page-head-actions">
        <el-button
          type="primary"
          plain
          :loading="actingAll"
          :disabled="!hasUnread || Boolean(actingId)"
          @click="markAllRead"
        >
          全部标为已读
        </el-button>
        <el-button :loading="loading" @click="loadNotifications">刷新</el-button>
      </div>
    </div>

    <div class="note-box notice-demo-note">
      <strong>演示用途：</strong>
      这里的所有提醒都来自本地模拟业务；未读数只属于当前登录账号，
      “全部已读”只会影响你自己的通知记录。
      <span class="notice-unread-summary">当前未读：{{ notificationStore.unreadCount }} 条</span>
    </div>

    <div class="card notification-toolbar">
      <div class="notice-filter-tabs" role="tablist" aria-label="通知筛选">
        <button
          type="button"
          role="tab"
          class="notice-filter-tab"
          :class="{ active: !unreadOnly }"
          :aria-selected="!unreadOnly"
          @click="switchFilter(false)"
        >
          全部通知
        </button>
        <button
          type="button"
          role="tab"
          class="notice-filter-tab"
          :class="{ active: unreadOnly }"
          :aria-selected="unreadOnly"
          @click="switchFilter(true)"
        >
          只看未读
        </button>
      </div>
      <span class="muted-text notice-total-text">共 {{ total }} 条通知</span>
    </div>

    <div v-if="loadError" class="note-box notice-error-note">
      <strong>加载失败：</strong>{{ loadError }}
      <el-button size="small" plain @click="loadNotifications">重试</el-button>
    </div>

    <div v-if="loading && items.length === 0" class="card empty-state notice-loading">
      正在加载通知...
    </div>

    <template v-else-if="!loadError">
      <div v-if="items.length === 0" class="card empty-state notice-empty">
        <p>{{ emptyText }}</p>
        <div v-if="unreadOnly" class="inline-actions notice-empty-actions">
          <el-button type="primary" @click="switchFilter(false)">查看全部通知</el-button>
        </div>
      </div>

      <div v-else class="notification-list">
        <article
          v-for="item in items"
          :key="item.id"
          class="card notification-card"
          :class="{ 'notification-unread': !item.readAt }"
          :data-notification-id="item.id"
        >
          <div class="notification-card-head">
            <div class="notification-title-wrap">
              <el-tag :type="notificationTypeType(item.type)" effect="plain" size="small">
                {{ notificationTypeLabel(item.type) }}
              </el-tag>
              <h2 class="notification-title">{{ item.title }}</h2>
              <el-tag v-if="!item.readAt" type="danger" effect="light" size="small">未读</el-tag>
              <el-tag v-else type="info" effect="plain" size="small">已读</el-tag>
            </div>
            <span class="muted-text notification-time">{{ formatDateTime(item.createdAt) }}</span>
          </div>

          <p class="notification-content">{{ item.content }}</p>

          <div class="inline-actions notification-actions">
            <el-button
              v-if="!item.readAt"
              type="primary"
              size="small"
              :loading="actingId === item.id"
              :disabled="Boolean(actingId) && actingId !== item.id"
              @click="markRead(item)"
            >
              标为已读
            </el-button>
            <el-button
              v-if="item.link && item.link.startsWith('/')"
              plain
              size="small"
              :disabled="Boolean(actingId)"
              @click="openNotification(item)"
            >
              查看相关页面
            </el-button>
          </div>
        </article>
      </div>

      <div v-if="total > 0" class="table-pagination notice-pagination">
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
  </section>
</template>
