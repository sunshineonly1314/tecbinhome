<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { useUserStore, type DeviceListResponse, type KeyDevice } from '@/stores/user'
import { useThemeStore } from '@/stores/theme'

const userStore = useUserStore()
const themeStore = useThemeStore()

// 编辑模式
const editMode = ref(false)
const editForm = ref({
  nickname: '',
  email: '',
})

// 设备管理
const expandedKeyId = ref<string | null>(null)
const deviceList = reactive<Record<string, DeviceListResponse | null>>({})
const loadingDevices = ref<string | null>(null)
const unbindingDevice = ref<string | null>(null)

// 修改密码
const showPasswordModal = ref(false)
const passwordForm = ref({
  oldPassword: '',
  newPassword: '',
  confirmPassword: '',
})
const passwordError = ref('')

onMounted(() => {
  userStore.fetchKeys()
})

// 开始编辑
function startEdit() {
  editForm.value = {
    nickname: userStore.user?.nickname || '',
    email: userStore.user?.email || '',
  }
  editMode.value = true
}

// 保存编辑
async function saveEdit() {
  const result = await userStore.updateProfile({
    nickname: editForm.value.nickname,
    email: editForm.value.email,
  })
  
  if (result.success) {
    editMode.value = false
  } else {
    alert(result.message || '保存失败')
  }
}

// 取消编辑
function cancelEdit() {
  editMode.value = false
}

// 打开修改密码弹窗
function openPasswordModal() {
  passwordForm.value = {
    oldPassword: '',
    newPassword: '',
    confirmPassword: '',
  }
  passwordError.value = ''
  showPasswordModal.value = true
}

// 提交修改密码
async function submitChangePassword() {
  passwordError.value = ''
  
  if (!passwordForm.value.oldPassword) {
    passwordError.value = '> 错误: 请输入当前密码'
    return
  }
  
  if (!passwordForm.value.newPassword || passwordForm.value.newPassword.length < 6) {
    passwordError.value = '> 错误: 新密码至少需要6个字符'
    return
  }
  
  if (passwordForm.value.newPassword !== passwordForm.value.confirmPassword) {
    passwordError.value = '> 错误: 两次输入的密码不一致'
    return
  }
  
  const result = await userStore.changePassword(
    passwordForm.value.oldPassword,
    passwordForm.value.newPassword
  )
  
  if (result.success) {
    showPasswordModal.value = false
    alert('密码修改成功')
  } else {
    passwordError.value = `> 错误: ${result.message || '修改失败'}`
  }
}

// 复制秘钥
function copyKey(keyValue: string) {
  navigator.clipboard.writeText(keyValue)
}

// 格式化日期
function formatDate(dateString: string) {
  const date = new Date(dateString)
  const now = new Date()
  const diff = now.getTime() - date.getTime()
  const days = Math.floor(diff / (1000 * 60 * 60 * 24))
  
  if (days === 0) return '今天'
  if (days === 1) return '1天前'
  if (days < 30) return `${days}天前`
  return date.toLocaleDateString('zh-CN')
}

// 获取状态样式
function getStatusClass(status: string) {
  const map: Record<string, string> = {
    active: 'text-cyber-green border-cyber-green/30 bg-cyber-green/10',
    expired: 'text-dark-subtitle border-dark-border bg-dark-border/20',
    revoked: 'text-cyber-red border-cyber-red/30 bg-cyber-red/10',
  }
  return map[status] || ''
}

function getStatusText(status: string) {
  const map: Record<string, string> = {
    active: '有效',
    expired: '已过期',
    revoked: '已撤销',
  }
  return map[status] || status.toUpperCase()
}

// 切换展开密钥设备列表
async function toggleKeyDevices(keyId: string) {
  if (expandedKeyId.value === keyId) {
    expandedKeyId.value = null
    return
  }
  
  expandedKeyId.value = keyId
  
  // 如果已经加载过，不重复加载
  if (deviceList[keyId]) return
  
  loadingDevices.value = keyId
  const data = await userStore.fetchKeyDevices(keyId)
  deviceList[keyId] = data
  loadingDevices.value = null
}

// 刷新设备列表
async function refreshDevices(keyId: string) {
  loadingDevices.value = keyId
  const data = await userStore.fetchKeyDevices(keyId)
  deviceList[keyId] = data
  loadingDevices.value = null
}

