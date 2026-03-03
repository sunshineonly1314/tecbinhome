<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useThemeStore } from '@/stores/theme'

const themeStore = useThemeStore()

// 缓存配置
const CACHE_KEY = 'tecbinai_skills_cache'
const CACHE_DURATION = 60 * 60 * 1000 // 1小时

// 加载状态
const loading = ref(false)
const error = ref('')

// 全部技能数据（本地缓存）
const allSkills = ref<any[]>([])

// 分类数据
const types = ref<string[]>([])
const tags = ref<string[]>([])

// 当前选中的分类
const activeType = ref('all')
const activeTag = ref('')

// 搜索关键词
const keyword = ref('')

// 分页（本地分页）
const currentPage = ref(1)
const pageSize = ref(20)

// 类型图标和标签映射
const typeConfig: Record<string, { icon: string; label: string }> = {
  'all': { icon: '◉', label: '全部' },
  'AI-PROMPT': { icon: '💬', label: 'AI提示词' },
  'AI-AGENT': { icon: '🤖', label: 'AI智能体' },
  'TOOL-KIT': { icon: '🔧', label: '工具包' },
  'WORKFLOW': { icon: '⚡', label: '工作流' },
  'ENTERPRISE': { icon: '🏢', label: '企业级' },
}

// 构建分类列表
const categories = computed(() => {
  const result = [{ id: 'all', label: '全部', icon: '◉' }]
  types.value.forEach(type => {
    const config = typeConfig[type] || { icon: '📦', label: type }
    result.push({ id: type, label: config.label, icon: config.icon })
  })
  return result
})

// 过滤后的技能列表（本地过滤）
const filteredSkills = computed(() => {
  let result = [...allSkills.value]
  
  // 类型过滤
  if (activeType.value && activeType.value !== 'all') {
    result = result.filter(s => s.type === activeType.value)
  }
  
  // 标签过滤
  if (activeTag.value) {
    result = result.filter(s => s.tags && s.tags.includes(activeTag.value))
  }
  
  // 关键词搜索
  if (keyword.value) {
    const kw = keyword.value.toLowerCase()
    result = result.filter(s => 
      (s.name && s.name.toLowerCase().includes(kw)) ||
      (s.nameEn && s.nameEn.toLowerCase().includes(kw)) ||
      (s.summary && s.summary.toLowerCase().includes(kw)) ||
      (s.tags && s.tags.some((t: string) => t.toLowerCase().includes(kw)))
    )
  }
  
  return result
})

// 总数
const total = computed(() => filteredSkills.value.length)

// 总页数
const totalPages = computed(() => Math.ceil(total.value / pageSize.value))

// 当前页的技能
const pagedSkills = computed(() => {
  const start = (currentPage.value - 1) * pageSize.value
  return filteredSkills.value.slice(start, start + pageSize.value)
})

// 从缓存加载数据
function loadFromCache(): { skills: any[], types: string[], tags: string[], timestamp: number } | null {
  try {
    const cached = localStorage.getItem(CACHE_KEY)
    if (!cached) return null
    
    const data = JSON.parse(cached)
    const now = Date.now()
    
    // 检查是否过期
    if (now - data.timestamp > CACHE_DURATION) {
      localStorage.removeItem(CACHE_KEY)
      return null
    }
    
    return data
  } catch {
    return null
  }
}

// 保存到缓存
function saveToCache(skills: any[], typesData: string[], tagsData: string[]) {
  try {
    const data = {
      skills,
      types: typesData,
      tags: tagsData,
      timestamp: Date.now()
    }
    localStorage.setItem(CACHE_KEY, JSON.stringify(data))
  } catch (e) {
    console.warn('缓存保存失败:', e)
  }
}

// 加载数据
async function loadData(forceRefresh = false) {
  // 尝试从缓存加载
  if (!forceRefresh) {
    const cached = loadFromCache()
    if (cached) {
      console.log('从缓存加载技能数据')
      allSkills.value = cached.skills
      types.value = cached.types
      tags.value = cached.tags
      return
    }
  }
  
  loading.value = true
  error.value = ''
  
  try {
    // 并行请求全部数据和筛选选项
    const [skillsRes, filtersRes] = await Promise.all([
      fetch('/api/api/skills/all'),
      fetch('/api/api/skills/filters')
    ])
    
    const skillsData = await skillsRes.json()
    const filtersData = await filtersRes.json()
    
    if (skillsData.code === 200) {
      allSkills.value = skillsData.data || []
      console.log(`加载了 ${allSkills.value.length} 个技能`)
    } else {
      throw new Error(skillsData.message || '获取技能失败')
    }
    
    if (filtersData.code === 200) {
      types.value = filtersData.data.types || []
      tags.value = filtersData.data.tags || []
    }
    
    // 保存到缓存
    saveToCache(allSkills.value, types.value, tags.value)
    
  } catch (e: any) {
    error.value = e.message || '网络错误，请稍后重试'
    console.error('加载数据失败:', e)
  } finally {
    loading.value = false
  }
}

