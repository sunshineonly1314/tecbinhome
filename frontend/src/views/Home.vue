<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useThemeStore } from '@/stores/theme'
import { siteConfig } from '@/config/site'
import BentoCard from '@/components/BentoCard.vue'
import Terminal from '@/components/Terminal.vue'

const themeStore = useThemeStore()
const loaded = ref(false)

onMounted(() => {
  setTimeout(() => {
    loaded.value = true
  }, 100)
})

// 信任数据
const trustStats = ref([
  { value: '10,000+', label: '用户信赖' },
  { value: '4.9', label: '用户评分' },
  { value: '99.9%', label: '服务稳定' },
  { value: '7×24', label: '持续更新' },
])
</script>

<template>
  <div
    class="min-h-screen transition-colors duration-300"
    :class="themeStore.isDark ? 'bg-cyber-gradient bg-grid' : 'bg-light-bg'"
  >
    <!-- 背景效果 - 更柔和 -->
    <div class="fixed inset-0 pointer-events-none overflow-hidden">
      <div class="absolute top-0 left-1/4 w-[800px] h-[800px] bg-cyber-green/3 rounded-full blur-3xl" />
      <div class="absolute bottom-0 right-1/4 w-[600px] h-[600px] bg-cyber-blue/3 rounded-full blur-3xl" />
    </div>
    
    <!-- Hero Section -->
    <section class="relative py-12 lg:py-16 overflow-hidden">
      <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <!-- 主内容区：左右两栏 -->
        <div class="grid lg:grid-cols-2 gap-10 items-center">
          <!-- 左侧：价值主张 -->
          <div 
            class="space-y-6 transition-all duration-700"
            :class="loaded ? 'opacity-100 translate-y-0' : 'opacity-0 translate-y-8'"
          >
            <!-- 信任徽章 -->
            <div class="flex flex-wrap items-center gap-3">
              <span class="inline-flex items-center gap-2 px-4 py-2 rounded-full bg-cyber-green/10 border border-cyber-green/20 text-cyber-green text-sm font-semibold">
                <svg class="w-4 h-4" fill="currentColor" viewBox="0 0 20 20">
                  <path fill-rule="evenodd" d="M10 18a8 8 0 100-16 8 8 0 000 16zm3.707-9.293a1 1 0 00-1.414-1.414L9 10.586 7.707 9.293a1 1 0 00-1.414 1.414l2 2a1 1 0 001.414 0l4-4z" clip-rule="evenodd" />
                </svg>
                10,000+ 用户信赖
              </span>
              <span class="inline-flex items-center gap-2 px-4 py-2 rounded-full bg-cyber-blue/10 border border-cyber-blue/20 text-cyber-blue text-sm font-semibold">
                <svg class="w-4 h-4" fill="currentColor" viewBox="0 0 20 20">
                  <path fill-rule="evenodd" d="M2.166 4.999A11.954 11.954 0 0010 1.944 11.954 11.954 0 0017.834 5c.11.65.166 1.32.166 2.001 0 5.225-3.34 9.67-8 11.317C5.34 16.67 2 12.225 2 7c0-.682.057-1.35.166-2.001zm11.541 3.708a1 1 0 00-1.414-1.414L9 10.586 7.707 9.293a1 1 0 00-1.414 1.414l2 2a1 1 0 001.414 0l4-4z" clip-rule="evenodd" />
                </svg>
                数据本地存储
              </span>
            </div>
            
            <!-- 主标题 -->
            <div class="space-y-4">
              <h1 class="text-4xl lg:text-6xl font-bold leading-tight">
                <span :class="themeStore.isDark ? 'text-white' : 'text-light-title'">让 AI 真正</span>
                <span class="text-cyber-green">融入</span>
                <br class="hidden sm:block" />
                <span :class="themeStore.isDark ? 'text-white' : 'text-light-title'">你的工作</span>
              </h1>
              <p class="text-xl flex items-center gap-2" :class="themeStore.isDark ? 'text-slate-300' : 'text-slate-600'">
                <span>期待</span>
                <span class="relative inline-block">
                  <span class="text-gradient-cyber font-semibold animate-pulse">AGI</span>
                  <span class="absolute -inset-1 bg-gradient-to-r from-cyber-green/20 via-cyber-blue/20 to-cyber-purple/20 blur-sm rounded -z-10"></span>
                </span>
                <span>，行动在当下</span>
              </p>
            </div>
            
            <!-- 副标题 -->
            <p class="text-lg max-w-lg" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
              {{ siteConfig.brand.tagline }}
            </p>
            
            <!-- 按钮组 -->
            <div class="flex flex-wrap items-center gap-3">
              <a
                href="https://my.feishu.cn/wiki/EFW5waPFviXae3kSpkgcu2zRnxf"
                target="_blank"
                rel="noopener noreferrer"
                class="group flex items-center gap-2 px-7 py-3.5 rounded-xl bg-cyber-green text-white font-semibold text-lg transition-all hover:shadow-brand-green hover:scale-[1.02]"
              >
                <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4 16v1a3 3 0 003 3h10a3 3 0 003-3v-1m-4-4l-4 4m0 0l-4-4m4 4V4" />
                </svg>
                <span>飞书查看并下载</span>
              </a>
              <RouterLink 
                to="/tutorial" 
                class="flex items-center gap-2 px-6 py-3.5 rounded-xl border-2 border-cyber-green/40 text-cyber-green font-semibold transition-all hover:bg-cyber-green/10 hover:border-cyber-green"
              >
                <span>查看教程</span>
                <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 5l7 7-7 7" />
                </svg>
              </RouterLink>
              <!-- 致敬原版 -->
              <a 
                href="https://github.com/openclaw/openclaw" 
                target="_blank"
                class="flex items-center gap-2 px-6 py-3.5 rounded-xl border-2 font-semibold transition-all"
                :class="themeStore.isDark ? 'text-slate-300 border-slate-600 hover:text-cyber-green hover:border-cyber-green/50 hover:bg-cyber-green/5' : 'text-slate-600 border-slate-300 hover:text-cyber-green hover:border-cyber-green/50 hover:bg-cyber-green/5'"
              >
                <svg class="w-5 h-5" fill="currentColor" viewBox="0 0 24 24">
                  <path d="M12 0c-6.626 0-12 5.373-12 12 0 5.302 3.438 9.8 8.207 11.387.599.111.793-.261.793-.577v-2.234c-3.338.726-4.033-1.416-4.033-1.416-.546-1.387-1.333-1.756-1.333-1.756-1.089-.745.083-.729.083-.729 1.205.084 1.839 1.237 1.839 1.237 1.07 1.834 2.807 1.304 3.492.997.107-.775.418-1.305.762-1.604-2.665-.305-5.467-1.334-5.467-5.931 0-1.311.469-2.381 1.236-3.221-.124-.303-.535-1.524.117-3.176 0 0 1.008-.322 3.301 1.23.957-.266 1.983-.399 3.003-.404 1.02.005 2.047.138 3.006.404 2.291-1.552 3.297-1.23 3.297-1.23.653 1.653.242 2.874.118 3.176.77.84 1.235 1.911 1.235 3.221 0 4.609-2.807 5.624-5.479 5.921.43.372.823 1.102.823 2.222v3.293c0 .319.192.694.801.576 4.765-1.589 8.199-6.086 8.199-11.386 0-6.627-5.373-12-12-12z"/>
                </svg>
                <span>致敬 Clawdbot</span>
              </a>
            </div>
          </div>
          
          <!-- 右侧：终端展示 -->
          <div 
            class="transition-all duration-700 delay-200"
            :class="loaded ? 'opacity-100 translate-y-0' : 'opacity-0 translate-y-8'"
          >
            <Terminal />
          </div>
        </div>
        
        <!-- 底部信息栏：全宽 -->
        <div 
          class="mt-10 p-6 rounded-2xl border transition-all duration-700 delay-300"
          :class="[
            loaded ? 'opacity-100 translate-y-0' : 'opacity-0 translate-y-8',
            themeStore.isDark ? 'border-slate-700 bg-slate-800/30' : 'border-slate-200 bg-white/50'
          ]"
        >
          <div class="flex flex-wrap items-center justify-between gap-6">
            <!-- 左：购买入口 + 社区服务 双卡片联动 -->
            <div class="flex flex-col sm:flex-row items-start sm:items-center gap-4 lg:gap-6">
              <!-- 卡片1：闲鱼购买（行动入口） -->
              <a 
                :href="siteConfig.purchase.xianyu" 
                target="_blank"
                rel="noopener noreferrer"
                class="group flex items-center gap-3 cursor-pointer"
              >
                <!-- 橙黄色闪动外框 - 闲鱼品牌色 -->
                <div class="relative flex-shrink-0">
                  <div class="absolute -inset-1.5 rounded-2xl bg-gradient-to-r from-orange-400 via-yellow-400 to-orange-400 animate-pulse opacity-80"></div>
                  <div class="absolute -inset-1.5 rounded-2xl bg-gradient-to-r from-yellow-400 via-orange-300 to-yellow-400 animate-glow-border-orange"></div>
                  <div class="relative w-24 h-24 sm:w-28 sm:h-28 lg:w-32 lg:h-32 rounded-xl overflow-hidden border-3 border-orange-400 bg-gradient-to-br from-orange-50 to-yellow-50 p-2 sm:p-3 shadow-lg shadow-orange-400/30 transition-transform group-hover:scale-105">
                    <!-- 闲鱼 Logo + 鱼图标 -->
                    <div class="w-full h-full flex flex-col items-center justify-center gap-1.5">
                      <div class="w-10 h-10 sm:w-12 sm:h-12 lg:w-14 lg:h-14 rounded-full bg-gradient-to-br from-orange-400 to-yellow-500 flex items-center justify-center shadow-md">
                        <!-- 鱼形图标 - 更符合闲鱼品牌 -->
                        <svg class="w-6 h-6 sm:w-7 sm:h-7 lg:w-8 lg:h-8 text-white" viewBox="0 0 24 24" fill="currentColor">
                          <path d="M12 20c-4.41 0-8-3.59-8-8s3.59-8 8-8 8 3.59 8 8-3.59 8-8 8zm0-14c-3.31 0-6 2.69-6 6s2.69 6 6 6 6-2.69 6-6-2.69-6-6-6zm-3 7.5c-.83 0-1.5-.67-1.5-1.5s.67-1.5 1.5-1.5 1.5.67 1.5 1.5-.67 1.5-1.5 1.5zm6-3c-.55 0-1-.45-1-1s.45-1 1-1 1 .45 1 1-.45 1-1 1z"/>
                        </svg>
                      </div>
                      <span class="text-xs sm:text-sm font-bold text-orange-600">点击购买</span>
                    </div>
                  </div>
                </div>
                <div class="flex flex-col gap-1 min-w-0">
                  <p class="font-bold text-sm sm:text-base lg:text-lg bg-gradient-to-r from-orange-500 to-yellow-500 bg-clip-text text-transparent group-hover:from-orange-600 group-hover:to-yellow-600 transition-all">闲鱼购买入口</p>
                  <p class="text-xs font-medium" :class="themeStore.isDark ? 'text-slate-300' : 'text-slate-600'">
                    🛒 官方渠道 · 安全交易
                  </p>
                  <p class="hidden sm:block text-xs" :class="themeStore.isDark ? 'text-amber-400/80' : 'text-amber-600'">
                    购买后扫右侧码入群领取
                  </p>
                </div>
              </a>
              
              <!-- 连接指示 -->
              <div class="hidden sm:flex flex-col items-center gap-1 px-2">
                <svg class="w-5 h-5 lg:w-6 lg:h-6 text-cyber-green animate-bounce-x" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M17 8l4 4m0 0l-4 4m4-4H3" />
                </svg>
                <span class="text-xs font-medium whitespace-nowrap" :class="themeStore.isDark ? 'text-slate-500' : 'text-slate-400'">购买后入群</span>
              </div>
              
              <!-- 移动端连接提示 -->
              <div class="flex sm:hidden items-center gap-2 -mt-2 ml-2">
                <svg class="w-4 h-4 text-cyber-green" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 14l-7 7m0 0l-7-7m7 7V3" />
                </svg>
                <span class="text-xs font-medium" :class="themeStore.isDark ? 'text-cyber-green/80' : 'text-cyber-green'">先购买，再扫码入群领取</span>
              </div>
              
              <!-- 卡片2：微信群（服务承诺） -->
              <div class="flex items-center gap-3">
                <!-- 金黄色闪动外框 -->
                <div class="relative flex-shrink-0">
                  <div class="absolute -inset-1.5 rounded-2xl bg-gradient-to-r from-amber-400 via-yellow-300 to-amber-400 animate-pulse opacity-80"></div>
                  <div class="absolute -inset-1.5 rounded-2xl bg-gradient-to-r from-yellow-400 via-amber-300 to-yellow-400 animate-glow-border"></div>
                  <div class="relative w-24 h-24 sm:w-28 sm:h-28 lg:w-32 lg:h-32 rounded-xl overflow-hidden border-3 border-amber-400 bg-white p-1.5 shadow-lg shadow-amber-400/30">
                    <img :src="siteConfig.social.wechatGroupQR" alt="微信群二维码" class="w-full h-full object-contain" />
                  </div>
                </div>
                <div class="flex flex-col gap-1 min-w-0">
                  <p class="font-bold text-sm sm:text-base lg:text-lg bg-gradient-to-r from-amber-500 to-yellow-500 bg-clip-text text-transparent">扫码加入用户群</p>
                  <p class="text-xs font-medium" :class="themeStore.isDark ? 'text-slate-300' : 'text-slate-600'">
                    💬 售后答疑 · 功能反馈
                  </p>
                  <p class="text-xs" :class="themeStore.isDark ? 'text-slate-400' : 'text-slate-500'">
                    入群即可获得专属支持
                  </p>
                </div>
              </div>
            </div>
            
            <!-- 右：媒体矩阵 -->
            <div class="flex items-center gap-4">
              <span class="hidden md:block text-sm font-medium" :class="themeStore.isDark ? 'text-slate-400' : 'text-slate-500'">关注我们</span>
              <div class="flex gap-2">
                <!-- 抖音 -->
                <a :href="siteConfig.social.douyin" target="_blank" rel="noopener noreferrer"
                   class="w-10 h-10 rounded-xl flex items-center justify-center transition-all hover:scale-110"
                   :class="themeStore.isDark ? 'bg-slate-700 hover:bg-slate-600' : 'bg-slate-100 hover:bg-slate-200'">
                  <div class="w-6 h-6 rounded-lg bg-gradient-to-br from-pink-500 to-rose-500 flex items-center justify-center">
                    <svg class="w-3.5 h-3.5 text-white" viewBox="0 0 24 24" fill="currentColor">
                      <path d="M12.525.02c1.31-.02 2.61-.01 3.91-.02.08 1.53.63 3.09 1.75 4.17 1.12 1.11 2.7 1.62 4.24 1.79v4.03c-1.44-.05-2.89-.35-4.2-.97-.57-.26-1.1-.59-1.62-.93-.01 2.92.01 5.84-.02 8.75-.08 1.4-.54 2.79-1.35 3.94-1.31 1.92-3.58 3.17-5.91 3.21-1.43.08-2.86-.31-4.08-1.03-2.02-1.19-3.44-3.37-3.65-5.71-.02-.5-.03-1-.01-1.49.18-1.9 1.12-3.72 2.58-4.96 1.66-1.44 3.98-2.13 6.15-1.72.02 1.48-.04 2.96-.04 4.44-.99-.32-2.15-.23-3.02.37-.63.41-1.11 1.04-1.36 1.75-.21.51-.15 1.07-.14 1.61.24 1.64 1.82 3.02 3.5 2.87 1.12-.01 2.19-.66 2.77-1.61.19-.33.4-.67.41-1.06.1-1.79.06-3.57.07-5.36.01-4.03-.01-8.05.02-12.07z"/>
                    </svg>
                  </div>
                </a>
                <!-- Bilibili -->
                <a :href="siteConfig.social.bilibili" target="_blank" rel="noopener noreferrer"
                   class="w-10 h-10 rounded-xl flex items-center justify-center transition-all hover:scale-110"
                   :class="themeStore.isDark ? 'bg-slate-700 hover:bg-slate-600' : 'bg-slate-100 hover:bg-slate-200'">
                  <div class="w-6 h-6 rounded-lg bg-gradient-to-br from-pink-400 to-blue-400 flex items-center justify-center">
                    <svg class="w-3.5 h-3.5 text-white" viewBox="0 0 24 24" fill="currentColor">
                      <path d="M17.813 4.653h.854c1.51.054 2.769.578 3.773 1.574 1.004.995 1.524 2.249 1.56 3.76v7.36c-.036 1.51-.556 2.769-1.56 3.773s-2.262 1.524-3.773 1.56H5.333c-1.51-.036-2.769-.556-3.773-1.56S.036 18.858 0 17.347v-7.36c.036-1.511.556-2.765 1.56-3.76 1.004-.996 2.262-1.52 3.773-1.574h.774l-1.174-1.12a1.234 1.234 0 0 1-.373-.906c0-.356.124-.659.373-.907l.027-.027c.267-.249.573-.373.92-.373.347 0 .653.124.92.373L9.653 4.44c.071.071.134.142.187.213h4.267a.836.836 0 0 1 .16-.213l2.853-2.747c.267-.249.573-.373.92-.373.347 0 .662.151.929.4.267.249.391.551.391.907 0 .355-.124.657-.373.906zM5.333 7.24c-.746.018-1.373.276-1.88.773-.506.498-.769 1.13-.786 1.894v7.52c.017.764.28 1.395.786 1.893.507.498 1.134.756 1.88.773h13.334c.746-.017 1.373-.275 1.88-.773.506-.498.769-1.129.786-1.893v-7.52c-.017-.765-.28-1.396-.786-1.894-.507-.497-1.134-.755-1.88-.773zM8 11.107c.373 0 .684.124.933.373.25.249.383.569.4.96v1.173c-.017.391-.15.711-.4.96-.249.25-.56.374-.933.374s-.684-.125-.933-.374c-.25-.249-.383-.569-.4-.96V12.44c0-.373.129-.689.386-.947.258-.257.574-.386.947-.386zm8 0c.373 0 .684.124.933.373.25.249.383.569.4.96v1.173c-.017.391-.15.711-.4.96-.249.25-.56.374-.933.374s-.684-.125-.933-.374c-.25-.249-.383-.569-.4-.96V12.44c.017-.391.15-.711.4-.96.249-.249.56-.373.933-.373z"/>
                    </svg>
                  </div>
                </a>
                <!-- 小红书 -->
                <a :href="siteConfig.social.xiaohongshu" target="_blank" rel="noopener noreferrer"
                   class="w-10 h-10 rounded-xl flex items-center justify-center transition-all hover:scale-110"
                   :class="themeStore.isDark ? 'bg-slate-700 hover:bg-slate-600' : 'bg-slate-100 hover:bg-slate-200'">
                  <div class="w-6 h-6 rounded-lg bg-gradient-to-br from-red-500 to-rose-600 flex items-center justify-center">
                    <svg class="w-3.5 h-3.5 text-white" viewBox="0 0 24 24" fill="currentColor">
                      <path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/>
                    </svg>
                  </div>
                </a>
                <!-- 视频号 -->
                <div class="relative group">
                  <div class="w-10 h-10 rounded-xl flex items-center justify-center transition-all hover:scale-110 cursor-pointer"
                       :class="themeStore.isDark ? 'bg-slate-700 hover:bg-slate-600' : 'bg-slate-100 hover:bg-slate-200'">
                    <div class="w-6 h-6 rounded-lg bg-gradient-to-br from-orange-500 to-amber-500 flex items-center justify-center">
                      <svg class="w-3.5 h-3.5 text-white" viewBox="0 0 24 24" fill="currentColor">
                        <path d="M19.615 3.184c-3.604-.246-11.631-.245-15.23 0-3.897.266-4.356 2.62-4.385 8.816.029 6.185.484 8.549 4.385 8.816 3.6.245 11.626.246 15.23 0 3.897-.266 4.356-2.62 4.385-8.816-.029-6.185-.484-8.549-4.385-8.816zm-10.615 12.816v-8l8 3.993-8 4.007z"/>
                      </svg>
                    </div>
                  </div>
                  <!-- 悬停显示二维码 -->
                  <div class="absolute bottom-full right-0 mb-2 w-40 rounded-xl overflow-hidden opacity-0 group-hover:opacity-100 transition-opacity shadow-xl border z-50" :class="themeStore.isDark ? 'border-dark-border bg-dark-card' : 'border-light-border bg-light-card'">
                    <img :src="siteConfig.social.wechatVideoQR" alt="视频号二维码" class="w-full h-auto object-contain" />
                  </div>
                </div>
                <!-- GitHub -->
                <a href="https://github.com/moltbot/moltbot" target="_blank" rel="noopener noreferrer"
                   class="w-10 h-10 rounded-xl flex items-center justify-center transition-all hover:scale-110"
                   :class="themeStore.isDark ? 'bg-slate-700 hover:bg-slate-600' : 'bg-slate-100 hover:bg-slate-200'">
                  <svg class="w-5 h-5" :class="themeStore.isDark ? 'text-white' : 'text-slate-700'" fill="currentColor" viewBox="0 0 24 24">
                    <path d="M12 0c-6.626 0-12 5.373-12 12 0 5.302 3.438 9.8 8.207 11.387.599.111.793-.261.793-.577v-2.234c-3.338.726-4.033-1.416-4.033-1.416-.546-1.387-1.333-1.756-1.333-1.756-1.089-.745.083-.729.083-.729 1.205.084 1.839 1.237 1.839 1.237 1.07 1.834 2.807 1.304 3.492.997.107-.775.418-1.305.762-1.604-2.665-.305-5.467-1.334-5.467-5.931 0-1.311.469-2.381 1.236-3.221-.124-.303-.535-1.524.117-3.176 0 0 1.008-.322 3.301 1.23.957-.266 1.983-.399 3.003-.404 1.02.005 2.047.138 3.006.404 2.291-1.552 3.297-1.23 3.297-1.23.653 1.653.242 2.874.118 3.176.77.84 1.235 1.911 1.235 3.221 0 4.609-2.807 5.624-5.479 5.921.43.372.823 1.102.823 2.222v3.293c0 .319.192.694.801.576 4.765-1.589 8.199-6.086 8.199-11.386 0-6.627-5.373-12-12-12z"/>
                  </svg>
                </a>
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>
    
    <!-- 信任数据统计 -->
    <section class="py-12 border-y" :class="themeStore.isDark ? 'border-dark-border bg-dark-card/50' : 'border-light-border bg-white/50'">
      <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <div class="grid grid-cols-2 md:grid-cols-4 gap-8">
          <div
            v-for="stat in trustStats"
            :key="stat.label"
            class="text-center"
          >
            <div class="text-3xl lg:text-4xl font-bold text-cyber-green mb-2">{{ stat.value }}</div>
            <div class="text-base font-medium" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">{{ stat.label }}</div>
          </div>
        </div>
      </div>
    </section>
    
    <!-- 产品展示 (Bento Grid) -->
    <section class="py-20">
      <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <!-- 标题 -->
        <div class="text-center mb-12">
          <div class="inline-flex items-center gap-2 px-4 py-2 rounded-full border border-cyber-green/20 bg-cyber-green/10 text-base font-semibold text-cyber-green mb-6">
            <svg class="w-4 h-4" fill="currentColor" viewBox="0 0 20 20">
              <path fill-rule="evenodd" d="M11.3 1.046A1 1 0 0112 2v5h4a1 1 0 01.82 1.573l-7 10A1 1 0 018 18v-5H4a1 1 0 01-.82-1.573l7-10a1 1 0 011.12-.38z" clip-rule="evenodd" />
            </svg>
            为中国用户深度优化
          </div>
          <h2 class="text-3xl lg:text-4xl font-bold mb-4 tracking-tight">
            <span class="relative inline-block">
              <span class="text-gradient-cyber">ClawdbotCN</span>
              <span class="absolute -inset-1 bg-gradient-to-r from-cyber-green/10 via-cyber-blue/10 to-cyber-purple/10 blur-lg rounded -z-10 animate-pulse"></span>
            </span>
            <span :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'"> —— 懂中文，更懂中国企业与开发者</span>
          </h2>
          <p class="text-lg font-medium" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
            专为国内用户打造的 AI 助手，开箱即用
          </p>
        </div>
        
        <!-- Bento Grid -->
        <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
          <BentoCard
            v-for="(feature, index) in siteConfig.features"
            :key="feature.title"
            :icon="feature.icon"
            :title="feature.title"
            :description="feature.description"
            class="transition-all duration-500"
            :style="{ transitionDelay: `${index * 100}ms` }"
          />
        </div>
      </div>
    </section>
    
    <!-- 双轨赋能 -->
    <section class="py-20">
      <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <div class="grid md:grid-cols-2 gap-8">
          <!-- 面向个人 -->
          <div class="cyber-card group">
            <div class="flex items-start gap-4 mb-6">
              <div class="w-12 h-12 rounded-xl bg-cyber-green/10 border border-cyber-green/30 flex items-center justify-center">
                <svg class="w-6 h-6 text-cyber-green" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z" />
                </svg>
              </div>
              <div>
                <div class="flex items-center gap-2">
                  <h3 class="text-xl font-bold" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">面向个人</h3>
                  <span class="level-badge text-sm">推荐</span>
                </div>
                <p class="text-base font-medium mt-1" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">拒绝焦虑，享受便利</p>
              </div>
            </div>
            <ul class="space-y-4 text-[15px]">
              <li class="flex items-center gap-3 font-medium" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
                <span class="w-6 h-6 rounded-full bg-cyber-green/20 flex items-center justify-center text-cyber-green text-sm">✓</span>
                个人效率提升 10 倍
              </li>
              <li class="flex items-center gap-3 font-medium" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
                <span class="w-6 h-6 rounded-full bg-cyber-green/20 flex items-center justify-center text-cyber-green text-sm">✓</span>
                中文语境无障碍
              </li>
              <li class="flex items-center gap-3 font-medium" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
                <span class="w-6 h-6 rounded-full bg-cyber-green/20 flex items-center justify-center text-cyber-green text-sm">✓</span>
                持续学习，紧跟 AI 前沿
              </li>
            </ul>
          </div>
          
          <!-- 面向企业 -->
          <div class="cyber-card group">
            <div class="flex items-start gap-4 mb-6">
              <div class="w-12 h-12 rounded-xl bg-cyber-blue/10 border border-cyber-blue/30 flex items-center justify-center">
                <svg class="w-6 h-6 text-cyber-blue" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 21V5a2 2 0 00-2-2H7a2 2 0 00-2 2v16m14 0h2m-2 0h-5m-9 0H3m2 0h5M9 7h1m-1 4h1m4-4h1m-1 4h1m-5 10v-5a1 1 0 011-1h2a1 1 0 011 1v5m-4 0h4" />
                </svg>
              </div>
              <div>
                <div class="flex items-center gap-2">
                  <h3 class="text-xl font-bold" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">面向企业</h3>
                  <span class="inline-flex items-center px-2.5 py-1 text-sm font-semibold bg-cyber-blue/15 text-cyber-blue border border-cyber-blue/40 rounded-full">专业版</span>
                </div>
                <p class="text-base font-medium mt-1" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">降本增效，私有部署</p>
              </div>
            </div>
            <ul class="space-y-4 text-[15px]">
              <li class="flex items-center gap-3 font-medium" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
                <span class="w-6 h-6 rounded-full bg-cyber-blue/20 flex items-center justify-center text-cyber-blue text-sm">✓</span>
                数据安全，私有化部署
              </li>
              <li class="flex items-center gap-3 font-medium" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
                <span class="w-6 h-6 rounded-full bg-cyber-blue/20 flex items-center justify-center text-cyber-blue text-sm">✓</span>
                对接飞书、钉钉
              </li>
              <li class="flex items-center gap-3 font-medium" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
                <span class="w-6 h-6 rounded-full bg-cyber-blue/20 flex items-center justify-center text-cyber-blue text-sm">✓</span>
                定制化服务支持
              </li>
            </ul>
          </div>
        </div>
        
        <!-- 私域引导 - 已移至顶部版本信息旁边 -->
      </div>
    </section>
    
  </div>
</template>

<style scoped>
/* 金黄色闪动边框动画 */
@keyframes glow-border {
  0%, 100% {
    opacity: 0.6;
    transform: scale(1);
  }
  50% {
    opacity: 1;
    transform: scale(1.02);
  }
}

.animate-glow-border {
  animation: glow-border 1.5s ease-in-out infinite;
}

/* 橙色闪动边框动画 - 闲鱼风格 */
.animate-glow-border-orange {
  animation: glow-border 1.5s ease-in-out infinite;
  animation-delay: 0.75s;
}

/* 横向弹跳箭头动画 */
@keyframes bounce-x {
  0%, 100% {
    transform: translateX(0);
  }
  50% {
    transform: translateX(4px);
  }
}

.animate-bounce-x {
  animation: bounce-x 1s ease-in-out infinite;
}

/* 边框宽度3px */
.border-3 {
  border-width: 3px;
}
</style>
