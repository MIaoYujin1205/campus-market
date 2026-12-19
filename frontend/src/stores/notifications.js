import { ref } from 'vue'
import { defineStore } from 'pinia'

import http from '@/api/http'

/**
 * 顶栏未读通知数和通知中心共用同一份状态，避免两个位置显示不一致。
 */
export const useNotificationStore = defineStore('notifications', () => {
  const unreadCount = ref(0)

  function setUnreadCount(count) {
    const value = Number(count)
    unreadCount.value = Number.isFinite(value) ? Math.max(0, value) : 0
  }

  async function refreshUnreadCount() {
    try {
      const data = await http.get('/notifications/unread-count')
      setUnreadCount(data?.count)
    } catch {
      // 顶栏角标不是关键路径：网络失败时回到 0，不打断当前页面。
      unreadCount.value = 0
    }
  }

  function reset() {
    unreadCount.value = 0
  }

  return { unreadCount, setUnreadCount, refreshUnreadCount, reset }
})
