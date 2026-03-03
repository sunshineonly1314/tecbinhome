import axios, { type AxiosInstance, type AxiosRequestConfig, type AxiosResponse, type InternalAxiosRequestConfig } from 'axios'
import { siteConfig } from '@/config/site'

// 创建 axios 实例
const request: AxiosInstance = axios.create({
  baseURL: siteConfig.api.baseUrl,
  timeout: 15000,
  headers: {
    'Content-Type': 'application/json',
  },
})

// Token 获取函数（避免循环依赖）
const getToken = (): string | null => {
  return localStorage.getItem('token')
}

// 清除认证信息
const clearAuth = (): void => {
  localStorage.removeItem('token')
  localStorage.removeItem('user')
}

// 请求拦截器
request.interceptors.request.use(
  (config: InternalAxiosRequestConfig) => {
    const token = getToken()
    if (token && config.headers) {
      config.headers['Authorization'] = `Bearer ${token}`
    }
    return config
  },
  (error) => {
    console.error('请求错误:', error)
    return Promise.reject(error)
  }
)

// 响应拦截器
request.interceptors.response.use(
  (response: AxiosResponse) => {
    return response
  },
  (error) => {
    if (error.response) {
      const status = error.response.status
      
      switch (status) {
        case 401:
          // 未授权，清除本地认证信息并跳转登录
          console.warn('认证失败，Token 已过期或无效')
          clearAuth()
          // 使用 window.location 避免循环依赖
          const currentPath = window.location.pathname
          if (currentPath !== '/login') {
            window.location.href = `/login?redirect=${encodeURIComponent(currentPath)}`
          }
          break
          
        case 403:
          console.error('没有权限访问该资源')
          break
          
        case 404:
          console.error('请求的资源不存在')
          break
          
        case 500:
          console.error('服务器内部错误')
          break
          
        default:
          console.error(`请求失败: ${status}`)
      }
    } else if (error.request) {
      // 请求已发送但没有收到响应
      console.error('网络错误，请检查网络连接')
    } else {
      console.error('请求配置错误:', error.message)
    }
    
    return Promise.reject(error)
  }
)

// 封装 GET 请求
export const get = <T = any>(url: string, config?: AxiosRequestConfig): Promise<AxiosResponse<T>> => {
  return request.get<T>(url, config)
}

// 封装 POST 请求
export const post = <T = any>(url: string, data?: any, config?: AxiosRequestConfig): Promise<AxiosResponse<T>> => {
  return request.post<T>(url, data, config)
}

// 封装 PUT 请求
export const put = <T = any>(url: string, data?: any, config?: AxiosRequestConfig): Promise<AxiosResponse<T>> => {
  return request.put<T>(url, data, config)
}

// 封装 DELETE 请求
export const del = <T = any>(url: string, config?: AxiosRequestConfig): Promise<AxiosResponse<T>> => {
  return request.delete<T>(url, config)
}

export default request
