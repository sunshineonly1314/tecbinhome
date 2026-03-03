<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useThemeStore } from '@/stores/theme'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const themeStore = useThemeStore()
const route = useRoute()
const userStore = useUserStore()

// 表单模式：login / register
const mode = ref<'login' | 'register'>('login')

// 表单数据
const form = ref({
  username: '',
  password: '',
  confirmPassword: '',
  nickname: '',
  email: '',
})

// 错误信息
const errorMsg = ref('')

// 是否提交中
const submitting = computed(() => userStore.loading)

// 密码可见性
const showPassword = ref(false)

// 动画状态
const loaded = ref(false)

onMounted(() => {
  setTimeout(() => {
    loaded.value = true
  }, 100)
})

// 切换模式
function switchMode(newMode: 'login' | 'register') {
  mode.value = newMode
  errorMsg.value = ''
  form.value = {
    username: '',
    password: '',
    confirmPassword: '',
    nickname: '',
    email: '',
  }
}

// 表单验证
function validate(): boolean {
  errorMsg.value = ''
  
  if (!form.value.username.trim()) {
    errorMsg.value = '> 错误: 请输入用户名'
    return false
  }
  
  if (form.value.username.length < 3 || form.value.username.length > 20) {
    errorMsg.value = '> 错误: 用户名长度需为 3-20 个字符'
    return false
  }
  
  if (!form.value.password) {
    errorMsg.value = '> 错误: 请输入密码'
    return false
  }
  
  if (form.value.password.length < 6) {
    errorMsg.value = '> 错误: 密码至少需要 6 个字符'
    return false
  }
  
  if (mode.value === 'register') {
    if (form.value.password !== form.value.confirmPassword) {
      errorMsg.value = '> 错误: 两次输入的密码不一致'
      return false
    }
  }
  
  return true
}

// 提交登录
async function handleLogin() {
  if (!validate()) return
  
  const result = await userStore.login(form.value.username, form.value.password)
  
  if (result.success) {
    const redirect = route.query.redirect as string
    router.push(redirect || '/')
  } else {
    errorMsg.value = `> 错误: ${result.message || '登录失败'}`
  }
}

// 提交注册
async function handleRegister() {
  if (!validate()) return
  
  const result = await userStore.register(
    form.value.username,
    form.value.password,
    form.value.nickname || form.value.username
  )
  
  if (result.success) {
    const redirect = route.query.redirect as string
    router.push(redirect || '/')
  } else {
    errorMsg.value = `> 错误: ${result.message || '注册失败'}`
  }
}

// 提交表单
function handleSubmit() {
  if (mode.value === 'login') {
    handleLogin()
  } else {
    handleRegister()
  }
}
</script>