// 切换分类
function selectType(typeId: string) {
  activeType.value = typeId
  currentPage.value = 1
}

// 切换标签
function selectTag(tag: string) {
  activeTag.value = activeTag.value === tag ? '' : tag
  currentPage.value = 1
}

// 搜索
function handleSearch() {
  currentPage.value = 1
}

// 分页
function goToPage(page: number) {
  if (page >= 1 && page <= totalPages.value) {
    currentPage.value = page
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }
}

// 获取技能的emoji图标
function getSkillIcon(skill: any): string {
  if (skill.icon && skill.icon.length <= 4 && skill.icon !== 'default') {
    return skill.icon
  }
  const typeIcons: Record<string, string> = {
    'AI-PROMPT': '💬',
    'AI-AGENT': '🤖',
    'TOOL-KIT': '🔧',
    'WORKFLOW': '⚡',
    'ENTERPRISE': '🏢',
  }
  return typeIcons[skill.type] || '📦'
}

// 获取类型标签样式
function getTypeClass(type: string): string {
  const classes: Record<string, string> = {
    'AI-PROMPT': 'bg-purple-500/10 text-purple-400 border-purple-500/30',
    'AI-AGENT': 'bg-blue-500/10 text-blue-400 border-blue-500/30',
    'TOOL-KIT': 'bg-green-500/10 text-green-400 border-green-500/30',
    'WORKFLOW': 'bg-yellow-500/10 text-yellow-400 border-yellow-500/30',
    'ENTERPRISE': 'bg-red-500/10 text-red-400 border-red-500/30',
  }
  return classes[type] || 'bg-gray-500/10 text-gray-400 border-gray-500/30'
}

// 获取类型显示名称
function getTypeName(type: string): string {
  return typeConfig[type]?.label || type
}

// 刷新数据
function refreshData() {
  loadData(true)
}

// 初始化
onMounted(() => {
  loadData()
})
</script>

