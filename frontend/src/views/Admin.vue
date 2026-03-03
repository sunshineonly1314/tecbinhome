<script setup lang="ts">
import { ref, onMounted, computed, watch } from 'vue'
import { useUserStore } from '@/stores/user'
import { useThemeStore } from '@/stores/theme'
import { useRouter } from 'vue-router'
import request from '@/utils/request'
import { Chart, registerables } from 'chart.js'
import { Line } from 'vue-chartjs'

Chart.register(...registerables)

const userStore = useUserStore()
const themeStore = useThemeStore()
const router = useRouter()

// 统计数据
const stats = ref({
  totalUsers: 0,
  todayLoginCount: 0,
  dau: 0,
  mau: 0,
})

// 趋势数据
const trendData = ref<any[]>([])
const trendDays = ref<7 | 30>(7)

// 用户列表
const todayUsers = ref<any[]>([])
const allUsers = ref<any[]>([])
const loading = ref(false)
const activeTab = ref<'today' | 'all'>('today')

// 检查是否为admin用户
const isAdmin = computed(() => userStore.user?.username === 'admin')

onMounted(async () => {
  if (!userStore.isLoggedIn) {
    router.push('/login?redirect=/admin')
    return
  }

  if (!isAdmin.value) {
    router.push('/')
    return
  }

  await loadData()
})

async function loadData() {
  loading.value = true
  try {
    const statsRes = await request.get('/admin/stats')
    if (statsRes.data?.code === 200) {
      stats.value = statsRes.data.data
    }

    const todayRes = await request.get('/admin/today-logins')
    if (todayRes.data?.code === 200) {
      todayUsers.value = todayRes.data.data
    }

    const allRes = await request.get('/admin/users')
    if (allRes.data?.code === 200) {
      allUsers.value = allRes.data.data
    }

    await loadTrendData()
  } catch (error) {
    console.error('加载数据失败:', error)
  } finally {
    loading.value = false
  }
}

async function loadTrendData() {
  try {
    const trendRes = await request.get('/admin/device-stats/trend', {
      params: { days: trendDays.value }
    })
    if (trendRes.data?.code === 200) {
      trendData.value = trendRes.data.data
    }
  } catch (error) {
    console.error('加载趋势数据失败:', error)
  }
}

watch(trendDays, () => {
  loadTrendData()
})

function refresh() {
  loadData()
}

const displayUsers = computed(() => {
  return activeTab.value === 'today' ? todayUsers.value : allUsers.value
})

// 图表配置
const chartData = computed(() => {
  const labels = trendData.value.map((item: any) => {
    const date = item.date as string
    return date.substring(5) // MM-DD
  })

  const isDark = themeStore.isDark

  return {
    labels,
    datasets: [
      {
        label: 'DAU (日活设备)',
        data: trendData.value.map((item: any) => item.dau),
        borderColor: '#10b981',
        backgroundColor: 'rgba(16, 185, 129, 0.1)',
        fill: true,
        tension: 0.3,
        pointRadius: 4,
        pointHoverRadius: 6,
        pointBackgroundColor: '#10b981',
        pointBorderColor: isDark ? '#1e293b' : '#ffffff',
        pointBorderWidth: 2,
      },
      {
        label: 'MAU (月活设备)',
        data: trendData.value.map((item: any) => item.mau),
        borderColor: '#6366f1',
        backgroundColor: 'rgba(99, 102, 241, 0.1)',
        fill: true,
        tension: 0.3,
        pointRadius: 4,
        pointHoverRadius: 6,
        pointBackgroundColor: '#6366f1',
        pointBorderColor: isDark ? '#1e293b' : '#ffffff',
        pointBorderWidth: 2,
      },
    ],
  }
})

const chartOptions = computed(() => {
  const isDark = themeStore.isDark
  const gridColor = isDark ? 'rgba(148, 163, 184, 0.1)' : 'rgba(148, 163, 184, 0.2)'
  const textColor = isDark ? '#94a3b8' : '#64748b'

  return {
    responsive: true,
    maintainAspectRatio: false,
    interaction: {
      intersect: false,
      mode: 'index' as const,
    },
    plugins: {
      legend: {
        labels: {
          color: textColor,
          usePointStyle: true,
          pointStyle: 'circle',
          padding: 20,
        },
      },
      tooltip: {
        backgroundColor: isDark ? '#1e293b' : '#ffffff',
        titleColor: isDark ? '#e2e8f0' : '#1e293b',
        bodyColor: isDark ? '#cbd5e1' : '#475569',
        borderColor: isDark ? '#334155' : '#e2e8f0',
        borderWidth: 1,
        padding: 12,
        cornerRadius: 8,
      },
    },
    scales: {
      x: {
        grid: { color: gridColor },
        ticks: { color: textColor },
      },
      y: {
        beginAtZero: true,
        grid: { color: gridColor },
        ticks: {
          color: textColor,
          precision: 0,
        },
      },
    },
  }
})
</script>

