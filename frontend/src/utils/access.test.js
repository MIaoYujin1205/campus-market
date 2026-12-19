import { describe, expect, it } from 'vitest'

import { resolveNavigation } from './access'

const anonymous = { isLoggedIn: false, isAdmin: false }
const student = { isLoggedIn: true, isAdmin: false }
const admin = { isLoggedIn: true, isAdmin: true }

describe('路由权限守卫', () => {
  it('公开页面允许匿名与已登录用户访问', () => {
    const route = { fullPath: '/items?categoryId=1', meta: { title: '商品广场' } }
    expect(resolveNavigation(route, anonymous)).toBe(true)
    expect(resolveNavigation(route, student)).toBe(true)
  })

  it('未登录访问受保护页面时跳转登录并保留完整原地址', () => {
    const route = { fullPath: '/orders?role=seller&id=3', meta: { requiresAuth: true } }
    expect(resolveNavigation(route, anonymous)).toEqual({
      name: 'login',
      query: { redirect: '/orders?role=seller&id=3' },
    })
  })

  it('已登录的普通用户可以访问受保护页面', () => {
    expect(resolveNavigation({ meta: { requiresAuth: true } }, student)).toBe(true)
  })

  it('非管理员访问管理页被送回首页', () => {
    const route = { meta: { requiresAuth: true, requiresAdmin: true } }
    expect(resolveNavigation(route, student)).toEqual({ name: 'home' })
  })

  it('管理员可访问管理页；匿名访问仍然先去登录', () => {
    const route = { fullPath: '/admin', meta: { requiresAuth: true, requiresAdmin: true } }
    expect(resolveNavigation(route, admin)).toBe(true)
    expect(resolveNavigation(route, anonymous)).toEqual({
      name: 'login',
      query: { redirect: '/admin' },
    })
  })

  it('已登录用户访问登录/注册页时回到首页', () => {
    const route = { meta: { guestOnly: true } }
    expect(resolveNavigation(route, student)).toEqual({ name: 'home' })
    expect(resolveNavigation(route, admin)).toEqual({ name: 'home' })
    expect(resolveNavigation(route, anonymous)).toBe(true)
  })
})