<template>
  <div
    class="min-h-screen flex items-center justify-center transition-colors duration-300"
    :class="themeStore.isDark ? 'bg-cyber-gradient bg-grid' : 'bg-light-bg'"
  >
    <!-- 背景效果 -->
    <div class="fixed inset-0 pointer-events-none">
      <div class="absolute top-1/4 left-1/4 w-96 h-96 bg-cyber-green/5 rounded-full blur-3xl" />
      <div class="absolute bottom-1/4 right-1/4 w-96 h-96 bg-cyber-blue/5 rounded-full blur-3xl" />
    </div>
    
    <div
      class="relative w-full max-w-md mx-4 transition-all duration-700"
      :class="loaded ? 'opacity-100 translate-y-0' : 'opacity-0 translate-y-8'"
    >
      <!-- Logo -->
      <div class="text-center mb-12">
        <RouterLink to="/" class="inline-flex items-center gap-3 group">
          <div class="w-12 h-12 rounded-xl bg-cyber-green/10 border border-cyber-green/30 flex items-center justify-center">
            <span class="text-cyber-green text-xl font-bold">T</span>
          </div>
          <span class="text-2xl font-bold tracking-tight">
            <span class="text-white">TEC</span><span class="text-cyber-green">BINAI</span>
          </span>
        </RouterLink>
      </div>
      
      <!-- 模式切换 -->
      <div class="flex justify-center mb-8">
        <button
          @click="switchMode('login')"
          class="px-6 py-2 text-sm font-mono uppercase tracking-wider transition-all"
          :class="mode === 'login'
            ? 'text-cyber-green border-b-2 border-cyber-green'
            : 'text-dark-subtitle hover:text-white'"
        >
          [ 登录 ]
        </button>
        <button
          @click="switchMode('register')"
          class="px-6 py-2 text-sm font-mono uppercase tracking-wider transition-all"
          :class="mode === 'register'
            ? 'text-cyber-green border-b-2 border-cyber-green'
            : 'text-dark-subtitle hover:text-white'"
        >
          [ 注册 ]
        </button>
      </div>
      
      <!-- 提示文字 -->
      <p class="text-center text-dark-subtitle text-sm font-mono mb-8">
        {{ mode === 'login' ? '验证您的身份以开始使用' : '创建账号以进入系统' }}
      </p>
      
      <!-- 错误提示 -->
      <div
        v-if="errorMsg"
        class="mb-6 p-3 rounded-lg bg-cyber-red/10 border border-cyber-red/30 font-mono text-sm text-cyber-red"
      >
        {{ errorMsg }}
      </div>
      
      <!-- 表单 -->
      <form @submit.prevent="handleSubmit" class="space-y-6">
        <!-- 用户名 -->
        <div class="space-y-2">
          <label class="flex items-center gap-2 text-xs font-mono uppercase tracking-wider text-dark-subtitle">
            <span class="w-4 h-4 rounded bg-cyber-green/20 flex items-center justify-center text-cyber-green">
              <svg class="w-2.5 h-2.5" fill="currentColor" viewBox="0 0 20 20">
                <path d="M16.707 5.293a1 1 0 010 1.414l-8 8a1 1 0 01-1.414 0l-4-4a1 1 0 011.414-1.414L8 12.586l7.293-7.293a1 1 0 011.414 0z"/>
              </svg>
            </span>
            账号
          </label>
          <input
            v-model="form.username"
            type="text"
            placeholder="请输入用户名"
            class="cyber-input"
            :disabled="submitting"
            autocomplete="username"
          />
        </div>
        
        <!-- 昵称（仅注册） -->
        <div v-if="mode === 'register'" class="space-y-2">
          <label class="flex items-center gap-2 text-xs font-mono uppercase tracking-wider text-dark-subtitle">
            <span class="w-4 h-4 rounded bg-cyber-green/20 flex items-center justify-center text-cyber-green">
              <svg class="w-2.5 h-2.5" fill="currentColor" viewBox="0 0 20 20">
                <path d="M16.707 5.293a1 1 0 010 1.414l-8 8a1 1 0 01-1.414 0l-4-4a1 1 0 011.414-1.414L8 12.586l7.293-7.293a1 1 0 011.414 0z"/>
              </svg>
            </span>
            昵称（可选）
          </label>
          <input
            v-model="form.nickname"
            type="text"
            placeholder="显示名称"
            class="cyber-input"
            :disabled="submitting"
          />
        </div>
        
        <!-- 密码 -->
        <div class="space-y-2">
          <label class="flex items-center gap-2 text-xs font-mono uppercase tracking-wider text-dark-subtitle">
            <span class="w-4 h-4 rounded bg-cyber-green/20 flex items-center justify-center text-cyber-green">
              <svg class="w-2.5 h-2.5" fill="currentColor" viewBox="0 0 20 20">
                <path d="M16.707 5.293a1 1 0 010 1.414l-8 8a1 1 0 01-1.414 0l-4-4a1 1 0 011.414-1.414L8 12.586l7.293-7.293a1 1 0 011.414 0z"/>
              </svg>
            </span>
            密码
          </label>
          <div class="relative">
            <input
              v-model="form.password"
              :type="showPassword ? 'text' : 'password'"
              placeholder="••••••••"
              class="cyber-input pr-12"
              :disabled="submitting"
              autocomplete="current-password"
            />
            <button
              type="button"
              @click="showPassword = !showPassword"
              class="absolute right-3 top-1/2 -translate-y-1/2 text-dark-subtitle hover:text-cyber-green transition-colors"
            >
              <svg v-if="!showPassword" class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z"/>
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"/>
              </svg>
              <svg v-else class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M13.875 18.825A10.05 10.05 0 0112 19c-4.478 0-8.268-2.943-9.543-7a9.97 9.97 0 011.563-3.029m5.858.908a3 3 0 114.243 4.243M9.878 9.878l4.242 4.242M9.88 9.88l-3.29-3.29m7.532 7.532l3.29 3.29M3 3l3.59 3.59m0 0A9.953 9.953 0 0112 5c4.478 0 8.268 2.943 9.543 7a10.025 10.025 0 01-4.132 5.411m0 0L21 21"/>
              </svg>
            </button>
          </div>
        </div>
        
        <!-- 确认密码（仅注册） -->
        <div v-if="mode === 'register'" class="space-y-2">
          <label class="flex items-center gap-2 text-xs font-mono uppercase tracking-wider text-dark-subtitle">
            <span class="w-4 h-4 rounded bg-cyber-green/20 flex items-center justify-center text-cyber-green">
              <svg class="w-2.5 h-2.5" fill="currentColor" viewBox="0 0 20 20">
                <path d="M16.707 5.293a1 1 0 010 1.414l-8 8a1 1 0 01-1.414 0l-4-4a1 1 0 011.414-1.414L8 12.586l7.293-7.293a1 1 0 011.414 0z"/>
              </svg>
            </span>
            确认密码
          </label>
          <input
            v-model="form.confirmPassword"
            type="password"
            placeholder="••••••••"
            class="cyber-input"
            :disabled="submitting"
          />
        </div>
        
        <!-- 提交按钮 -->
        <button
          type="submit"
          class="w-full py-4 rounded-lg font-mono text-sm uppercase tracking-widest transition-all duration-300 flex items-center justify-center gap-3"
          :class="submitting
            ? 'bg-dark-border text-dark-subtitle cursor-wait'
            : 'bg-cyber-green text-black hover:shadow-neon-green'"
          :disabled="submitting"
        >
          <svg
            v-if="submitting"
            class="animate-spin w-5 h-5"
            fill="none"
            viewBox="0 0 24 24"
          >
            <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"/>
            <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z"/>
          </svg>
          <span v-if="submitting">处理中...</span>
          <span v-else>{{ mode === 'login' ? '登录' : '注册' }}</span>
          <span v-if="!submitting">→</span>
        </button>
      </form>
      
      <!-- 底部信息 -->
      <div class="mt-12 text-center">
        <div class="flex items-center justify-center gap-4 text-xs font-mono text-dark-subtitle">
          <span class="flex items-center gap-1">
            <span class="w-2 h-2 rounded-full bg-cyber-green animate-pulse" />
            系统版本 4.0.2
          </span>
          <span>●</span>
          <span>在线</span>
        </div>
        <p class="mt-2 text-xs text-dark-subtitle/50 font-mono">
          加密连接 // 256位
        </p>
      </div>
    </div>
  </div>
</template>