// 解绑设备
async function handleUnbind(keyId: string, device: KeyDevice) {
  if (!confirm(`确定要解绑设备 "${device.deviceName || device.deviceId}" 吗？解绑后该设备需要重新验证授权码。`)) {
    return
  }
  
  unbindingDevice.value = device.deviceId
  const result = await userStore.unbindDevice(keyId, device.deviceId)
  unbindingDevice.value = null
  
  if (result.success) {
    // 刷新设备列表
    await refreshDevices(keyId)
  } else {
    alert(result.message || '解绑失败')
  }
}

// 格式化时间
function formatDateTime(dateString: string | null) {
  if (!dateString) return '未知'
  const date = new Date(dateString)
  return date.toLocaleString('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  })
}
</script>

<template>
  <div
    class="min-h-screen py-12 transition-colors duration-300"
    :class="themeStore.isDark ? 'bg-cyber-gradient bg-grid' : 'bg-light-bg'"
  >
    <div class="max-w-6xl mx-auto px-4 sm:px-6 lg:px-8">
      
      <!-- 页面标题 -->
      <div class="mb-8">
        <div class="flex items-center gap-2 text-xs font-mono text-dark-subtitle mb-2">
          <span class="status-online">在线</span>
        </div>
        <h1 class="text-3xl font-bold">
          <span class="text-white">{{ userStore.user?.nickname || userStore.user?.username }}</span><span class="text-cyber-green">_</span>
        </h1>
        <div class="flex items-center gap-3 mt-2">
          <button
            @click="editMode ? saveEdit() : startEdit()"
            class="text-xs font-mono text-dark-subtitle hover:text-cyber-green transition-colors"
          >
            {{ editMode ? '[ 保存 ]' : '[ 编辑资料 ]' }}
          </button>
          <button
            v-if="!editMode"
            @click="openPasswordModal"
            class="text-xs font-mono text-dark-subtitle hover:text-cyber-blue transition-colors"
          >
            [ 修改密码 ]
          </button>
          <button
            v-if="editMode"
            @click="cancelEdit"
            class="text-xs font-mono text-dark-subtitle hover:text-cyber-red transition-colors"
          >
            [ 取消 ]
          </button>
        </div>
      </div>
      
      <!-- 编辑表单 -->
      <div v-if="editMode" class="cyber-card mb-8">
        <h3 class="text-sm font-mono text-cyber-green mb-4">> 编辑资料</h3>
        <div class="grid md:grid-cols-2 gap-6">
          <div class="space-y-2">
            <label class="text-xs font-mono text-dark-subtitle uppercase">昵称</label>
            <input v-model="editForm.nickname" type="text" class="cyber-input" />
          </div>
          <div class="space-y-2">
            <label class="text-xs font-mono text-dark-subtitle uppercase">邮箱</label>
            <input v-model="editForm.email" type="email" class="cyber-input" />
          </div>
        </div>
      </div>
      
      <!-- 密钥管理 -->
      <div class="cyber-card">
        <div class="flex items-center justify-between mb-6">
          <div class="flex items-center gap-3">
            <svg class="w-5 h-5 text-cyber-green" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 15v2m-6 4h12a2 2 0 002-2v-6a2 2 0 00-2-2H6a2 2 0 00-2 2v6a2 2 0 002 2zm10-10V7a4 4 0 00-8 0v4h8z"/>
            </svg>
            <h2 class="text-lg font-bold text-white">密钥保险库</h2>
          </div>
          <RouterLink to="/tutorial" class="text-xs font-mono text-cyber-green hover:underline">
            + 获取新密钥
          </RouterLink>
        </div>
        
        <!-- 密钥列表 -->
        <div v-if="userStore.loading" class="text-center py-12">
          <div class="animate-spin w-8 h-8 border-2 border-cyber-green border-t-transparent rounded-full mx-auto" />
        </div>
        
        <div v-else-if="userStore.keys.length === 0" class="text-center py-12">
          <div class="text-4xl mb-4">🔑</div>
          <p class="text-dark-subtitle mb-4 font-mono">暂无有效密钥</p>
          <RouterLink to="/tutorial" class="btn-primary inline-block">
            获取密钥
          </RouterLink>
        </div>
        
        <div v-else class="space-y-4">
          <!-- 表头 -->
          <div class="grid grid-cols-12 gap-4 text-xs font-mono text-dark-subtitle uppercase px-4 py-2 border-b border-dark-border">
            <div class="col-span-4">密钥名称</div>
            <div class="col-span-3">密钥</div>
            <div class="col-span-2">状态</div>
            <div class="col-span-3 text-right">操作</div>
          </div>
          
          <!-- 密钥行 -->
          <div
            v-for="key in userStore.keys"
            :key="key.id"
            class="border border-dark-border/30 rounded-lg overflow-hidden"
          >
            <!-- 密钥基本信息 -->
            <div
              class="grid grid-cols-12 gap-4 items-center px-4 py-3 hover:bg-dark-border/20 transition-colors cursor-pointer"
              @click="toggleKeyDevices(key.id)"
            >
              <div class="col-span-4">
                <div class="font-mono text-white text-sm">
                  {{ key.purchaseOrderId || 'Key-' + key.id }}
                </div>
                <div class="text-xs text-dark-subtitle mt-1">
                  创建于 {{ key.createdAt ? formatDate(key.createdAt) : '未知' }}
                </div>
              </div>
              <div class="col-span-3">
                <code class="font-mono text-sm text-dark-subtitle">
                  {{ key.keyValue.slice(0, 8) }}••••{{ key.keyValue.slice(-4) }}
                </code>
              </div>
              <div class="col-span-2">
                <span
                  class="inline-flex px-2 py-1 text-xs font-mono uppercase border rounded"
                  :class="getStatusClass(key.status)"
                >
                  {{ getStatusText(key.status) }}
                </span>
              </div>
              <div class="col-span-3 flex justify-end gap-2">
                <button
                  @click.stop="copyKey(key.keyValue)"
                  class="p-2 rounded hover:bg-dark-border transition-colors text-dark-subtitle hover:text-cyber-green"
                  title="复制密钥"
                >
                  <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 16H6a2 2 0 01-2-2V6a2 2 0 012-2h8a2 2 0 012 2v2m-6 12h8a2 2 0 002-2v-8a2 2 0 00-2-2h-8a2 2 0 00-2 2v8a2 2 0 002 2z"/>
                  </svg>
                </button>
                <button
                  class="p-2 rounded hover:bg-dark-border transition-colors text-dark-subtitle hover:text-cyber-blue"
                  :title="expandedKeyId === key.id ? '收起设备' : '查看设备'"
                >
                  <svg 
                    class="w-4 h-4 transition-transform" 
                    :class="expandedKeyId === key.id ? 'rotate-180' : ''"
                    fill="none" stroke="currentColor" viewBox="0 0 24 24"
                  >
                    <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 9l-7 7-7-7"/>
                  </svg>
                </button>
              </div>
            </div>
            
            <!-- 设备列表（展开） -->
            <Transition
              enter-active-class="transition-all duration-300 ease-out"
              enter-from-class="max-h-0 opacity-0"
              enter-to-class="max-h-96 opacity-100"
              leave-active-class="transition-all duration-200 ease-in"
              leave-from-class="max-h-96 opacity-100"
              leave-to-class="max-h-0 opacity-0"
            >
              <div v-if="expandedKeyId === key.id" class="border-t border-dark-border/30 bg-dark-border/10 overflow-hidden">
                <!-- 加载中 -->
                <div v-if="loadingDevices === key.id" class="p-4 text-center">
                  <div class="animate-spin w-5 h-5 border-2 border-cyber-green border-t-transparent rounded-full mx-auto" />
                  <p class="text-xs text-dark-subtitle mt-2 font-mono">加载设备列表...</p>
                </div>
                
                <!-- 设备列表 -->
                <div v-else-if="deviceList[key.id]" class="p-4">
                  <div class="flex items-center justify-between mb-3">
                    <h4 class="text-xs font-mono text-cyber-green uppercase">
                      已绑定设备 ({{ deviceList[key.id]!.boundCount }}/{{ deviceList[key.id]!.deviceLimit }})
                    </h4>
                    <button
                      @click.stop="refreshDevices(key.id)"
                      class="text-xs font-mono text-dark-subtitle hover:text-cyber-green transition-colors"
                    >
                      [ 刷新 ]
                    </button>
                  </div>
                  
                  <!-- 无设备 -->
                  <div v-if="deviceList[key.id]!.devices.length === 0" class="text-center py-4">
                    <p class="text-sm text-dark-subtitle font-mono">暂无绑定设备</p>
                  </div>
                  
                  <!-- 设备项 -->
                  <div v-else class="space-y-2">
                    <div
                      v-for="device in deviceList[key.id]!.devices"
                      :key="device.deviceId"
                      class="flex items-center justify-between p-3 rounded-lg bg-dark-bg/50 border border-dark-border/20"
                    >
                      <div class="flex items-center gap-3">
                        <!-- 设备图标 -->
                        <div class="w-10 h-10 rounded-lg bg-cyber-blue/10 border border-cyber-blue/30 flex items-center justify-center">
                          <svg class="w-5 h-5 text-cyber-blue" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                            <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9.75 17L9 20l-1 1h8l-1-1-.75-3M3 13h18M5 17h14a2 2 0 002-2V5a2 2 0 00-2-2H5a2 2 0 00-2 2v10a2 2 0 002 2z"/>
                          </svg>
                        </div>
                        <div>
                          <div class="font-mono text-sm text-white flex items-center gap-2">
                            {{ device.deviceName || '未命名设备' }}
                            <span v-if="device.isCurrent" class="text-xs px-1.5 py-0.5 bg-cyber-green/20 text-cyber-green rounded">当前</span>
                          </div>
                          <div class="text-xs text-dark-subtitle mt-0.5 font-mono">
                            {{ device.osInfo || device.deviceId.slice(0, 16) + '...' }}
                          </div>
                          <div class="text-xs text-dark-subtitle/70 mt-0.5">
                            最后活跃: {{ formatDateTime(device.lastActiveAt) }}
                          </div>
                        </div>
                      </div>
                      <button
                        @click.stop="handleUnbind(key.id, device)"
                        :disabled="unbindingDevice === device.deviceId"
                        class="px-3 py-1.5 text-xs font-mono rounded border transition-all"
                        :class="unbindingDevice === device.deviceId
                          ? 'border-dark-border text-dark-subtitle cursor-wait'
                          : 'border-cyber-red/30 text-cyber-red hover:bg-cyber-red/10'"
                      >
                        {{ unbindingDevice === device.deviceId ? '解绑中...' : '解绑' }}
                      </button>
                    </div>
                  </div>
                </div>
                
                <!-- 加载失败 -->
                <div v-else class="p-4 text-center">
                  <p class="text-xs text-cyber-red font-mono">加载设备列表失败</p>
                  <button
                    @click.stop="refreshDevices(key.id)"
                    class="mt-2 text-xs font-mono text-dark-subtitle hover:text-cyber-green"
                  >
                    [ 重试 ]
                  </button>
                </div>
              </div>
            </Transition>
          </div>
        </div>
      </div>
      
    </div>
    
    <!-- 修改密码弹窗 -->
    <Teleport to="body">
      <Transition
        enter-active-class="transition ease-out duration-200"
        enter-from-class="opacity-0"
        enter-to-class="opacity-100"
        leave-active-class="transition ease-in duration-150"
        leave-from-class="opacity-100"
        leave-to-class="opacity-0"
      >
        <div
          v-if="showPasswordModal"
          class="fixed inset-0 z-50 flex items-center justify-center p-4"
        >
          <div
            class="absolute inset-0 bg-black/80 backdrop-blur-sm"
            @click="showPasswordModal = false"
          />
          
            <div class="relative z-10 max-w-md w-full cyber-card">
            <h3 class="text-lg font-bold text-white mb-2">修改密码</h3>
            <p class="text-xs font-mono text-dark-subtitle mb-6">> 更新安全密钥</p>
            
            <div
              v-if="passwordError"
              class="mb-4 p-3 rounded-lg bg-cyber-red/10 border border-cyber-red/30 font-mono text-sm text-cyber-red"
            >
              {{ passwordError }}
            </div>
            
            <form @submit.prevent="submitChangePassword" class="space-y-4">
              <div class="space-y-2">
                <label class="text-xs font-mono text-dark-subtitle uppercase">当前密码</label>
                <input
                  v-model="passwordForm.oldPassword"
                  type="password"
                  class="cyber-input"
                />
              </div>
              
              <div class="space-y-2">
                <label class="text-xs font-mono text-dark-subtitle uppercase">新密码</label>
                <input
                  v-model="passwordForm.newPassword"
                  type="password"
                  class="cyber-input"
                />
              </div>
              
              <div class="space-y-2">
                <label class="text-xs font-mono text-dark-subtitle uppercase">确认新密码</label>
                <input
                  v-model="passwordForm.confirmPassword"
                  type="password"
                  class="cyber-input"
                />
              </div>
              
              <div class="flex gap-4 pt-4">
                <button type="submit" class="btn-primary flex-1 font-mono text-sm">
                  确认
                </button>
                <button
                  type="button"
                  @click="showPasswordModal = false"
                  class="btn-secondary flex-1 font-mono text-sm"
                >
                  取消
                </button>
              </div>
            </form>
          </div>
        </div>
      </Transition>
    </Teleport>
  </div>
</template>
