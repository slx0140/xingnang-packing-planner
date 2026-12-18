import axios from 'axios'
import { getToken, clearSession } from '../store/auth'

const http = axios.create({
  baseURL: '/api',
  timeout: 16000,
})

http.interceptors.request.use((config) => {
  const token = getToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === 0) return body.data
      const error = new Error(body.message || '请求失败')
      error.code = body.code
      error.data = body.data
      return Promise.reject(error)
    }
    return body
  },
  (error) => {
    const status = error.response ? error.response.status : 0
    const body = error.response ? error.response.data : null
    if (status === 401) {
      // 登录/注册接口本身不跳转，只把错误信息交给页面展示
      const path = window.location.pathname
      if (!path.startsWith('/login') && !path.startsWith('/register')) {
        clearSession()
        const redirect = encodeURIComponent(window.location.pathname + window.location.search)
        window.location.href = `/login?redirect=${redirect}`
      }
    }
    let message = body && body.message ? body.message : '请求失败，请稍后重试'
    if (error.code === 'ECONNABORTED') {
      message = '请求超时，请稍后重试'
    } else if (!error.response) {
      message = '网络异常，请确认后端服务已启动'
    }
    const wrapped = new Error(message)
    wrapped.status = status
    wrapped.code = body ? body.code : undefined
    wrapped.data = body ? body.data : null
    return Promise.reject(wrapped)
  }
)

export default http