<template>
  <div class="min-h-screen pt-20 pb-12" :class="themeStore.isDark ? 'bg-dark-bg' : 'bg-light-bg'">
    <div class="max-w-6xl mx-auto px-4 sm:px-6">
      <!-- 页面标题 -->
      <div class="mb-8">
        <h1 class="text-3xl font-bold mb-2" :class="themeStore.isDark ? 'text-white' : 'text-slate-900'">
          管理后台
        </h1>
        <p class="text-sm" :class="themeStore.isDark ? 'text-slate-400' : 'text-slate-500'">
          查看用户登录统计和账号信息
        </p>
      </div>

      <!-- 统计卡片 -->
      <div class="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-4 mb-8">
        <!-- 今日登录 -->
        <div class="rounded-xl p-5 border transition-all"
             :class="themeStore.isDark ? 'bg-dark-card border-dark-border' : 'bg-white border-light-border shadow-sm'">
          <div class="flex items-center gap-3">
            <div class="w-10 h-10 rounded-lg bg-gradient-to-br from-green-500 to-emerald-600 flex items-center justify-center flex-shrink-0">
              <svg class="w-5 h-5 text-white" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z" />
              </svg>
            </div>
            <div class="min-w-0">
              <p class="text-xs font-medium truncate" :class="themeStore.isDark ? 'text-slate-400' : 'text-slate-500'">今日登录</p>
              <p class="text-xl font-bold text-emerald-500">{{ stats.todayLoginCount }}</p>
            </div>
          </div>
        </div>

        <!-- 总用户数 -->
        <div class="rounded-xl p-5 border transition-all"
             :class="themeStore.isDark ? 'bg-dark-card border-dark-border' : 'bg-white border-light-border shadow-sm'">
          <div class="flex items-center gap-3">
            <div class="w-10 h-10 rounded-lg bg-gradient-to-br from-blue-500 to-indigo-600 flex items-center justify-center flex-shrink-0">
              <svg class="w-5 h-5 text-white" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M17 20h5v-2a3 3 0 00-5.356-1.857M17 20H7m10 0v-2c0-.656-.126-1.283-.356-1.857M7 20H2v-2a3 3 0 015.356-1.857M7 20v-2c0-.656.126-1.283.356-1.857m0 0a5.002 5.002 0 019.288 0M15 7a3 3 0 11-6 0 3 3 0 016 0zm6 3a2 2 0 11-4 0 2 2 0 014 0zM7 10a2 2 0 11-4 0 2 2 0 014 0z" />
              </svg>
            </div>
            <div class="min-w-0">
              <p class="text-xs font-medium truncate" :class="themeStore.isDark ? 'text-slate-400' : 'text-slate-500'">总用户数</p>
              <p class="text-xl font-bold text-blue-500">{{ stats.totalUsers }}</p>
            </div>
          </div>
        </div>

        <!-- DAU 日活设备 -->
        <div class="rounded-xl p-5 border transition-all"
             :class="themeStore.isDark ? 'bg-dark-card border-dark-border' : 'bg-white border-light-border shadow-sm'">
          <div class="flex items-center gap-3">
            <div class="w-10 h-10 rounded-lg bg-gradient-to-br from-emerald-500 to-teal-600 flex items-center justify-center flex-shrink-0">
              <svg class="w-5 h-5 text-white" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9.75 17L9 20l-1 1h8l-1-1-.75-3M3 13h18M5 17h14a2 2 0 002-2V5a2 2 0 00-2-2H5a2 2 0 00-2 2v10a2 2 0 002 2z" />
              </svg>
            </div>
            <div class="min-w-0">
              <p class="text-xs font-medium truncate" :class="themeStore.isDark ? 'text-slate-400' : 'text-slate-500'">DAU 日活</p>
              <p class="text-xl font-bold text-teal-500">{{ stats.dau }}</p>
            </div>
          </div>
        </div>

        <!-- MAU 月活设备 -->
        <div class="rounded-xl p-5 border transition-all"
             :class="themeStore.isDark ? 'bg-dark-card border-dark-border' : 'bg-white border-light-border shadow-sm'">
          <div class="flex items-center gap-3">
            <div class="w-10 h-10 rounded-lg bg-gradient-to-br from-violet-500 to-purple-600 flex items-center justify-center flex-shrink-0">
              <svg class="w-5 h-5 text-white" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 7V3m8 4V3m-9 8h10M5 21h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z" />
              </svg>
            </div>
            <div class="min-w-0">
              <p class="text-xs font-medium truncate" :class="themeStore.isDark ? 'text-slate-400' : 'text-slate-500'">MAU 月活</p>
              <p class="text-xl font-bold text-purple-500">{{ stats.mau }}</p>
            </div>
          </div>
        </div>

        <!-- 活跃用户 -->
        <div class="rounded-xl p-5 border transition-all"
             :class="themeStore.isDark ? 'bg-dark-card border-dark-border' : 'bg-white border-light-border shadow-sm'">
          <div class="flex items-center gap-3">
            <div class="w-10 h-10 rounded-lg bg-gradient-to-br from-amber-500 to-orange-600 flex items-center justify-center flex-shrink-0">
              <svg class="w-5 h-5 text-white" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 12l2 2 4-4m6 2a9 9 0 11-18 0 9 9 0 0118 0z" />
              </svg>
            </div>
            <div class="min-w-0">
              <p class="text-xs font-medium truncate" :class="themeStore.isDark ? 'text-slate-400' : 'text-slate-500'">活跃用户</p>
              <p class="text-xl font-bold text-amber-500">{{ todayUsers.length }}</p>
            </div>
          </div>
        </div>

        <!-- 刷新按钮 -->
        <div class="rounded-xl p-5 border transition-all flex items-center justify-center cursor-pointer hover:scale-105"
             :class="themeStore.isDark ? 'bg-dark-card border-dark-border hover:border-cyber-green' : 'bg-white border-light-border shadow-sm hover:border-blue-400'"
             @click="refresh">
          <div class="flex items-center gap-2">
            <svg class="w-5 h-5" :class="[loading ? 'animate-spin' : '', themeStore.isDark ? 'text-cyber-green' : 'text-blue-500']" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4 4v5h.582m15.356 2A8.001 8.001 0 004.582 9m0 0H9m11 11v-5h-.581m0 0a8.003 8.003 0 01-15.357-2m15.357 2H15" />
            </svg>
            <span class="text-sm font-medium" :class="themeStore.isDark ? 'text-cyber-green' : 'text-blue-500'">刷新</span>
          </div>
        </div>
      </div>

      <!-- 趋势图表 -->
      <div class="rounded-xl border overflow-hidden mb-8"
           :class="themeStore.isDark ? 'bg-dark-card border-dark-border' : 'bg-white border-light-border shadow-sm'">
        <div class="flex items-center justify-between px-6 py-4 border-b"
             :class="themeStore.isDark ? 'border-dark-border' : 'border-light-border'">
          <h2 class="text-base font-semibold" :class="themeStore.isDark ? 'text-white' : 'text-slate-900'">
            设备活跃趋势
          </h2>
          <div class="flex gap-1 p-1 rounded-lg" :class="themeStore.isDark ? 'bg-slate-800' : 'bg-slate-100'">
            <button
              @click="trendDays = 7"
              class="px-3 py-1.5 text-xs font-medium rounded-md transition-all"
              :class="[
                trendDays === 7
                  ? (themeStore.isDark ? 'bg-slate-700 text-cyber-green' : 'bg-white text-blue-600 shadow-sm')
                  : (themeStore.isDark ? 'text-slate-400 hover:text-slate-300' : 'text-slate-500 hover:text-slate-700')
              ]"
            >
              近7天
            </button>
            <button
              @click="trendDays = 30"
              class="px-3 py-1.5 text-xs font-medium rounded-md transition-all"
              :class="[
                trendDays === 30
                  ? (themeStore.isDark ? 'bg-slate-700 text-cyber-green' : 'bg-white text-blue-600 shadow-sm')
                  : (themeStore.isDark ? 'text-slate-400 hover:text-slate-300' : 'text-slate-500 hover:text-slate-700')
              ]"
            >
              近30天
            </button>
          </div>
        </div>
        <div class="px-6 py-4">
          <div v-if="trendData.length > 0" class="h-64">
            <Line :data="chartData" :options="chartOptions" />
          </div>
          <div v-else class="h-64 flex items-center justify-center"
               :class="themeStore.isDark ? 'text-slate-500' : 'text-slate-400'">
            <p class="text-sm">暂无趋势数据，每日 23:55 自动生成快照</p>
          </div>
        </div>
      </div>

      <!-- 用户列表 -->
      <div class="rounded-xl border overflow-hidden"
           :class="themeStore.isDark ? 'bg-dark-card border-dark-border' : 'bg-white border-light-border shadow-sm'">
        <!-- Tab 切换 -->
        <div class="flex border-b" :class="themeStore.isDark ? 'border-dark-border' : 'border-light-border'">
          <button
            @click="activeTab = 'today'"
            class="px-6 py-4 font-medium transition-all border-b-2"
            :class="[
              activeTab === 'today'
                ? (themeStore.isDark ? 'text-cyber-green border-cyber-green' : 'text-blue-600 border-blue-600')
                : (themeStore.isDark ? 'text-slate-400 border-transparent hover:text-slate-300' : 'text-slate-500 border-transparent hover:text-slate-700')
            ]"
          >
            今日登录 ({{ todayUsers.length }})
          </button>
          <button
            @click="activeTab = 'all'"
            class="px-6 py-4 font-medium transition-all border-b-2"
            :class="[
              activeTab === 'all'
                ? (themeStore.isDark ? 'text-cyber-green border-cyber-green' : 'text-blue-600 border-blue-600')
                : (themeStore.isDark ? 'text-slate-400 border-transparent hover:text-slate-300' : 'text-slate-500 border-transparent hover:text-slate-700')
            ]"
          >
            全部用户 ({{ allUsers.length }})
          </button>
        </div>

        <!-- 表格 -->
        <div class="overflow-x-auto">
          <table class="w-full">
            <thead>
              <tr :class="themeStore.isDark ? 'bg-slate-800/50' : 'bg-slate-50'">
                <th class="px-6 py-4 text-left text-sm font-semibold" :class="themeStore.isDark ? 'text-slate-300' : 'text-slate-600'">用户</th>
                <th class="px-6 py-4 text-left text-sm font-semibold" :class="themeStore.isDark ? 'text-slate-300' : 'text-slate-600'">邮箱</th>
                <th class="px-6 py-4 text-left text-sm font-semibold" :class="themeStore.isDark ? 'text-slate-300' : 'text-slate-600'">验证码</th>
                <th class="px-6 py-4 text-left text-sm font-semibold" :class="themeStore.isDark ? 'text-slate-300' : 'text-slate-600'">注册时间</th>
                <th class="px-6 py-4 text-left text-sm font-semibold" :class="themeStore.isDark ? 'text-slate-300' : 'text-slate-600'">最后登录</th>
              </tr>
            </thead>
            <tbody>
              <tr v-if="loading">
                <td colspan="5" class="px-6 py-12 text-center" :class="themeStore.isDark ? 'text-slate-400' : 'text-slate-500'">
                  <svg class="w-8 h-8 mx-auto animate-spin text-cyber-green mb-2" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4 4v5h.582m15.356 2A8.001 8.001 0 004.582 9m0 0H9m11 11v-5h-.581m0 0a8.003 8.003 0 01-15.357-2m15.357 2H15" />
                  </svg>
                  加载中...
                </td>
              </tr>
              <tr v-else-if="displayUsers.length === 0">
                <td colspan="5" class="px-6 py-12 text-center" :class="themeStore.isDark ? 'text-slate-400' : 'text-slate-500'">
                  暂无数据
                </td>
              </tr>
              <tr v-else v-for="user in displayUsers" :key="user.id"
                  class="border-t transition-colors"
                  :class="themeStore.isDark ? 'border-dark-border hover:bg-slate-800/30' : 'border-light-border hover:bg-slate-50'">
                <td class="px-6 py-4">
                  <div class="flex items-center gap-3">
                    <img :src="user.avatar || '/images/default-avatar.png'" class="w-10 h-10 rounded-full object-cover" />
                    <div>
                      <p class="font-medium" :class="themeStore.isDark ? 'text-white' : 'text-slate-900'">{{ user.nickname || user.username }}</p>
                      <p class="text-xs" :class="themeStore.isDark ? 'text-slate-500' : 'text-slate-400'">@{{ user.username }}</p>
                    </div>
                  </div>
                </td>
                <td class="px-6 py-4">
                  <span class="text-sm" :class="themeStore.isDark ? 'text-slate-300' : 'text-slate-600'">
                    {{ user.email || '-' }}
                  </span>
                </td>
                <td class="px-6 py-4">
                  <span v-if="user.hasValidKey" class="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-medium bg-emerald-500/20 text-emerald-400">
                    <span class="w-1.5 h-1.5 rounded-full bg-emerald-400"></span>
                    已激活
                  </span>
                  <span v-else class="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-medium"
                        :class="themeStore.isDark ? 'bg-slate-700 text-slate-400' : 'bg-slate-100 text-slate-500'">
                    <span class="w-1.5 h-1.5 rounded-full" :class="themeStore.isDark ? 'bg-slate-500' : 'bg-slate-400'"></span>
                    未激活
                  </span>
                </td>
                <td class="px-6 py-4">
                  <span class="text-sm" :class="themeStore.isDark ? 'text-slate-400' : 'text-slate-500'">
                    {{ user.createdAt || '-' }}
                  </span>
                </td>
                <td class="px-6 py-4">
                  <span class="text-sm" :class="themeStore.isDark ? 'text-slate-400' : 'text-slate-500'">
                    {{ user.lastLoginAt || '-' }}
                  </span>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </div>
  </div>
</template>
