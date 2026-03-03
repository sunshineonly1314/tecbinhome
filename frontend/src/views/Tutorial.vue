<script setup lang="ts">
import { ref, onMounted, onUnmounted } from 'vue'
import { useThemeStore } from '@/stores/theme'
import { siteConfig } from '@/config/site'

const themeStore = useThemeStore()

// 步骤定义
const steps = [
  { id: 'download', num: '01', title: '下载安装包', time: '约1分钟' },
  { id: 'start', num: '02', title: '解压并启动', time: '约1分钟' },
  { id: 'config', num: '03', title: '配置 AI 模型与通讯渠道', time: '约2-3分钟' },
  { id: 'verify', num: '04', title: '购买秘钥 & 激活验证', time: '约30秒' },
  { id: 'complete', num: '05', title: '安装完成', time: '-' },
]

// 当前激活的步骤（基于滚动位置）
const activeStep = ref('download')

// AI 模型配置
const aiModels = [
  { id: 'qwen', name: '通义千问', model: 'qwen-max', url: 'https://dashscope.console.aliyun.com/' },
  { id: 'deepseek', name: 'DeepSeek', model: 'deepseek-chat', url: 'https://www.deepseek.com/' },
  { id: 'glm', name: '智谱 GLM', model: 'GLM-4.7', url: 'https://bigmodel.cn/special_area' },
  { id: 'doubao', name: '字节豆包', model: '需创建接入点', url: 'https://console.volcengine.com/ark' },
  { id: 'siliconflow', name: '硅基流动', model: 'Qwen/Qwen2.5-72B-Instruct', url: 'https://cloud.siliconflow.cn/i/uXXX7IEi' },
]
const selectedModel = ref('qwen')

// 通讯渠道 Tab
const imTabs = [
  { id: 'feishu', name: '飞书配置' },
  { id: 'dingtalk', name: '钉钉配置' },
]
const activeImTab = ref('feishu')

// 验证秘钥
const verifyKey = ref('')
const verifyStatus = ref<'idle' | 'loading' | 'success' | 'error'>('idle')
const verifyMessage = ref('')

// 留言反馈
const showFeedbackModal = ref(false)
const feedbackContent = ref('')
const feedbackContact = ref('')
const feedbackStatus = ref<'idle' | 'loading' | 'success' | 'error'>('idle')
const feedbackMessage = ref('')

// 滚动监听
function handleScroll() {
  const scrollY = window.scrollY + 150
  for (let i = steps.length - 1; i >= 0; i--) {
    const el = document.getElementById(steps[i].id)
    if (el && el.offsetTop <= scrollY) {
      activeStep.value = steps[i].id
      break
    }
  }
}

onMounted(() => {
  window.addEventListener('scroll', handleScroll)
  handleScroll()
})

onUnmounted(() => {
  window.removeEventListener('scroll', handleScroll)
})

// 滚动到指定步骤
function scrollToStep(id: string) {
  const el = document.getElementById(id)
  if (el) {
    el.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }
}

// 复制到剪贴板
async function copyToClipboard(text: string) {
  try {
    await navigator.clipboard.writeText(text)
    // 可以添加 toast 提示
  } catch (err) {
    console.error('复制失败:', err)
  }
}

// 验证秘钥
async function handleVerifyKey() {
  if (!verifyKey.value.trim()) {
    verifyStatus.value = 'error'
    verifyMessage.value = '请输入验证秘钥'
    return
  }
  
  verifyStatus.value = 'loading'
  verifyMessage.value = ''
  
  try {
    const response = await fetch('/api/verify-key', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ key: verifyKey.value.trim() }),
    })
    
    const data = await response.json()
    
    if (data.code === 200 && data.data?.valid) {
      verifyStatus.value = 'success'
      verifyMessage.value = data.data?.message || '验证成功！秘钥有效，您可以开始使用 ClawdCN 了'
    } else {
      verifyStatus.value = 'error'
      verifyMessage.value = data.data?.message || data.message || '秘钥无效或已过期，请检查后重试'
    }
  } catch (err) {
    verifyStatus.value = 'error'
    verifyMessage.value = '网络错误，请稍后重试'
  }
}

// 提交留言
async function handleSubmitFeedback() {
  if (!feedbackContent.value.trim()) {
    feedbackStatus.value = 'error'
    feedbackMessage.value = '请输入您的问题或建议'
    return
  }
  
  feedbackStatus.value = 'loading'
  feedbackMessage.value = ''
  
  try {
    const response = await fetch('/api/feedback', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        content: feedbackContent.value.trim(),
        contact: feedbackContact.value.trim(),
        page: 'tutorial',
      }),
    })
    
    const data = await response.json()
    
    if (data.code === 200) {
      feedbackStatus.value = 'success'
      feedbackMessage.value = '感谢您的反馈！我们会尽快处理'
      // 3秒后关闭弹窗
      setTimeout(() => {
        showFeedbackModal.value = false
        feedbackContent.value = ''
        feedbackContact.value = ''
        feedbackStatus.value = 'idle'
        feedbackMessage.value = ''
      }, 2000)
    } else {
      feedbackStatus.value = 'error'
      feedbackMessage.value = data.message || '提交失败，请稍后重试'
    }
  } catch (err) {
    feedbackStatus.value = 'error'
    feedbackMessage.value = '网络错误，请稍后重试'
  }
}

