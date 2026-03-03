<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { useThemeStore } from '@/stores/theme'
import { siteConfig } from '@/config/site'
import request from '@/utils/request'

const route = useRoute()
const themeStore = useThemeStore()
const loaded = ref(false)

// 从 URL 参数获取授权码
const keyFromUrl = computed(() => route.query.key as string || '')
const promoFromUrl = computed(() => route.query.promo as string || '')

// 表单数据
const licenseKey = ref('')
const loading = ref(false)
const keyInfo = ref<any>(null)
const error = ref('')
const selectedDuration = ref(1) // 续费年数

onMounted(() => {
  setTimeout(() => {
    loaded.value = true
  }, 100)
  
  // 预填授权码
  if (keyFromUrl.value) {
    licenseKey.value = keyFromUrl.value
    checkKey()
  }
})

// 续费选项
const renewOptions = [
  { duration: 1, price: 99, originalPrice: 199, discount: '5折', popular: true },
  { duration: 2, price: 179, originalPrice: 398, discount: '4.5折', popular: false },
  { duration: 3, price: 249, originalPrice: 597, discount: '4.2折', popular: false },
]

const selectedOption = computed(() => {
  return renewOptions.find(o => o.duration === selectedDuration.value)
})

// 查询授权码信息
async function checkKey() {
  if (!licenseKey.value.trim()) {
    error.value = '请输入授权码'
    return
  }
  
  loading.value = true
  error.value = ''
  keyInfo.value = null
  
  try {
    // 调用简化的验证接口获取授权码信息
    const response = await request.post('/api/v1/license/verify', {
      key: licenseKey.value.trim(),
      deviceId: 'web-renew-check-' + Date.now(),
      timestamp: Date.now(),
      nonce: Math.random().toString(36).substring(2, 18),
      sign: 'skip' // 网页端跳过签名验证
    })
    
    if (response.data?.valid) {
      keyInfo.value = {
        tier: response.data.license?.tier || 'basic',
        tierName: response.data.license?.tierName || '基础版',
        expiresAt: response.data.license?.expiresAt,
        daysRemaining: response.data.license?.daysRemaining || 0,
      }
    } else if (response.data?.errorCode === 1002) {
      // 已过期的授权码也可以续费
      keyInfo.value = {
        tier: 'basic',
        tierName: '基础版',
        expiresAt: null,
        daysRemaining: 0,
        expired: true,
      }
    } else {
      error.value = response.data?.errorMessage || '授权码无效'
    }
  } catch (e: any) {
    error.value = e.message || '查询失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

// 跳转到支付
function handleRenew() {
  // 带上授权码参数跳转到闲鱼
  const url = new URL(siteConfig.purchase.xianyu)
  // 可以在备注中填写授权码
  window.open(url.toString(), '_blank')
}

// 格式化日期
function formatDate(dateStr: string | null) {
  if (!dateStr) return '已过期'
  const date = new Date(dateStr)
  return date.toLocaleDateString('zh-CN', { year: 'numeric', month: 'long', day: 'numeric' })
}
</script>

<template>
  <div
    class="min-h-screen transition-colors duration-300 py-12"
    :class="themeStore.isDark ? 'bg-cyber-gradient bg-grid' : 'bg-light-bg'"
  >
    <!-- 背景效果 -->
    <div class="fixed inset-0 pointer-events-none overflow-hidden">
      <div class="absolute top-0 left-1/4 w-[800px] h-[800px] bg-cyber-green/3 rounded-full blur-3xl" />
      <div class="absolute bottom-0 right-1/4 w-[600px] h-[600px] bg-cyber-blue/3 rounded-full blur-3xl" />
    </div>
    
    <div class="relative max-w-3xl mx-auto px-4 sm:px-6 lg:px-8">
      <!-- 标题 -->
      <div 
        class="text-center mb-12 transition-all duration-700"
        :class="loaded ? 'opacity-100 translate-y-0' : 'opacity-0 translate-y-8'"
      >
        <h1 class="text-4xl lg:text-5xl font-bold mb-4">
          <span :class="themeStore.isDark ? 'text-white' : 'text-light-title'">授权</span>
          <span class="text-gradient-cyber">续费</span>
        </h1>
        <p class="text-lg" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
          续费后有效期将自动延长
        </p>
      </div>
      
      <!-- 授权码输入 -->
      <div 
        class="rounded-2xl border p-6 lg:p-8 mb-8 transition-all duration-700 delay-100"
        :class="[
          loaded ? 'opacity-100 translate-y-0' : 'opacity-0 translate-y-8',
          themeStore.isDark ? 'border-dark-border bg-dark-card/50' : 'border-light-border bg-white'
        ]"
      >
        <h2 class="text-xl font-bold mb-4" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">
          1. 输入您的授权码
        </h2>
        
        <div class="flex gap-4">
          <input
            v-model="licenseKey"
            type="text"
            placeholder="请输入授权码，如 clawd-xxxx-xxxx-xxxx-xxxx"
            class="flex-1 px-4 py-3 rounded-xl border text-base transition-colors"
            :class="themeStore.isDark 
              ? 'border-dark-border bg-dark-bg text-white placeholder-slate-500 focus:border-cyber-green'
              : 'border-light-border bg-white text-light-title placeholder-slate-400 focus:border-cyber-green'"
            @keyup.enter="checkKey"
          />
          <button
            @click="checkKey"
            :disabled="loading"
            class="px-6 py-3 rounded-xl bg-cyber-green text-white font-semibold transition-all hover:shadow-brand-green disabled:opacity-50"
          >
            {{ loading ? '查询中...' : '查询' }}
          </button>
        </div>
        
        <!-- 错误提示 -->
        <p v-if="error" class="mt-3 text-red-500 text-sm">
          {{ error }}
        </p>
        
        <!-- 授权信息展示 -->
        <div 
          v-if="keyInfo"
          class="mt-6 p-4 rounded-xl border transition-all"
          :class="keyInfo.expired 
            ? 'border-red-500/30 bg-red-500/10' 
            : 'border-cyber-green/30 bg-cyber-green/10'"
        >
          <div class="flex items-center justify-between mb-3">
            <span class="font-semibold" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">
              {{ keyInfo.tierName }}
            </span>
            <span 
              class="px-3 py-1 rounded-full text-sm font-medium"
              :class="keyInfo.expired 
                ? 'bg-red-500/20 text-red-500' 
                : 'bg-cyber-green/20 text-cyber-green'"
            >
              {{ keyInfo.expired ? '已过期' : `剩余 ${keyInfo.daysRemaining} 天` }}
            </span>
          </div>
          <p class="text-sm" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
            到期时间：{{ formatDate(keyInfo.expiresAt) }}
          </p>
        </div>
      </div>
      
      <!-- 续费选项 -->
      <div 
        v-if="keyInfo"
        class="rounded-2xl border p-6 lg:p-8 mb-8 transition-all duration-700 delay-200"
        :class="[
          loaded ? 'opacity-100 translate-y-0' : 'opacity-0 translate-y-8',
          themeStore.isDark ? 'border-dark-border bg-dark-card/50' : 'border-light-border bg-white'
        ]"
      >
        <h2 class="text-xl font-bold mb-4" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">
          2. 选择续费时长
        </h2>
        
        <div class="grid grid-cols-3 gap-4">
          <div
            v-for="option in renewOptions"
            :key="option.duration"
            class="relative p-4 rounded-xl border cursor-pointer transition-all"
            :class="selectedDuration === option.duration
              ? 'border-cyber-green bg-cyber-green/10'
              : themeStore.isDark
                ? 'border-dark-border hover:border-cyber-green/50'
                : 'border-light-border hover:border-cyber-green/50'"
            @click="selectedDuration = option.duration"
          >
            <!-- 推荐标签 -->
            <div 
              v-if="option.popular"
              class="absolute -top-2 -right-2 px-2 py-0.5 rounded-full text-xs font-semibold bg-gradient-to-r from-amber-500 to-yellow-500 text-white"
            >
              推荐
            </div>
            
            <div class="text-center">
              <div class="text-2xl font-bold mb-1" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">
                {{ option.duration }}年
              </div>
              <div class="text-2xl font-bold text-cyber-green mb-1">
                ¥{{ option.price }}
              </div>
              <div class="text-xs line-through" :class="themeStore.isDark ? 'text-slate-500' : 'text-slate-400'">
                ¥{{ option.originalPrice }}
              </div>
              <div class="mt-2 text-xs font-semibold text-red-500">
                {{ option.discount }}
              </div>
            </div>
          </div>
        </div>
        
        <!-- 促销码 -->
        <div v-if="promoFromUrl" class="mt-4 p-3 rounded-lg bg-amber-500/10 border border-amber-500/30">
          <p class="text-sm text-amber-500">
            已应用促销码：<span class="font-semibold">{{ promoFromUrl }}</span>
          </p>
        </div>
      </div>
      
      <!-- 订单确认 -->
      <div 
        v-if="keyInfo && selectedOption"
        class="rounded-2xl border p-6 lg:p-8 mb-8 transition-all duration-700 delay-300"
        :class="[
          loaded ? 'opacity-100 translate-y-0' : 'opacity-0 translate-y-8',
          themeStore.isDark ? 'border-dark-border bg-dark-card/50' : 'border-light-border bg-white'
        ]"
      >
        <h2 class="text-xl font-bold mb-4" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">
          3. 确认订单
        </h2>
        
        <div class="space-y-3 mb-6">
          <div class="flex justify-between text-sm">
            <span :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">授权码</span>
            <span class="font-mono" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">
              {{ licenseKey.substring(0, 16) }}...
            </span>
          </div>
          <div class="flex justify-between text-sm">
            <span :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">当前等级</span>
            <span :class="themeStore.isDark ? 'text-white' : 'text-light-title'">{{ keyInfo.tierName }}</span>
          </div>
          <div class="flex justify-between text-sm">
            <span :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">续费时长</span>
            <span :class="themeStore.isDark ? 'text-white' : 'text-light-title'">{{ selectedOption.duration }}年</span>
          </div>
          <div class="border-t pt-3" :class="themeStore.isDark ? 'border-dark-border' : 'border-light-border'">
            <div class="flex justify-between">
              <span class="font-semibold" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">应付金额</span>
              <span class="text-2xl font-bold text-cyber-green">¥{{ selectedOption.price }}</span>
            </div>
          </div>
        </div>
        
        <button
          @click="handleRenew"
          class="w-full py-4 rounded-xl bg-cyber-green text-white font-semibold text-lg transition-all hover:shadow-brand-green hover:scale-[1.01]"
        >
          立即续费
        </button>
        
        <p class="mt-4 text-center text-xs" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
          支付完成后，请在订单备注中填写您的授权码，我们将在 24 小时内为您延长有效期
        </p>
      </div>
      
      <!-- 说明 -->
      <div 
        class="text-center transition-all duration-700 delay-400"
        :class="loaded ? 'opacity-100 translate-y-0' : 'opacity-0 translate-y-8'"
      >
        <p class="text-sm" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
          续费遇到问题？
          <RouterLink to="/" class="text-cyber-green hover:underline ml-1">联系客服</RouterLink>
        </p>
        <p class="text-sm mt-2" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
          还没有授权码？
          <RouterLink to="/purchase" class="text-cyber-green hover:underline ml-1">立即购买</RouterLink>
        </p>
      </div>
    </div>
  </div>
</template>