<template>
  <div
    class="min-h-screen py-12 transition-colors duration-300"
    :class="themeStore.isDark ? 'bg-cyber-gradient bg-grid' : 'bg-light-bg'"
  >
    <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
      
      <!-- 页面标题 -->
      <div class="text-center mb-12">
        <div class="inline-flex items-center gap-2 px-4 py-2 rounded-full border border-cyber-green/20 bg-cyber-green/5 text-sm font-mono text-cyber-green mb-6">
          > 技能仓库 // 共 {{ allSkills.length }} 个技能
        </div>
        <h1 class="text-4xl lg:text-5xl font-bold text-white mb-4 tracking-tight">技能仓库</h1>
        <p class="text-base text-dark-subtitle font-medium">探索丰富的 AI 技能，提升工作效率</p>
      </div>
      
      <!-- 搜索框 -->
      <div class="max-w-2xl mx-auto mb-8">
        <div class="relative">
          <input
            v-model="keyword"
            @keyup.enter="handleSearch"
            @input="handleSearch"
            type="text"
            placeholder="搜索技能名称、描述..."
            class="w-full px-5 py-3 pl-12 rounded-lg bg-dark-card border border-dark-border text-white placeholder-dark-subtitle focus:border-cyber-green focus:outline-none transition-colors"
          />
          <svg class="absolute left-4 top-1/2 -translate-y-1/2 w-5 h-5 text-dark-subtitle" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"/>
          </svg>
          <button
            @click="refreshData"
            class="absolute right-2 top-1/2 -translate-y-1/2 px-4 py-1.5 bg-cyber-green text-black rounded-md text-sm font-medium hover:bg-cyber-green/90 transition-colors"
            :disabled="loading"
          >
            {{ loading ? '加载中...' : '刷新' }}
          </button>
        </div>
      </div>
      
      <!-- 分类过滤 -->
      <div class="flex flex-wrap justify-center gap-3 mb-8">
        <button
          v-for="cat in categories"
          :key="cat.id"
          @click="selectType(cat.id)"
          class="px-5 py-2.5 rounded-lg text-[15px] font-semibold transition-all"
          :class="activeType === cat.id
            ? 'bg-cyber-green text-black'
            : 'border border-dark-border text-dark-subtitle hover:border-cyber-green/50 hover:text-white'"
        >
          <span class="mr-2">{{ cat.icon }}</span>
          {{ cat.label }}
        </button>
      </div>
      
      <!-- 热门标签 -->
      <div v-if="tags.length > 0" class="flex flex-wrap justify-center gap-2 mb-8">
        <button
          v-for="tag in tags.slice(0, 15)"
          :key="tag"
          @click="selectTag(tag)"
          class="px-3 py-1 rounded-full text-xs font-mono transition-all"
          :class="activeTag === tag
            ? 'bg-cyber-blue text-white'
            : 'bg-dark-border/50 text-dark-subtitle hover:bg-dark-border hover:text-white'"
        >
          #{{ tag }}
        </button>
      </div>
      
      <!-- 加载状态 -->
      <div v-if="loading" class="flex flex-col items-center justify-center py-20">
        <div class="animate-spin w-10 h-10 border-3 border-cyber-green border-t-transparent rounded-full mb-4" />
        <p class="text-dark-subtitle">正在加载技能数据...</p>
      </div>
      
      <!-- 错误提示 -->
      <div v-else-if="error" class="text-center py-20">
        <div class="text-4xl mb-4">⚠️</div>
        <p class="text-dark-subtitle mb-4">{{ error }}</p>
        <button @click="refreshData" class="btn-primary">重试</button>
      </div>
      
      <!-- 空状态 -->
      <div v-else-if="pagedSkills.length === 0" class="text-center py-20">
        <div class="text-4xl mb-4">📭</div>
        <p class="text-dark-subtitle">{{ keyword ? '没有找到匹配的技能' : '暂无技能数据' }}</p>
      </div>
      
      <!-- 技能网格 -->
      <template v-else>
        <!-- 当前过滤结果统计 -->
        <div class="text-center mb-6 text-sm text-dark-subtitle">
          显示 {{ (currentPage - 1) * pageSize + 1 }}-{{ Math.min(currentPage * pageSize, total) }} / {{ total }} 个技能
        </div>
        
        <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 gap-6">
          <div
            v-for="skill in pagedSkills"
            :key="skill.id"
            class="cyber-card group cursor-pointer hover:border-cyber-green/50 transition-all"
          >
            <!-- 头部 -->
            <div class="flex items-start justify-between mb-4">
              <div class="w-12 h-12 rounded-lg bg-cyber-green/10 border border-cyber-green/30 flex items-center justify-center text-2xl group-hover:scale-110 transition-transform">
                {{ getSkillIcon(skill) }}
              </div>
              <span
                class="text-xs font-mono px-2 py-1 rounded border"
                :class="getTypeClass(skill.type)"
              >
                {{ getTypeName(skill.type) }}
              </span>
            </div>
            
            <!-- 内容 -->
            <h3 class="text-lg font-bold text-white mb-2 line-clamp-1">{{ skill.name || skill.nameEn }}</h3>
            <p class="text-sm text-dark-subtitle mb-4 line-clamp-2 leading-relaxed">{{ skill.summary || '暂无描述' }}</p>
            
            <!-- 标签 -->
            <div v-if="skill.tags && skill.tags.length > 0" class="flex flex-wrap gap-1 mb-3">
              <span
                v-for="tag in (skill.tags || []).slice(0, 3)"
                :key="tag"
                class="text-xs px-2 py-0.5 rounded bg-dark-border/50 text-dark-subtitle"
              >
                {{ tag }}
              </span>
            </div>
            
            <!-- 评分和查看次数 -->
            <div class="flex items-center justify-between text-xs text-dark-subtitle">
              <div class="flex items-center gap-1">
                <span class="text-yellow-400">★</span>
                <span>{{ skill.rating?.toFixed(1) || '4.5' }}</span>
              </div>
              <span>{{ skill.viewCount || 0 }} 次查看</span>
            </div>
          </div>
        </div>
        
        <!-- 分页 -->
        <div v-if="totalPages > 1" class="mt-12 flex items-center justify-center gap-2 flex-wrap">
          <!-- 上一页 -->
          <button
            @click="goToPage(currentPage - 1)"
            :disabled="currentPage === 1"
            class="px-4 py-2 rounded-lg border border-dark-border text-dark-subtitle hover:border-cyber-green hover:text-white transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
          >
            ← 上一页
          </button>
          
          <!-- 页码 -->
          <div class="flex items-center gap-1">
            <button
              v-for="page in Math.min(totalPages, 7)"
              :key="page"
              @click="goToPage(page)"
              class="w-10 h-10 rounded-lg text-sm font-medium transition-colors"
              :class="currentPage === page
                ? 'bg-cyber-green text-black'
                : 'border border-dark-border text-dark-subtitle hover:border-cyber-green hover:text-white'"
            >
              {{ page }}
            </button>
            <span v-if="totalPages > 7" class="px-2 text-dark-subtitle">...</span>
            <button
              v-if="totalPages > 7"
              @click="goToPage(totalPages)"
              class="w-10 h-10 rounded-lg text-sm font-medium transition-colors"
              :class="currentPage === totalPages
                ? 'bg-cyber-green text-black'
                : 'border border-dark-border text-dark-subtitle hover:border-cyber-green hover:text-white'"
            >
              {{ totalPages }}
            </button>
          </div>
          
          <!-- 下一页 -->
          <button
            @click="goToPage(currentPage + 1)"
            :disabled="currentPage === totalPages"
            class="px-4 py-2 rounded-lg border border-dark-border text-dark-subtitle hover:border-cyber-green hover:text-white transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
          >
            下一页 →
          </button>
          
          <!-- 页码信息 -->
          <span class="ml-4 text-sm text-dark-subtitle font-mono">
            第 {{ currentPage }} / {{ totalPages }} 页
          </span>
        </div>
      </template>
      
    </div>
  </div>
</template>