// 打开留言弹窗
function openFeedbackModal() {
  showFeedbackModal.value = true
  feedbackStatus.value = 'idle'
  feedbackMessage.value = ''
}

// 关闭留言弹窗
function closeFeedbackModal() {
  showFeedbackModal.value = false
}

// 获取步骤完成状态（用于进度条显示）
function getStepStatus(stepId: string) {
  const currentIndex = steps.findIndex(s => s.id === activeStep.value)
  const stepIndex = steps.findIndex(s => s.id === stepId)
  if (stepIndex < currentIndex) return 'completed'
  if (stepIndex === currentIndex) return 'active'
  return 'pending'
}
</script>

<template>
  <div
    class="min-h-screen py-8 transition-colors duration-300"
    :class="themeStore.isDark ? 'bg-cyber-gradient bg-grid' : 'bg-light-bg'"
  >
    <!-- 顶部进度条 -->
    <div 
      class="sticky top-16 z-40 py-4 backdrop-blur-xl border-b transition-colors"
      :class="themeStore.isDark ? 'bg-dark-bg/80 border-dark-border' : 'bg-light-bg/80 border-light-border'"
    >
      <div class="max-w-5xl mx-auto px-4">
        <div class="flex items-center justify-between">
          <div class="flex items-center gap-2 sm:gap-4 overflow-x-auto scrollbar-hide">
            <button
              v-for="(step, index) in steps"
              :key="step.id"
              @click="scrollToStep(step.id)"
              class="flex items-center gap-2 px-3 py-2 rounded-lg text-sm font-medium whitespace-nowrap transition-all"
              :class="{
                'bg-cyber-green/20 text-cyber-green': getStepStatus(step.id) === 'active',
                'text-cyber-green/70': getStepStatus(step.id) === 'completed',
                'text-dark-subtitle hover:text-white': getStepStatus(step.id) === 'pending' && themeStore.isDark,
                'text-light-subtitle hover:text-light-title': getStepStatus(step.id) === 'pending' && !themeStore.isDark,
              }"
            >
              <span 
                class="w-6 h-6 rounded-full flex items-center justify-center text-xs font-bold transition-all"
                :class="{
                  'bg-cyber-green text-black': getStepStatus(step.id) === 'active',
                  'bg-cyber-green/30 text-cyber-green': getStepStatus(step.id) === 'completed',
                  'bg-dark-border text-dark-subtitle': getStepStatus(step.id) === 'pending' && themeStore.isDark,
                  'bg-light-border text-light-subtitle': getStepStatus(step.id) === 'pending' && !themeStore.isDark,
                }"
              >
                <svg v-if="getStepStatus(step.id) === 'completed'" class="w-3.5 h-3.5" fill="currentColor" viewBox="0 0 20 20">
                  <path fill-rule="evenodd" d="M16.707 5.293a1 1 0 010 1.414l-8 8a1 1 0 01-1.414 0l-4-4a1 1 0 011.414-1.414L8 12.586l7.293-7.293a1 1 0 011.414 0z" clip-rule="evenodd" />
                </svg>
                <span v-else>{{ index + 1 }}</span>
              </span>
              <span class="hidden sm:inline">{{ step.title }}</span>
            </button>
          </div>
          <span class="text-xs text-dark-subtitle whitespace-nowrap ml-4">约5分钟完成</span>
        </div>
      </div>
    </div>

    <div class="max-w-5xl mx-auto px-4 py-8">
      <!-- Hero 区域 -->
      <div class="text-center mb-12">
        <h1 class="text-3xl lg:text-4xl font-bold mb-4">
          <span :class="themeStore.isDark ? 'text-white' : 'text-light-title'">ClawdCN</span>
          <span class="text-cyber-green"> 安装指南</span>
        </h1>
        <p class="text-lg" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
          Windows 便携版快速安装教程，5 分钟完成配置
        </p>
      </div>

      <!-- 步骤内容 -->
      <div class="space-y-16">
        
        <!-- Step 1: 下载安装包 -->
        <section id="download" class="scroll-mt-32">
          <div class="cyber-card">
            <div class="flex items-center gap-4 mb-6">
              <span class="w-12 h-12 rounded-xl bg-cyber-green/10 border border-cyber-green/30 flex items-center justify-center text-cyber-green font-bold text-lg">
                01
              </span>
              <div>
                <h2 class="text-xl font-bold" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">下载安装包</h2>
                <p class="text-sm text-dark-subtitle">约 1 分钟</p>
              </div>
            </div>
            
            <div class="space-y-6">
              <!-- 文件信息 -->
              <div class="p-4 rounded-xl" :class="themeStore.isDark ? 'bg-dark-bg' : 'bg-slate-50'">
                <h3 class="text-sm font-mono text-cyber-green mb-3">> 安装包信息</h3>
                <div class="grid sm:grid-cols-2 gap-4 text-sm">
                  <div>
                    <span class="text-dark-subtitle">文件名称</span>
                    <p :class="themeStore.isDark ? 'text-white' : 'text-light-title'" class="font-mono">ClawdCN-Windows-Portable.zip</p>
                  </div>
                  <div>
                    <span class="text-dark-subtitle">文件大小</span>
                    <p :class="themeStore.isDark ? 'text-white' : 'text-light-title'">约 100MB（安装后约 500MB）</p>
                  </div>
                </div>
              </div>
              
              <!-- 系统配置要求 -->
              <div class="p-4 rounded-xl" :class="themeStore.isDark ? 'bg-dark-bg' : 'bg-slate-50'">
                <h3 class="text-sm font-mono text-cyber-green mb-3">> 系统配置要求</h3>
                <div class="grid sm:grid-cols-3 gap-4 text-sm">
                  <div>
                    <span class="text-dark-subtitle">操作系统</span>
                    <p :class="themeStore.isDark ? 'text-white' : 'text-light-title'">Windows 10/11 (64位)</p>
                  </div>
                  <div>
                    <span class="text-dark-subtitle">内存</span>
                    <p :class="themeStore.isDark ? 'text-white' : 'text-light-title'">8 GB 以上</p>
                  </div>
                  <div>
                    <span class="text-dark-subtitle">硬盘空间</span>
                    <p :class="themeStore.isDark ? 'text-white' : 'text-light-title'">2 GB 可用空间</p>
                  </div>
                </div>
                <div class="mt-3 pt-3 border-t border-dark-border/30 text-xs text-dark-subtitle space-y-1">
                  <p>• 无需安装其他软件，双击安装即可使用</p>
                  <p>• 使用时需要联网（连接 AI 服务）</p>
                </div>
              </div>
              
              <!-- 内测说明 -->
              <div class="flex items-start gap-3 p-4 rounded-xl bg-cyber-yellow/10 border border-cyber-yellow/30">
                <span class="text-cyber-yellow text-lg">🧪</span>
                <div class="text-sm">
                  <p :class="themeStore.isDark ? 'text-white' : 'text-light-title'" class="font-medium">内测阶段</p>
                  <p class="text-dark-subtitle mt-1">目前只上线了 <span class="text-cyber-green font-semibold">Windows 轻量版</span>，内测中，欢迎体验反馈！</p>
                </div>
              </div>

              <!-- 说明 -->
              <div class="flex items-start gap-3 p-4 rounded-xl bg-cyber-green/5 border border-cyber-green/20">
                <span class="text-cyber-green text-lg">💡</span>
                <div class="text-sm">
                  <p :class="themeStore.isDark ? 'text-white' : 'text-light-title'" class="font-medium">安装包已内置 Node.js 22.0+</p>
                  <p class="text-dark-subtitle mt-1">无需单独安装任何依赖，解压即用</p>
                </div>
              </div>
              
              <!-- 下载按钮 -->
              <div class="pt-2 flex flex-wrap gap-3">
                <a
                  href="https://my.feishu.cn/wiki/EFW5waPFviXae3kSpkgcu2zRnxf"
                  target="_blank"
                  rel="noopener noreferrer"
                  class="inline-flex items-center gap-3 px-6 py-3 rounded-xl bg-cyber-green text-black font-semibold hover:shadow-neon-green transition-all hover:scale-[1.02]"
                >
                  <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4 16v1a3 3 0 003 3h10a3 3 0 003-3v-1m-4-4l-4 4m0 0l-4-4m4 4V4" />
                  </svg>
                  飞书查看并下载
                </a>
              </div>
              <p class="text-xs text-dark-subtitle mt-2">或从抖音/微信群的置顶飞书中获取最新包。账号全网统一：<code class="px-1.5 py-0.5 rounded bg-cyber-green/20 text-cyber-green font-mono">tecbinAI进化论</code></p>
            </div>
          </div>
        </section>

        <!-- Step 2: 解压并启动 -->
        <section id="start" class="scroll-mt-32">
          <div class="cyber-card">
            <div class="flex items-center gap-4 mb-6">
              <span class="w-12 h-12 rounded-xl bg-cyber-green/10 border border-cyber-green/30 flex items-center justify-center text-cyber-green font-bold text-lg">
                02
              </span>
              <div>
                <h2 class="text-xl font-bold" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">解压并启动</h2>
                <p class="text-sm text-dark-subtitle">约 1 分钟</p>
              </div>
            </div>
            
            <div class="space-y-6">
              <!-- 步骤说明 -->
              <div class="space-y-4">
                <div class="flex items-start gap-4">
                  <span class="w-8 h-8 rounded-lg bg-cyber-green/10 flex items-center justify-center text-cyber-green text-sm font-bold shrink-0">1</span>
                  <div>
                    <p :class="themeStore.isDark ? 'text-white' : 'text-light-title'" class="font-medium">解压安装包</p>
                    <p class="text-sm text-dark-subtitle mt-1">右键点击下载的 zip 文件，选择「解压到当前文件夹」</p>
                  </div>
                </div>
                <div class="flex items-start gap-4">
                  <span class="w-8 h-8 rounded-lg bg-cyber-green/10 flex items-center justify-center text-cyber-green text-sm font-bold shrink-0">2</span>
                  <div>
                    <p :class="themeStore.isDark ? 'text-white' : 'text-light-title'" class="font-medium">运行安装脚本</p>
                    <p class="text-sm text-dark-subtitle mt-1">双击运行 <code class="px-2 py-0.5 rounded bg-dark-bg text-cyber-blue font-mono text-xs">setup.bat</code> 文件</p>
                  </div>
                </div>
                <div class="flex items-start gap-4">
                  <span class="w-8 h-8 rounded-lg bg-cyber-green/10 flex items-center justify-center text-cyber-green text-sm font-bold shrink-0">3</span>
                  <div>
                    <p :class="themeStore.isDark ? 'text-white' : 'text-light-title'" class="font-medium">访问配置页面</p>
                    <p class="text-sm text-dark-subtitle mt-1">浏览器将自动打开，或手动访问：</p>
                    <div class="flex items-center gap-2 mt-2">
                      <code class="px-3 py-1.5 rounded-lg bg-dark-bg text-cyber-green font-mono text-sm">http://localhost:18789/setup</code>
                      <button 
                        @click="copyToClipboard('http://localhost:18789/setup')"
                        class="p-1.5 rounded-lg hover:bg-cyber-green/10 text-dark-subtitle hover:text-cyber-green transition-colors"
                        title="复制"
                      >
                        <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                          <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 16H6a2 2 0 01-2-2V6a2 2 0 012-2h8a2 2 0 012 2v2m-6 12h8a2 2 0 002-2v-8a2 2 0 00-2-2h-8a2 2 0 00-2 2v8a2 2 0 002 2z" />
                        </svg>
                      </button>
                    </div>
                  </div>
                </div>
              </div>
              
              <!-- 端口提示 -->
              <div class="flex items-start gap-3 p-4 rounded-xl bg-cyber-yellow/5 border border-cyber-yellow/20">
                <span class="text-cyber-yellow text-lg">⚠️</span>
                <p class="text-sm text-dark-subtitle">
                  请确保端口 <code class="px-1.5 py-0.5 rounded bg-dark-bg text-cyber-yellow font-mono">18789</code> 未被其他程序占用
                </p>
              </div>
            </div>
          </div>
        </section>

        <!-- Step 3: 配置 AI 模型与通讯渠道 -->
        <section id="config" class="scroll-mt-32">
          <div class="cyber-card">
            <div class="flex items-center gap-4 mb-6">
              <span class="w-12 h-12 rounded-xl bg-cyber-green/10 border border-cyber-green/30 flex items-center justify-center text-cyber-green font-bold text-lg">
                03
              </span>
              <div>
                <h2 class="text-xl font-bold" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">配置 AI 模型与通讯渠道</h2>
                <p class="text-sm text-dark-subtitle">约 2-3 分钟</p>
              </div>
            </div>
            
            <div class="space-y-8">
              <!-- AI 模型配置 -->
              <div>
                <h3 class="text-sm font-mono text-cyber-green mb-4">> AI 模型配置</h3>
                <p class="text-sm text-dark-subtitle mb-4">选择您已申请 API 的模型进行配置：</p>
                
                <!-- 模型选择卡片 -->
                <div class="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-3 mb-6">
                  <button
                    v-for="model in aiModels"
                    :key="model.id"
                    @click="selectedModel = model.id"
                    class="p-4 rounded-xl border-2 text-center transition-all"
                    :class="selectedModel === model.id 
                      ? 'border-cyber-green bg-cyber-green/10' 
                      : 'border-dark-border hover:border-cyber-green/50'"
                  >
                    <p class="font-medium text-sm" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">{{ model.name }}</p>
                    <p class="text-xs text-dark-subtitle mt-1 truncate">{{ model.model }}</p>
                  </button>
                </div>
                
                <!-- 选中模型的详情 -->
                <div class="p-4 rounded-xl" :class="themeStore.isDark ? 'bg-dark-bg' : 'bg-slate-50'">
                  <div class="flex items-center justify-between mb-3">
                    <span class="font-medium" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">
                      {{ aiModels.find(m => m.id === selectedModel)?.name }}
                    </span>
                    <a 
                      :href="aiModels.find(m => m.id === selectedModel)?.url"
                      target="_blank"
                      class="text-xs text-cyber-green hover:underline"
                    >
                      前往申请 API →
                    </a>
                  </div>
                  <div class="text-sm text-dark-subtitle">
                    <p>推荐模型：<code class="px-1.5 py-0.5 rounded bg-cyber-green/10 text-cyber-green font-mono">{{ aiModels.find(m => m.id === selectedModel)?.model }}</code></p>
                  </div>
                </div>
              </div>
              
              <!-- 分隔线 -->
              <div class="border-t" :class="themeStore.isDark ? 'border-dark-border' : 'border-light-border'" />
              
              <!-- 通讯渠道配置 -->
              <div>
                <h3 class="text-sm font-mono text-cyber-green mb-4">> 通讯渠道配置</h3>
                <p class="text-sm text-dark-subtitle mb-4">根据您的需求，选择配置飞书或钉钉（可同时配置多个渠道）</p>
                
                <!-- Tab 切换 -->
                <div class="flex gap-2 mb-6">
                  <button
                    v-for="tab in imTabs"
                    :key="tab.id"
                    @click="activeImTab = tab.id"
                    class="px-4 py-2 rounded-lg text-sm font-medium transition-all"
                    :class="activeImTab === tab.id 
                      ? 'bg-cyber-green text-black' 
                      : 'bg-dark-bg text-dark-subtitle hover:text-white'"
                  >
                    {{ tab.name }}
                  </button>
                </div>
                
                <!-- 飞书配置 -->
                <div v-show="activeImTab === 'feishu'" class="space-y-4">
                  <div class="p-4 rounded-xl" :class="themeStore.isDark ? 'bg-dark-bg' : 'bg-slate-50'">
                    <h4 class="font-medium mb-4" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">飞书配置步骤</h4>
                    <ol class="space-y-3 text-sm">
                      <li class="flex items-start gap-3">
                        <span class="w-5 h-5 rounded bg-cyber-green/20 flex items-center justify-center text-cyber-green text-xs font-bold shrink-0">1</span>
                        <span class="text-dark-subtitle">登录 <a href="https://open.feishu.cn/" target="_blank" class="text-cyber-green hover:underline">飞书开放平台</a>，创建企业自建应用</span>
                      </li>
                      <li class="flex items-start gap-3">
                        <span class="w-5 h-5 rounded bg-cyber-green/20 flex items-center justify-center text-cyber-green text-xs font-bold shrink-0">2</span>
                        <span class="text-dark-subtitle">获取 App ID 和 App Secret（凭证与基础信息页面）</span>
                      </li>
                      <li class="flex items-start gap-3">
                        <span class="w-5 h-5 rounded bg-cyber-green/20 flex items-center justify-center text-cyber-green text-xs font-bold shrink-0">3</span>
                        <span class="text-dark-subtitle">添加机器人能力并配置</span>
                      </li>
                      <li class="flex items-start gap-3">
                        <span class="w-5 h-5 rounded bg-cyber-green/20 flex items-center justify-center text-cyber-green text-xs font-bold shrink-0">4</span>
                        <span class="text-dark-subtitle">配置事件订阅，添加「接收消息」事件</span>
                      </li>
                      <li class="flex items-start gap-3">
                        <span class="w-5 h-5 rounded bg-cyber-green/20 flex items-center justify-center text-cyber-green text-xs font-bold shrink-0">5</span>
                        <span class="text-dark-subtitle">在 ClawdCN Web 页面填写配置并发布应用</span>
                      </li>
                    </ol>
                  </div>
                  
                  <!-- Webhook 地址 -->
                  <div class="flex items-center gap-2 p-3 rounded-lg bg-dark-bg">
                    <span class="text-xs text-dark-subtitle">Webhook 地址：</span>
                    <code class="text-cyber-blue font-mono text-sm">http://你的服务器地址:3001/feishu/webhook</code>
                    <button 
                      @click="copyToClipboard('http://你的服务器地址:3001/feishu/webhook')"
                      class="p-1 rounded hover:bg-cyber-green/10 text-dark-subtitle hover:text-cyber-green transition-colors ml-auto"
                    >
                      <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                        <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 16H6a2 2 0 01-2-2V6a2 2 0 012-2h8a2 2 0 012 2v2m-6 12h8a2 2 0 002-2v-8a2 2 0 00-2-2h-8a2 2 0 00-2 2v8a2 2 0 002 2z" />
                      </svg>
                    </button>
                  </div>
                </div>
                
                <!-- 钉钉配置 -->
                <div v-show="activeImTab === 'dingtalk'" class="space-y-4">
                  <div class="p-4 rounded-xl" :class="themeStore.isDark ? 'bg-dark-bg' : 'bg-slate-50'">
                    <h4 class="font-medium mb-4" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">钉钉配置步骤</h4>
                    <ol class="space-y-3 text-sm">
                      <li class="flex items-start gap-3">
                        <span class="w-5 h-5 rounded bg-cyber-blue/20 flex items-center justify-center text-cyber-blue text-xs font-bold shrink-0">1</span>
                        <span class="text-dark-subtitle">登录 <a href="https://open-dev.dingtalk.com/" target="_blank" class="text-cyber-blue hover:underline">钉钉开放平台</a>，创建企业内部应用</span>
                      </li>
                      <li class="flex items-start gap-3">
                        <span class="w-5 h-5 rounded bg-cyber-blue/20 flex items-center justify-center text-cyber-blue text-xs font-bold shrink-0">2</span>
                        <span class="text-dark-subtitle">获取 AppKey 和 AppSecret（应用凭证页面）</span>
                      </li>
                      <li class="flex items-start gap-3">
                        <span class="w-5 h-5 rounded bg-cyber-blue/20 flex items-center justify-center text-cyber-blue text-xs font-bold shrink-0">3</span>
                        <span class="text-dark-subtitle">开启机器人配置，设置 HTTP 消息接收模式</span>
                      </li>
                      <li class="flex items-start gap-3">
                        <span class="w-5 h-5 rounded bg-cyber-blue/20 flex items-center justify-center text-cyber-blue text-xs font-bold shrink-0">4</span>
                        <span class="text-dark-subtitle">配置消息接收地址</span>
                      </li>
                      <li class="flex items-start gap-3">
                        <span class="w-5 h-5 rounded bg-cyber-blue/20 flex items-center justify-center text-cyber-blue text-xs font-bold shrink-0">5</span>
                        <span class="text-dark-subtitle">在 ClawdCN Web 页面填写配置并发布应用</span>
                      </li>
                    </ol>
                  </div>
                  
                  <!-- Webhook 地址 -->
                  <div class="flex items-center gap-2 p-3 rounded-lg bg-dark-bg">
                    <span class="text-xs text-dark-subtitle">Webhook 地址：</span>
                    <code class="text-cyber-blue font-mono text-sm">http://你的服务器地址:3002/dingtalk/webhook</code>
                    <button 
                      @click="copyToClipboard('http://你的服务器地址:3002/dingtalk/webhook')"
                      class="p-1 rounded hover:bg-cyber-green/10 text-dark-subtitle hover:text-cyber-green transition-colors ml-auto"
                    >
                      <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                        <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 16H6a2 2 0 01-2-2V6a2 2 0 012-2h8a2 2 0 012 2v2m-6 12h8a2 2 0 002-2v-8a2 2 0 00-2-2h-8a2 2 0 00-2 2v8a2 2 0 002 2z" />
                      </svg>
                    </button>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </section>

        <!-- Step 4: 购买秘钥 & 激活验证 -->
        <section id="verify" class="scroll-mt-32">
          <div class="cyber-card !border-cyber-green/50">
            <div class="flex items-center gap-4 mb-6">
              <span class="w-12 h-12 rounded-xl bg-cyber-green/10 border border-cyber-green/30 flex items-center justify-center text-cyber-green font-bold text-lg">
                04
              </span>
              <div>
                <h2 class="text-xl font-bold" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">购买秘钥 & 激活验证</h2>
                <p class="text-sm text-dark-subtitle">约 30 秒</p>
              </div>
            </div>
            
            <div class="space-y-6">
              <!-- 购买提示 - 金色醒目卡片 -->
              <div class="relative overflow-hidden rounded-2xl bg-gradient-to-r from-amber-500 via-yellow-400 to-amber-500 p-1 shadow-lg shadow-amber-500/30 animate-pulse-slow">
                <div class="relative rounded-xl bg-gradient-to-br from-amber-900/90 via-amber-800/90 to-yellow-900/90 px-6 py-8 text-center">
                  <!-- 闪光装饰 -->
                  <div class="absolute top-0 left-0 w-full h-full overflow-hidden pointer-events-none">
                    <div class="absolute -top-10 -left-10 w-40 h-40 bg-yellow-300/20 rounded-full blur-3xl"></div>
                    <div class="absolute -bottom-10 -right-10 w-40 h-40 bg-amber-300/20 rounded-full blur-3xl"></div>
                  </div>
                  
                  <div class="relative z-10">
                    <div class="text-5xl mb-4 animate-bounce">🔑</div>
                    <h3 class="text-2xl font-bold text-yellow-100 mb-2">获取激活秘钥</h3>
                    <p class="text-amber-200/80 mb-6">内测优惠价 · 一次购买永久使用 · 持续更新</p>
                    <a
                      :href="siteConfig.purchase.xianyu"
                      target="_blank"
                      class="inline-flex items-center gap-3 px-8 py-4 rounded-xl bg-gradient-to-r from-yellow-400 via-amber-400 to-yellow-500 text-amber-900 font-bold text-lg hover:from-yellow-300 hover:via-amber-300 hover:to-yellow-400 transition-all transform hover:scale-105 shadow-lg shadow-yellow-500/50"
                    >
                      <svg class="w-6 h-6" fill="currentColor" viewBox="0 0 24 24">
                        <path d="M19 6h-2V5a3 3 0 0 0-3-3h-4a3 3 0 0 0-3 3v1H5a3 3 0 0 0-3 3v2a1 1 0 0 0 1 1h1.22a5.76 5.76 0 0 0 2.78 4.09V18a2 2 0 0 0 2 2h6a2 2 0 0 0 2-2v-1.91A5.76 5.76 0 0 0 19.78 12H21a1 1 0 0 0 1-1V9a3 3 0 0 0-3-3ZM9 5a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v1H9Z"/>
                      </svg>
                      <span>立即前往闲鱼购买</span>
                      <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                        <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M13 7l5 5m0 0l-5 5m5-5H6" />
                      </svg>
                    </a>
                    <p class="text-amber-300/60 text-sm mt-4">搜索关键词：ClawdCN · ClawdBot</p>
                  </div>
                </div>
              </div>
              
              <!-- 验证输入 -->
              <div class="max-w-lg mx-auto">
                <label class="block text-sm font-medium mb-2" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">
                  输入验证秘钥
                </label>
                <div class="flex gap-3">
                  <input
                    v-model="verifyKey"
                    type="text"
                    placeholder="请输入您购买的验证秘钥..."
                    class="flex-1 cyber-input font-mono"
                    :disabled="verifyStatus === 'loading'"
                  />
                  <button
                    @click="handleVerifyKey"
                    :disabled="verifyStatus === 'loading'"
                    class="px-6 py-3 rounded-xl font-semibold transition-all"
                    :class="verifyStatus === 'loading' 
                      ? 'bg-dark-border text-dark-subtitle cursor-not-allowed' 
                      : 'bg-cyber-green text-black hover:shadow-neon-green'"
                  >
                    <span v-if="verifyStatus === 'loading'" class="flex items-center gap-2">
                      <svg class="animate-spin w-4 h-4" fill="none" viewBox="0 0 24 24">
                        <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"></circle>
                        <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z"></path>
                      </svg>
                      验证中
                    </span>
                    <span v-else>验证激活</span>
                  </button>
                </div>
                
                <!-- 验证结果 -->
                <div v-if="verifyMessage" class="mt-4 p-4 rounded-xl" :class="{
                  'bg-cyber-green/10 border border-cyber-green/30': verifyStatus === 'success',
                  'bg-red-500/10 border border-red-500/30': verifyStatus === 'error',
                }">
                  <div class="flex items-center gap-2">
                    <svg v-if="verifyStatus === 'success'" class="w-5 h-5 text-cyber-green" fill="currentColor" viewBox="0 0 20 20">
                      <path fill-rule="evenodd" d="M10 18a8 8 0 100-16 8 8 0 000 16zm3.707-9.293a1 1 0 00-1.414-1.414L9 10.586 7.707 9.293a1 1 0 00-1.414 1.414l2 2a1 1 0 001.414 0l4-4z" clip-rule="evenodd" />
                    </svg>
                    <svg v-else class="w-5 h-5 text-red-500" fill="currentColor" viewBox="0 0 20 20">
                      <path fill-rule="evenodd" d="M10 18a8 8 0 100-16 8 8 0 000 16zM8.707 7.293a1 1 0 00-1.414 1.414L8.586 10l-1.293 1.293a1 1 0 101.414 1.414L10 11.414l1.293 1.293a1 1 0 001.414-1.414L11.414 10l1.293-1.293a1 1 0 00-1.414-1.414L10 8.586 8.707 7.293z" clip-rule="evenodd" />
                    </svg>
                    <span :class="verifyStatus === 'success' ? 'text-cyber-green' : 'text-red-500'">
                      {{ verifyMessage }}
                    </span>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </section>

        <!-- Step 5: 安装完成 -->
        <section id="complete" class="scroll-mt-32">
          <div class="cyber-card text-center">
            <div class="flex items-center gap-4 mb-6 justify-center">
              <span class="w-12 h-12 rounded-xl bg-cyber-green/10 border border-cyber-green/30 flex items-center justify-center text-cyber-green font-bold text-lg">
                05
              </span>
              <div class="text-left">
                <h2 class="text-xl font-bold" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">安装完成</h2>
                <p class="text-sm text-dark-subtitle">开始使用</p>
              </div>
            </div>
            
            <div class="space-y-6">
              <div class="text-5xl">🎉</div>
              <div>
                <h3 class="text-2xl font-bold text-cyber-green mb-2">恭喜！ClawdCN 已成功配置</h3>
                <p class="text-dark-subtitle">您现在可以开始使用 AI 助手了</p>
              </div>
              
              <!-- 快捷入口 -->
              <div class="grid sm:grid-cols-2 gap-4 max-w-md mx-auto text-left">
                <div class="p-4 rounded-xl" :class="themeStore.isDark ? 'bg-dark-bg' : 'bg-slate-50'">
                  <p class="text-sm text-dark-subtitle mb-1">Web 控制台</p>
                  <code class="text-cyber-green font-mono text-sm">localhost:18789</code>
                </div>
                <div class="p-4 rounded-xl" :class="themeStore.isDark ? 'bg-dark-bg' : 'bg-slate-50'">
                  <p class="text-sm text-dark-subtitle mb-1">日常启动</p>
                  <code class="text-cyber-blue font-mono text-sm">start.bat</code>
                </div>
              </div>
              
              <!-- 提示 -->
              <p class="text-sm text-dark-subtitle">
                以后每次使用时，只需双击运行 <code class="px-1.5 py-0.5 rounded bg-dark-bg text-cyber-blue font-mono">start.bat</code> 即可启动服务
              </p>
            </div>
          </div>
        </section>

        <!-- 帮助与反馈 -->
        <section class="scroll-mt-32">
          <div class="cyber-card text-center">
            <h3 class="text-lg font-bold mb-2" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">遇到问题？</h3>
            <p class="text-dark-subtitle mb-6">如果在安装过程中遇到任何问题，欢迎留言反馈</p>
            <button
              @click="openFeedbackModal"
              class="inline-flex items-center gap-2 px-6 py-3 rounded-xl bg-cyber-purple/10 border border-cyber-purple/30 text-cyber-purple hover:bg-cyber-purple/20 transition-colors font-medium"
            >
              <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 12h.01M12 12h.01M16 12h.01M21 12c0 4.418-4.03 8-9 8a9.863 9.863 0 01-4.255-.949L3 20l1.395-3.72C3.512 15.042 3 13.574 3 12c0-4.418 4.03-8 9-8s9 3.582 9 8z" />
              </svg>
              留言反馈
            </button>
          </div>
        </section>
      </div>
    </div>

    <!-- 留言反馈弹窗 -->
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
          v-if="showFeedbackModal"
          class="fixed inset-0 z-50 flex items-center justify-center p-4"
        >
          <!-- 背景遮罩 -->
          <div
            class="absolute inset-0 bg-black/80 backdrop-blur-sm"
            @click="closeFeedbackModal"
          />
          
          <!-- 弹窗内容 -->
          <div class="relative z-10 max-w-md w-full cyber-card">
            <div class="flex items-center justify-between mb-6">
              <h3 class="text-xl font-bold" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">留言反馈</h3>
              <button
                @click="closeFeedbackModal"
                class="p-2 rounded-lg hover:bg-dark-bg text-dark-subtitle hover:text-white transition-colors"
              >
                <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12" />
                </svg>
              </button>
            </div>
            
            <div class="space-y-4">
              <div>
                <label class="block text-sm font-medium mb-2" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">
                  问题描述 <span class="text-red-500">*</span>
                </label>
                <textarea
                  v-model="feedbackContent"
                  placeholder="请详细描述您遇到的问题或建议..."
                  rows="4"
                  class="w-full cyber-input resize-none"
                  :disabled="feedbackStatus === 'loading' || feedbackStatus === 'success'"
                />
              </div>
              
              <div>
                <label class="block text-sm font-medium mb-2" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">
                  联系方式 <span class="text-dark-subtitle text-xs">(可选)</span>
                </label>
                <input
                  v-model="feedbackContact"
                  type="text"
                  placeholder="微信/邮箱/手机号，方便我们回复您"
                  class="w-full cyber-input"
                  :disabled="feedbackStatus === 'loading' || feedbackStatus === 'success'"
                />
              </div>
              
              <!-- 提交结果 -->
              <div v-if="feedbackMessage" class="p-3 rounded-lg" :class="{
                'bg-cyber-green/10 border border-cyber-green/30 text-cyber-green': feedbackStatus === 'success',
                'bg-red-500/10 border border-red-500/30 text-red-500': feedbackStatus === 'error',
              }">
                {{ feedbackMessage }}
              </div>
              
              <button
                @click="handleSubmitFeedback"
                :disabled="feedbackStatus === 'loading' || feedbackStatus === 'success'"
                class="w-full py-3 rounded-xl font-semibold transition-all"
                :class="feedbackStatus === 'loading' || feedbackStatus === 'success'
                  ? 'bg-dark-border text-dark-subtitle cursor-not-allowed' 
                  : 'bg-cyber-green text-black hover:shadow-neon-green'"
              >
                <span v-if="feedbackStatus === 'loading'" class="flex items-center justify-center gap-2">
                  <svg class="animate-spin w-4 h-4" fill="none" viewBox="0 0 24 24">
                    <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"></circle>
                    <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z"></path>
                  </svg>
                  提交中...
                </span>
                <span v-else-if="feedbackStatus === 'success'">✓ 已提交</span>
                <span v-else>提交反馈</span>
              </button>
            </div>
          </div>
        </div>
      </Transition>
    </Teleport>
  </div>
</template>
