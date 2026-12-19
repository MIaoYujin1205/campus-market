/**
 * 返回路由守卫应放行（true）还是跳转的目标。
 * 把权限判断抽成纯函数，便于在 Node 环境用 Vitest 验证所有分支。
 */
export function resolveNavigation(to, auth) {
  const meta = to.meta ?? {}

  // 需要登录的页面优先处理：未登录时记下原地址，登录后可以跳回来。
  if (meta.requiresAuth && !auth.isLoggedIn) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (meta.requiresAdmin && !auth.isAdmin) {
    return { name: 'home' }
  }
  if (meta.guestOnly && auth.isLoggedIn) {
    return { name: 'home' }
  }
  return true
}
