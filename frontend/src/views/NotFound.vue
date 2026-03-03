<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useThemeStore } from '@/stores/theme'

const router = useRouter()
const themeStore = useThemeStore()
const glitchText = ref('404')

// 故障效果
onMounted(() => {
  const chars = '!@#$%^&*()_+-=[]{}|;:,.<>?/~`'
  let interval: ReturnType<typeof setInterval>
  
  const glitch = () => {
    const randomChar = chars[Math.floor(Math.random() * chars.length)]
    const pos = Math.floor(Math.random() * 3)
    const text = '404'.split('')
    text[pos] = randomChar
    glitchText.value = text.join('')
    
    setTimeout(() => {
      glitchText.value = '404'
    }, 50)
  }
  
  interval = setInterval(glitch, 2000)
  
  return () => clearInterval(interval)
})

function goHome() {
  router.push('/')
}
</script>

<template>
  <div
    class="min-h-screen flex items-center justify-center transition-colors duration-300"
    :class="themeStore.isDark ? 'bg-cyber-gradient bg-grid' : 'bg-light-bg'"
  >
    <!-- 背景效果 -->
    <div class="fixed inset-0 pointer-events-none overflow-hidden">
      <div class="absolute top-1/3 left-1/4 w-[600px] h-[600px] bg-cyber-red/5 rounded-full blur-3xl animate-pulse" />
      <div class="absolute bottom-1/3 right-1/4 w-[400px] h-[400px] bg-cyber-purple/5 rounded-full blur-3xl" />
    </div>
    
    <div class="relative text-center px-4">
      <!-- 断开连接提示 -->
      <div class="flex items-center justify-center gap-2 text-xs font-mono text-cyber-red mb-8">
        <span class="w-2 h-2 rounded-full bg-cyber-red animate-pulse" />
        连接断开
      </div>
      
      <!-- 404 大字 -->
      <h1 class="text-[150px] lg:text-[200px] font-bold leading-none mb-4 font-mono" style="text-shadow: 0 0 50px rgba(255, 0, 85, 0.5), 0 0 100px rgba(255, 0, 85, 0.3);">
        <span class="text-cyber-red">{{ glitchText }}</span>
      </h1>
      
      <!-- 标题 -->
      <h2 class="text-3xl lg:text-4xl font-bold text-white mb-4 font-mono">
        信号丢失
      </h2>
      
      <!-- 描述 -->
      <p class="text-dark-subtitle font-mono mb-2">
        您输入的地址指向了空白区域
      </p>
      <p class="text-dark-subtitle/50 font-mono text-sm mb-12">
        /// 您已漂入虚空，连接已中断
      </p>
      
      <!-- 返回按钮 -->
      <button
        @click="goHome"
        class="inline-flex items-center gap-3 px-8 py-4 rounded-lg border border-cyber-green/30 text-cyber-green font-mono text-sm uppercase tracking-wider transition-all hover:bg-cyber-green/10 hover:border-cyber-green hover:shadow-neon-green"
      >
        <span>&gt;</span>
        <span>返回首页()</span>
      </button>
      
      <!-- 错误日志 -->
      <div class="mt-16 max-w-md mx-auto text-left p-4 rounded-lg border border-dark-border bg-dark-card/50">
        <div class="text-xs font-mono text-dark-subtitle space-y-1">
          <p><span class="text-cyber-red">[错误]</span> 页面未找到</p>
          <p><span class="text-cyber-yellow">[警告]</span> 正在尝试重新连接...</p>
          <p><span class="text-cyber-red">[错误]</span> 连接失败</p>
          <p><span class="text-dark-subtitle">[信息]</span> 正在跳转至安全区域<span class="animate-blink">_</span></p>
        </div>
      </div>
    </div>
  </div>
</template>
