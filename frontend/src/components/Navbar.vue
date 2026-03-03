<script setup lang="ts">
import { ref, onMounted, onUnmounted } from 'vue'
// import { useRouter } from 'vue-router'  // 登录功能暂时隐藏
import { useThemeStore } from '@/stores/theme'
// import { useUserStore } from '@/stores/user'  // 登录功能暂时隐藏
import { siteConfig } from '@/config/site'
import ThemeToggle from './ThemeToggle.vue'

// const router = useRouter()  // 登录功能暂时隐藏
const themeStore = useThemeStore()
// const userStore = useUserStore()  // 登录功能暂时隐藏

// const showUserMenu = ref(false)  // 登录功能暂时隐藏
const showMobileMenu = ref(false)
const scrolled = ref(false)

const navLinks = [
  { name: '首页', path: '/' },
  { name: '教程', path: '/tutorial' },
  { name: '技能', path: '/skills' },
]

// 滚动监听
function handleScroll() {
  scrolled.value = window.scrollY > 20
}

onMounted(() => {
  window.addEventListener('scroll', handleScroll)
})

onUnmounted(() => {
  window.removeEventListener('scroll', handleScroll)
})

// 登录功能暂时隐藏 - 后期恢复时取消注释
// function handleLogin() {
//   router.push('/login')
// }

// function handleLogout() {
//   userStore.logout()
//   showUserMenu.value = false
//   router.push('/')
// }

// function goToProfile() {
//   showUserMenu.value = false
//   router.push('/profile')
// }

// 点击外部关闭菜单 - 登录功能暂时隐藏
// function handleClickOutside(event: MouseEvent) {
//   const target = event.target as HTMLElement
//   if (!target.closest('.user-menu-container')) {
//     showUserMenu.value = false
//   }
// }
</script>

