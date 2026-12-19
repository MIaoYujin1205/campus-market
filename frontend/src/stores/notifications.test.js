import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'

import http from '@/api/http'
import { useNotificationStore } from './notifications'

vi.mock('@/api/http', () => ({
  default: { get: vi.fn() },
}))

describe('notification store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.resetAllMocks()
  })

  it('初始未读为 0，并把输入规整为非负数字', () => {
    const store = useNotificationStore()
    expect(store.unreadCount).toBe(0)

    store.setUnreadCount(5)
    expect(store.unreadCount).toBe(5)
    store.setUnreadCount('7')
    expect(store.unreadCount).toBe(7)
    store.setUnreadCount(-3)
    expect(store.unreadCount).toBe(0)
    store.setUnreadCount('not-a-number')
    expect(store.unreadCount).toBe(0)
  })

  it('refreshUnreadCount 使用接口返回的 count 更新角标', async () => {
    http.get.mockResolvedValue({ count: 4 })
    const store = useNotificationStore()
    store.setUnreadCount(9)

    await store.refreshUnreadCount()

    expect(http.get).toHaveBeenCalledWith('/notifications/unread-count')
    expect(store.unreadCount).toBe(4)
  })

  it('刷新失败时回到 0，不向调用方抛出异常', async () => {
    http.get.mockRejectedValue(new Error('network down'))
    const store = useNotificationStore()
    store.setUnreadCount(3)

    await expect(store.refreshUnreadCount()).resolves.toBeUndefined()

    expect(store.unreadCount).toBe(0)
  })

  it('reset 清空未读数', () => {
    const store = useNotificationStore()
    store.setUnreadCount(6)
    store.reset()
    expect(store.unreadCount).toBe(0)
  })
})
