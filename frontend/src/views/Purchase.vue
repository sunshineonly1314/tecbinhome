<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useThemeStore } from '@/stores/theme'
import { siteConfig } from '@/config/site'

const themeStore = useThemeStore()
const loaded = ref(false)
const selectedPlan = ref('basic')

onMounted(() => {
  setTimeout(() => {
    loaded.value = true
  }, 100)
})

// 产品套餐
const plans = [
  {
    id: 'basic',
    name: '基础版',
    price: 99,
    originalPrice: 199,
    period: '年',
    description: '适合个人用户日常使用',
    features: [
      '无限次 AI 对话',
      '基础技能仓库',
      '7 天历史记录',
      '2 台设备绑定',
      '邮件支持',
    ],
    popular: true,
    badge: '限时特惠',
  },
  {
    id: 'professional',
    name: '专业版',
    price: 299,
    originalPrice: 499,
    period: '年',
    description: '适合专业开发者和小团队',
    features: [
      '基础版所有功能',
      '高级技能仓库',
      '30 天历史记录',
      '5 台设备绑定',
      '优先技术支持',
      '专属微信群',
    ],
    popular: false,
    badge: '推荐',
  },
  {
    id: 'enterprise',
    name: '企业版',
    price: null,
    originalPrice: null,
    period: '',
    description: '适合企业团队私有化部署',
    features: [
      '专业版所有功能',
      '私有化部署',
      '无限设备绑定',
      '飞书/钉钉集成',
      '定制化开发',
      '专属客户经理',
      '7x24 技术支持',
    ],
    popular: false,
    badge: '定制',
  },
]

// const selectedPlanData = computed(() => {
//   return plans.find(p => p.id === selectedPlan.value)
// })

