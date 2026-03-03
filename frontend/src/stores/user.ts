import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import request from '@/utils/request'

export interface User {
  id: string
  username: string
  nickname: string
  avatar: string
  email: string
  hasValidKey: boolean
}

export interface VerificationKey {
  id: string
  keyValue: string
  status: 'active' | 'expired' | 'revoked'
  expiresAt: string
  purchaseOrderId: string
  createdAt?: string
}

export interface KeyDevice {
  deviceId: string
  deviceName: string
  osInfo: string
  firstBindAt: string
  lastActiveAt: string
  isCurrent: boolean
}

export interface DeviceListResponse {
  deviceLimit: number
  boundCount: number
  devices: KeyDevice[]
}

export const useUserStore = defineStore('user', () => {
  // 状态
  const user = ref<User | null>(null)
  const token = ref<string | null>(null)
  const keys = ref<VerificationKey[]>([])
  const loading = ref(false)
  
  // 计算属性
  const isLoggedIn = computed(() => !!token.value && !!user.value)
  const hasValidKey = computed(() => user.value?.hasValidKey || keys.value.some(k => k.status === 'active'))
  
  // 初始化 - 从 localStorage 恢复状态
  function init() {
    const savedToken = localStorage.getItem('token')
    const savedUser = localStorage.getItem('user')
    
    if (savedToken && savedUser) {
      token.value = savedToken
      try {
        user.value = JSON.parse(savedUser)
      } catch (e) {
        // JSON 解析失败，清除无效数据
        logout()
        return
      }
      
      // 验证 token 有效性（使用新的 axios 实例，自动带 token）
      verifyToken()
    }
  }
  
  // 验证 token
  async function verifyToken() {
    try {
      const response = await request.get('/auth/verify')
      if (!response.data.data?.valid) {
        logout()
      }
    } catch (error) {
      // 401 会被拦截器自动处理
      logout()
    }
  }
  
  // 注册
  async function register(username: string, password: string, nickname?: string) {
    loading.value = true
    try {
      const response = await request.post('/auth/register', {
        username,
        password,
        nickname: nickname || username,
      })
      
      if (response.data.code === 200) {
        const data = response.data.data
        loginSuccess(data)
        return { success: true }
      } else {
        return { success: false, message: response.data.message }
      }
    } catch (error: any) {
      return { success: false, message: error.response?.data?.message || '注册失败' }
    } finally {
      loading.value = false
    }
  }
  
  // 登录
  async function login(username: string, password: string) {
    loading.value = true
    try {
      const response = await request.post('/auth/login', {
        username,
        password,
      })
      
      if (response.data.code === 200) {
        const data = response.data.data
        loginSuccess(data)
        return { success: true }
      } else {
        return { success: false, message: response.data.message }
      }
    } catch (error: any) {
      return { success: false, message: error.response?.data?.message || '登录失败' }
    } finally {
      loading.value = false
    }
  }
  
  // 登录成功处理
  function loginSuccess(data: { user: User; token: string }) {
    user.value = data.user
    token.value = data.token
    
    // 保存到 localStorage（request 拦截器会自动从 localStorage 读取 token）
    localStorage.setItem('token', data.token)
    localStorage.setItem('user', JSON.stringify(data.user))
  }
  
  // 退出登录
  function logout() {
    user.value = null
    token.value = null
    keys.value = []
    
    // 清除 localStorage
    localStorage.removeItem('token')
    localStorage.removeItem('user')
  }
  
  // 获取验证秘钥列表
  async function fetchKeys() {
    if (!isLoggedIn.value) return
    
    loading.value = true
    try {
      const response = await request.get('/user/keys')
      if (response.data.code === 200) {
        keys.value = response.data.data
      }
    } catch (error) {
      console.error('获取验证秘钥失败:', error)
    } finally {
      loading.value = false
    }
  }
  
  // 获取用户信息
  async function fetchProfile() {
    if (!isLoggedIn.value) return
    
    loading.value = true
    try {
      const response = await request.get('/user/profile')
      if (response.data.code === 200) {
        user.value = response.data.data
        localStorage.setItem('user', JSON.stringify(response.data.data))
      }
    } catch (error) {
      console.error('获取用户信息失败:', error)
    } finally {
      loading.value = false
    }
  }
  
  // 更新用户信息
  async function updateProfile(data: { nickname?: string; avatar?: string; email?: string }) {
    loading.value = true
    try {
      const response = await request.put('/user/profile', data)
      if (response.data.code === 200) {
        user.value = { ...user.value, ...response.data.data } as User
        localStorage.setItem('user', JSON.stringify(user.value))
        return { success: true }
      } else {
        return { success: false, message: response.data.message }
      }
    } catch (error: any) {
      return { success: false, message: error.response?.data?.message || '更新失败' }
    } finally {
      loading.value = false
    }
  }
  
  // 修改密码
  async function changePassword(oldPassword: string, newPassword: string) {
    loading.value = true
    try {
      const response = await request.put('/user/password', {
        oldPassword,
        newPassword,
      })
      if (response.data.code === 200) {
        return { success: true }
      } else {
        return { success: false, message: response.data.message }
      }
    } catch (error: any) {
      return { success: false, message: error.response?.data?.message || '修改失败' }
    } finally {
      loading.value = false
    }
  }
  
  // 获取密钥绑定的设备列表
  async function fetchKeyDevices(keyId: string): Promise<DeviceListResponse | null> {
    try {
      const response = await request.get(`/user/keys/${keyId}/devices`)
      if (response.data.code === 200) {
        return response.data.data
      }
      return null
    } catch (error) {
      console.error('获取设备列表失败:', error)
      return null
    }
  }
  
  // 解绑设备
  async function unbindDevice(keyId: string, deviceId: string) {
    try {
      const response = await request.delete(`/user/keys/${keyId}/devices/${deviceId}`)
      if (response.data.code === 200) {
        return { success: true }
      } else {
        return { success: false, message: response.data.message }
      }
    } catch (error: any) {
      return { success: false, message: error.response?.data?.message || '解绑失败' }
    }
  }
  
  return {
    // 状态
    user,
    token,
    keys,
    loading,
    
    // 计算属性
    isLoggedIn,
    hasValidKey,
    
    // 方法
    init,
    register,
    login,
    loginSuccess,
    logout,
    fetchKeys,
    fetchProfile,
    updateProfile,
    changePassword,
    fetchKeyDevices,
    unbindDevice,
  }
})