<template>
  <header
    class="fixed top-0 left-0 right-0 z-50 transition-all duration-300 backdrop-blur-xl border-b"
    :class="themeStore.isDark
      ? (scrolled ? 'bg-dark-bg/90 border-dark-border' : 'bg-dark-bg/80 border-dark-border/50')
      : (scrolled ? 'bg-light-bg/95 border-light-border' : 'bg-light-bg/90 border-light-border/50')"
  >
    <nav class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
      <div class="flex items-center justify-between h-16">
        <!-- Logo -->
        <RouterLink to="/" class="flex items-center gap-3 group">
          <div class="w-10 h-10 rounded-xl bg-gradient-to-br from-cyber-green to-cyber-blue flex items-center justify-center transition-all group-hover:shadow-brand-green">
            <span class="text-white font-bold text-lg">T</span>
          </div>
          <span class="font-bold text-lg tracking-tight hidden sm:block">
            <span :class="themeStore.isDark ? 'text-white' : 'text-light-title'">Tecbin</span><span class="text-cyber-green">AI</span>
          </span>
        </RouterLink>
        
        <!-- 导航链接 - 桌面 -->
        <div class="hidden md:flex items-center gap-1">
          <RouterLink
            v-for="link in navLinks"
            :key="link.path"
            :to="link.path"
            class="px-5 py-2 text-[15px] font-semibold tracking-wide transition-all rounded-lg"
            :class="$route.path === link.path
              ? 'text-cyber-green bg-cyber-green/10'
              : themeStore.isDark ? 'text-dark-subtitle hover:text-white hover:bg-dark-border/50' : 'text-light-subtitle hover:text-light-title hover:bg-light-border/50'"
          >
            {{ link.name }}
          </RouterLink>
        </div>
        
        <!-- 右侧操作区 -->
        <div class="flex items-center gap-3">
          <!-- GitHub -->
          <a
            :href="siteConfig.social.github"
            target="_blank"
            rel="noopener noreferrer"
            class="p-2 rounded-lg transition-colors"
            :class="themeStore.isDark ? 'text-dark-subtitle hover:text-white hover:bg-dark-border/50' : 'text-light-subtitle hover:text-light-title hover:bg-light-border/50'"
            aria-label="GitHub"
          >
            <svg class="w-5 h-5" fill="currentColor" viewBox="0 0 24 24">
              <path
                fill-rule="evenodd"
                d="M12 2C6.477 2 2 6.484 2 12.017c0 4.425 2.865 8.18 6.839 9.504.5.092.682-.217.682-.483 0-.237-.008-.868-.013-1.703-2.782.605-3.369-1.343-3.369-1.343-.454-1.158-1.11-1.466-1.11-1.466-.908-.62.069-.608.069-.608 1.003.07 1.531 1.032 1.531 1.032.892 1.53 2.341 1.088 2.91.832.092-.647.35-1.088.636-1.338-2.22-.253-4.555-1.113-4.555-4.951 0-1.093.39-1.988 1.029-2.688-.103-.253-.446-1.272.098-2.65 0 0 .84-.27 2.75 1.026A9.564 9.564 0 0112 6.844c.85.004 1.705.115 2.504.337 1.909-1.296 2.747-1.027 2.747-1.027.546 1.379.202 2.398.1 2.651.64.7 1.028 1.595 1.028 2.688 0 3.848-2.339 4.695-4.566 4.943.359.309.678.92.678 1.855 0 1.338-.012 2.419-.012 2.747 0 .268.18.58.688.482A10.019 10.019 0 0022 12.017C22 6.484 17.522 2 12 2z"
                clip-rule="evenodd"
              />
            </svg>
          </a>
          
          <!-- 主题切换 -->
          <ThemeToggle />
          
          <!-- 
            ============================================
            用户登录/注册功能暂时隐藏 - 后期恢复
            ============================================
          -->
          <!-- 用户区域 (暂时隐藏)
          <div v-if="userStore.isLoggedIn" class="relative user-menu-container">
            <button
              @click.stop="showUserMenu = !showUserMenu"
              class="flex items-center gap-2 px-3 py-1.5 rounded-lg border hover:border-cyber-green/50 transition-all"
              :class="themeStore.isDark ? 'border-dark-border' : 'border-light-border'"
            >
              <div class="w-6 h-6 rounded overflow-hidden">
                <img
                  :src="userStore.user?.avatar || '/images/default-avatar.png'"
                  :alt="userStore.user?.nickname"
                  class="w-full h-full object-cover"
                />
              </div>
              <span class="text-xs font-mono hidden sm:block" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
                {{ userStore.user?.nickname || userStore.user?.username }}
              </span>
              <svg class="w-4 h-4 transition-transform" :class="[themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle', showUserMenu ? 'rotate-180' : '']" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 9l-7 7-7-7"/>
              </svg>
            </button>
            
            <Transition
              enter-active-class="transition ease-out duration-100"
              enter-from-class="transform opacity-0 scale-95"
              enter-to-class="transform opacity-100 scale-100"
              leave-active-class="transition ease-in duration-75"
              leave-from-class="transform opacity-100 scale-100"
              leave-to-class="transform opacity-0 scale-95"
            >
              <div
                v-if="showUserMenu"
                class="absolute right-0 mt-2 w-56 rounded-xl border shadow-xl overflow-hidden"
                :class="themeStore.isDark ? 'border-dark-border bg-dark-card' : 'border-light-border bg-light-card'"
              >
                <div class="px-4 py-3 border-b" :class="themeStore.isDark ? 'border-dark-border' : 'border-light-border'">
                  <p class="text-sm font-medium truncate" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">{{ userStore.user?.nickname }}</p>
                  <p class="text-xs" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">@{{ userStore.user?.username }}</p>
                </div>
                <div class="py-1">
                  <button
                    @click="goToProfile"
                    class="w-full px-4 py-2.5 text-left text-[15px] font-medium hover:text-cyber-green hover:bg-cyber-green/5 transition-colors flex items-center gap-3"
                    :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'"
                  >
                    <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                      <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z"/>
                    </svg>
                    个人中心
                  </button>
                  <button
                    @click="handleLogout"
                    class="w-full px-4 py-2.5 text-left text-[15px] font-medium hover:text-cyber-red hover:bg-cyber-red/5 transition-colors flex items-center gap-3"
                    :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'"
                  >
                    <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                      <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M17 16l4-4m0 0l-4-4m4 4H7m6 4v1a3 3 0 01-3 3H6a3 3 0 01-3-3V7a3 3 0 013-3h4a3 3 0 013 3v1"/>
                    </svg>
                    退出登录
                  </button>
                </div>
              </div>
            </Transition>
          </div>
          -->
          
          <!-- 登录按钮 (暂时隐藏)
          <button
            v-else
            @click="handleLogin"
            class="px-5 py-2 rounded-xl bg-cyber-green text-white text-[15px] font-semibold hover:bg-cyber-green/90 hover:shadow-brand-green transition-all"
          >
            登录
          </button>
          -->
          
          <!-- 移动端菜单按钮 -->
          <button
            @click="showMobileMenu = !showMobileMenu"
            class="md:hidden p-2 rounded-lg text-dark-subtitle hover:text-white hover:bg-dark-border/50 transition-colors"
          >
            <svg v-if="!showMobileMenu" class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4 6h16M4 12h16M4 18h16"/>
            </svg>
            <svg v-else class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"/>
            </svg>
          </button>
        </div>
      </div>
      
      <!-- 移动端菜单 -->
      <Transition
        enter-active-class="transition ease-out duration-200"
        enter-from-class="opacity-0 -translate-y-2"
        enter-to-class="opacity-100 translate-y-0"
        leave-active-class="transition ease-in duration-150"
        leave-from-class="opacity-100 translate-y-0"
        leave-to-class="opacity-0 -translate-y-2"
      >
        <div
          v-if="showMobileMenu"
          class="md:hidden py-4 border-t border-dark-border"
        >
          <div class="space-y-1">
            <RouterLink
              v-for="link in navLinks"
              :key="link.path"
              :to="link.path"
              class="block px-4 py-3 text-base font-semibold tracking-wide rounded-lg transition-colors"
              :class="$route.path === link.path
                ? 'text-cyber-green bg-cyber-green/10'
                : 'text-dark-subtitle hover:text-white hover:bg-dark-border/50'"
              @click="showMobileMenu = false"
            >
              {{ link.name }}
            </RouterLink>
          </div>
        </div>
      </Transition>
    </nav>
  </header>
  
  <!-- 占位，防止内容被导航栏遮挡 -->
  <div class="h-16" />
</template>