function handlePurchase(planId: string) {
  if (planId === 'enterprise') {
    // 企业版联系客服
    window.open('https://work.weixin.qq.com/kfid/kfc3e3d9d8c7cf8e28e', '_blank')
  } else {
    // 跳转到闲鱼购买
    window.open(siteConfig.purchase.xianyu, '_blank')
  }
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
    
    <div class="relative max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
      <!-- 标题 -->
      <div 
        class="text-center mb-12 transition-all duration-700"
        :class="loaded ? 'opacity-100 translate-y-0' : 'opacity-0 translate-y-8'"
      >
        <h1 class="text-4xl lg:text-5xl font-bold mb-4">
          <span :class="themeStore.isDark ? 'text-white' : 'text-light-title'">选择适合你的</span>
          <span class="text-gradient-cyber">套餐</span>
        </h1>
        <p class="text-lg" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
          所有套餐均享受持续更新和技术支持
        </p>
      </div>
      
      <!-- 套餐卡片 -->
      <div class="grid md:grid-cols-3 gap-6 lg:gap-8">
        <div
          v-for="(plan, index) in plans"
          :key="plan.id"
          class="relative rounded-2xl border p-6 lg:p-8 transition-all duration-500 cursor-pointer group"
          :class="[
            loaded ? 'opacity-100 translate-y-0' : 'opacity-0 translate-y-8',
            selectedPlan === plan.id
              ? 'border-cyber-green shadow-brand-green scale-[1.02]'
              : themeStore.isDark
                ? 'border-dark-border bg-dark-card/50 hover:border-cyber-green/50'
                : 'border-light-border bg-white hover:border-cyber-green/50',
            plan.popular ? 'ring-2 ring-cyber-green/30' : ''
          ]"
          :style="{ transitionDelay: `${index * 100}ms` }"
          @click="selectedPlan = plan.id"
        >
          <!-- 徽章 -->
          <div 
            v-if="plan.badge"
            class="absolute -top-3 left-1/2 -translate-x-1/2 px-4 py-1 rounded-full text-sm font-semibold"
            :class="plan.popular ? 'bg-gradient-to-r from-amber-500 to-yellow-500 text-white' : 'bg-cyber-green/10 text-cyber-green border border-cyber-green/30'"
          >
            {{ plan.badge }}
          </div>
          
          <!-- 套餐信息 -->
          <div class="text-center mb-6">
            <h3 class="text-2xl font-bold mb-2" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">
              {{ plan.name }}
            </h3>
            <p class="text-sm mb-4" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
              {{ plan.description }}
            </p>
            
            <!-- 价格 -->
            <div v-if="plan.price" class="mb-2">
              <span class="text-4xl font-bold text-cyber-green">¥{{ plan.price }}</span>
              <span class="text-lg" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">/{{ plan.period }}</span>
            </div>
            <div v-if="plan.originalPrice" class="mb-4">
              <span class="text-sm line-through" :class="themeStore.isDark ? 'text-slate-500' : 'text-slate-400'">
                原价 ¥{{ plan.originalPrice }}
              </span>
              <span class="ml-2 text-sm font-semibold text-red-500">
                省 ¥{{ plan.originalPrice - plan.price }}
              </span>
            </div>
            <div v-else class="text-3xl font-bold text-cyber-blue mb-4">
              联系客服
            </div>
          </div>
          
          <!-- 功能列表 -->
          <ul class="space-y-3 mb-8">
            <li 
              v-for="feature in plan.features" 
              :key="feature"
              class="flex items-center gap-3 text-sm"
              :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'"
            >
              <svg class="w-5 h-5 text-cyber-green flex-shrink-0" fill="currentColor" viewBox="0 0 20 20">
                <path fill-rule="evenodd" d="M10 18a8 8 0 100-16 8 8 0 000 16zm3.707-9.293a1 1 0 00-1.414-1.414L9 10.586 7.707 9.293a1 1 0 00-1.414 1.414l2 2a1 1 0 001.414 0l4-4z" clip-rule="evenodd" />
              </svg>
              <span>{{ feature }}</span>
            </li>
          </ul>
          
          <!-- 购买按钮 -->
          <button
            @click.stop="handlePurchase(plan.id)"
            class="w-full py-3 rounded-xl font-semibold transition-all"
            :class="plan.popular 
              ? 'bg-cyber-green text-white hover:shadow-brand-green hover:scale-[1.02]'
              : 'border-2 border-cyber-green/50 text-cyber-green hover:bg-cyber-green/10'"
          >
            {{ plan.price ? '立即购买' : '联系客服' }}
          </button>
        </div>
      </div>
      
      <!-- 支付方式说明 -->
      <div 
        class="mt-12 text-center transition-all duration-700 delay-300"
        :class="loaded ? 'opacity-100 translate-y-0' : 'opacity-0 translate-y-8'"
      >
        <p class="text-sm mb-4" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
          支持微信/支付宝付款 · 购买后即时获取授权码
        </p>
        
        <!-- 信任徽章 -->
        <div class="flex flex-wrap justify-center gap-4">
          <span class="inline-flex items-center gap-2 px-4 py-2 rounded-full border text-sm"
                :class="themeStore.isDark ? 'border-dark-border text-dark-subtitle' : 'border-light-border text-light-subtitle'">
            <svg class="w-4 h-4 text-cyber-green" fill="currentColor" viewBox="0 0 20 20">
              <path fill-rule="evenodd" d="M2.166 4.999A11.954 11.954 0 0010 1.944 11.954 11.954 0 0017.834 5c.11.65.166 1.32.166 2.001 0 5.225-3.34 9.67-8 11.317C5.34 16.67 2 12.225 2 7c0-.682.057-1.35.166-2.001zm11.541 3.708a1 1 0 00-1.414-1.414L9 10.586 7.707 9.293a1 1 0 00-1.414 1.414l2 2a1 1 0 001.414 0l4-4z" clip-rule="evenodd" />
            </svg>
            安全支付
          </span>
          <span class="inline-flex items-center gap-2 px-4 py-2 rounded-full border text-sm"
                :class="themeStore.isDark ? 'border-dark-border text-dark-subtitle' : 'border-light-border text-light-subtitle'">
            <svg class="w-4 h-4 text-cyber-green" fill="currentColor" viewBox="0 0 20 20">
              <path fill-rule="evenodd" d="M10 18a8 8 0 100-16 8 8 0 000 16zm3.707-9.293a1 1 0 00-1.414-1.414L9 10.586 7.707 9.293a1 1 0 00-1.414 1.414l2 2a1 1 0 001.414 0l4-4z" clip-rule="evenodd" />
            </svg>
            即时发货
          </span>
          <span class="inline-flex items-center gap-2 px-4 py-2 rounded-full border text-sm"
                :class="themeStore.isDark ? 'border-dark-border text-dark-subtitle' : 'border-light-border text-light-subtitle'">
            <svg class="w-4 h-4 text-cyber-green" fill="currentColor" viewBox="0 0 20 20">
              <path d="M2 3a1 1 0 011-1h2.153a1 1 0 01.986.836l.74 4.435a1 1 0 01-.54 1.06l-1.548.773a11.037 11.037 0 006.105 6.105l.774-1.548a1 1 0 011.059-.54l4.435.74a1 1 0 01.836.986V17a1 1 0 01-1 1h-2C7.82 18 2 12.18 2 5V3z" />
            </svg>
            售后保障
          </span>
        </div>
      </div>
      
      <!-- 常见问题 -->
      <div 
        class="mt-16 transition-all duration-700 delay-500"
        :class="loaded ? 'opacity-100 translate-y-0' : 'opacity-0 translate-y-8'"
      >
        <h2 class="text-2xl font-bold text-center mb-8" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">
          常见问题
        </h2>
        <div class="grid md:grid-cols-2 gap-6">
          <div 
            class="p-6 rounded-xl border"
            :class="themeStore.isDark ? 'border-dark-border bg-dark-card/50' : 'border-light-border bg-white'"
          >
            <h3 class="font-semibold mb-2" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">
              授权码可以换设备使用吗？
            </h3>
            <p class="text-sm" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
              可以。每个授权码支持绑定多台设备，您可以在个人中心管理已绑定的设备，解绑后可换绑新设备（24小时冷却期）。
            </p>
          </div>
          <div 
            class="p-6 rounded-xl border"
            :class="themeStore.isDark ? 'border-dark-border bg-dark-card/50' : 'border-light-border bg-white'"
          >
            <h3 class="font-semibold mb-2" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">
              购买后如何使用？
            </h3>
            <p class="text-sm" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
              购买成功后您会收到授权码，在客户端输入授权码即可激活使用。详细步骤请查看安装教程。
            </p>
          </div>
          <div 
            class="p-6 rounded-xl border"
            :class="themeStore.isDark ? 'border-dark-border bg-dark-card/50' : 'border-light-border bg-white'"
          >
            <h3 class="font-semibold mb-2" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">
              支持退款吗？
            </h3>
            <p class="text-sm" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
              数字产品一经激活不支持退款，购买前请确认您的设备满足使用要求。如有疑问可先联系客服咨询。
            </p>
          </div>
          <div 
            class="p-6 rounded-xl border"
            :class="themeStore.isDark ? 'border-dark-border bg-dark-card/50' : 'border-light-border bg-white'"
          >
            <h3 class="font-semibold mb-2" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">
              到期后怎么办？
            </h3>
            <p class="text-sm" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
              到期前 30 天会有续费提醒，您可以选择续费延长有效期。续费价格与新购一致，支持叠加有效期。
            </p>
          </div>
        </div>
      </div>
      
      <!-- 联系方式 -->
      <div 
        class="mt-12 text-center"
        :class="loaded ? 'opacity-100' : 'opacity-0'"
      >
        <p class="text-sm" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
          还有其他问题？
          <RouterLink to="/" class="text-cyber-green hover:underline ml-1">扫码加入用户群咨询</RouterLink>
        </p>
      </div>
    </div>
  </div>
</template>
