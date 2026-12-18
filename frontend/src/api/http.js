import axios from 'axios'

/**
 * 读取 Cookie 中的 CSRF token。
 * 后端使用 CookieCsrfTokenRepository：HttpOnly=false 的 XSRF-TOKEN Cookie
 * 需要由前端读出并放到 X-XSRF-TOKEN 请求头中，形成“双提交”防护。
 */
function readCookie(name) {
  const prefix = `${name}=`
  const item = document.cookie
    .split('; ')
    .find((cookie) => cookie.startsWith(prefix))

  return item ? decodeURIComponent(item.slice(prefix.length)) : ''
}

const http = axios.create({
  baseURL: '/api/v1',
  withCredentials: true,
  timeout: 15_000,
})

http.interceptors.request.use((config) => {
  const method = (config.method ?? 'get').toLowerCase()
  if (!['get', 'head', 'options'].includes(method)) {
    const token = readCookie('XSRF-TOKEN')
    if (token) {
      config.headers.set('X-XSRF-TOKEN', token)
    }
  }
  return config
})

http.interceptors.response.use(
  (response) => {
    const body = response.data
    // 后端统一返回 { code, message, data }。这里把 data 直接交给页面。
    if (body && typeof body.code === 'number') {
      if (body.code !== 0) {
        const error = new Error(body.message || '请求失败')
        error.code = body.code
        return Promise.reject(error)
      }
      return body.data
    }
    return body
  },
  (error) => {
    const status = error.response?.status
    const serverMessage = error.response?.data?.message
    let message = serverMessage

    if (!message) {
      if (status === 401) {
        message = '请先登录'
      } else if (status === 403) {
        message = '请求被拒绝，可能是会话或 CSRF 令牌已失效'
      } else if (status >= 500) {
        message = '服务器开小差了，请稍后再试'
      } else {
        message = '网络异常，请确认后端服务已启动'
      }
    }

    const normalized = new Error(message)
    normalized.status = status
    normalized.payload = error.response?.data
    return Promise.reject(normalized)
  },
)

/**
 * 获取/刷新 CSRF Cookie。登录、注册、退出前以及应用启动时调用。
 * 返回值形如 { headerName, cookieName, token }。
 */
export function fetchCsrf() {
  return http.get('/auth/csrf')
}

export default http
