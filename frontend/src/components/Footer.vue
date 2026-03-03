<script setup lang="ts">
import { siteConfig } from '@/config/site'
import { useThemeStore } from '@/stores/theme'

const themeStore = useThemeStore()
const currentYear = new Date().getFullYear()
</script>

<template>
  <footer
    class="border-t backdrop-blur-xl transition-colors duration-300"
    :class="themeStore.isDark ? 'border-dark-border bg-dark-bg/50' : 'border-light-border bg-light-bg/80'"
  >
    <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-12">
      <div class="grid grid-cols-1 md:grid-cols-4 gap-8">
        <!-- 品牌信息 -->
        <div class="md:col-span-2">
          <RouterLink to="/" class="flex items-center gap-3 mb-4">
            <div class="w-10 h-10 rounded-xl bg-gradient-to-br from-cyber-green to-cyber-blue flex items-center justify-center">
              <span class="text-white font-bold text-lg">T</span>
            </div>
            <span class="font-bold text-lg tracking-tight">
              <span :class="themeStore.isDark ? 'text-white' : 'text-light-title'">Tecbin</span><span class="text-cyber-green">AI</span>
            </span>
          </RouterLink>
          <p class="text-base font-medium mb-4" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
            {{ siteConfig.brand.slogan }}
          </p>
          <p class="text-sm" :class="themeStore.isDark ? 'text-dark-subtitle/70' : 'text-light-subtitle/70'">
            {{ siteConfig.brand.subSlogan }}
          </p>
        </div>
        
        <!-- 快速链接 -->
        <div>
          <h3 class="text-base font-bold mb-4" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">导航</h3>
          <ul class="space-y-3 text-[15px]">
            <li>
              <RouterLink to="/" class="transition-colors hover:text-cyber-green font-medium" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
                首页
              </RouterLink>
            </li>
            <li>
              <RouterLink to="/tutorial" class="transition-colors hover:text-cyber-green font-medium" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
                使用教程
              </RouterLink>
            </li>
            <li>
              <RouterLink to="/skills" class="transition-colors hover:text-cyber-green font-medium" :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'">
                技能仓库
              </RouterLink>
            </li>
            <li>
              <a
                :href="siteConfig.social.github"
                target="_blank"
                rel="noopener noreferrer"
                class="transition-colors hover:text-cyber-green font-medium"
                :class="themeStore.isDark ? 'text-dark-subtitle' : 'text-light-subtitle'"
              >
                GitHub
              </a>
            </li>
          </ul>
        </div>
        
        <!-- 联系方式 -->
        <div>
          <h3 class="text-base font-bold mb-4" :class="themeStore.isDark ? 'text-white' : 'text-light-title'">关注我们</h3>
          <div class="flex gap-3">
            <a
              :href="siteConfig.social.douyin"
              target="_blank"
              rel="noopener noreferrer"
              class="w-10 h-10 rounded-xl border flex items-center justify-center transition-all hover:border-cyber-green/50 hover:bg-cyber-green/5"
              :class="themeStore.isDark ? 'border-dark-border text-dark-subtitle hover:text-cyber-green' : 'border-light-border text-light-subtitle hover:text-cyber-green'"
              title="抖音"
            >
              <svg class="w-5 h-5" viewBox="0 0 24 24" fill="currentColor">
                <path d="M12.525.02c1.31-.02 2.61-.01 3.91-.02.08 1.53.63 3.09 1.75 4.17 1.12 1.11 2.7 1.62 4.24 1.79v4.03c-1.44-.05-2.89-.35-4.2-.97-.57-.26-1.1-.59-1.62-.93-.01 2.92.01 5.84-.02 8.75-.08 1.4-.54 2.79-1.35 3.94-1.31 1.92-3.58 3.17-5.91 3.21-1.43.08-2.86-.31-4.08-1.03-2.02-1.19-3.44-3.37-3.65-5.71-.02-.5-.03-1-.01-1.49.18-1.9 1.12-3.72 2.58-4.96 1.66-1.44 3.98-2.13 6.15-1.72.02 1.48-.04 2.96-.04 4.44-.99-.32-2.15-.23-3.02.37-.63.41-1.11 1.04-1.36 1.75-.21.51-.15 1.07-.14 1.61.24 1.64 1.82 3.02 3.5 2.87 1.12-.01 2.19-.66 2.77-1.61.19-.33.4-.67.41-1.06.1-1.79.06-3.57.07-5.36.01-4.03-.01-8.05.02-12.07z"/>
              </svg>
            </a>
            <a
              :href="siteConfig.social.bilibili"
              target="_blank"
              rel="noopener noreferrer"
              class="w-10 h-10 rounded-xl border flex items-center justify-center transition-all hover:border-cyber-blue/50 hover:bg-cyber-blue/5"
              :class="themeStore.isDark ? 'border-dark-border text-dark-subtitle hover:text-cyber-blue' : 'border-light-border text-light-subtitle hover:text-cyber-blue'"
              title="Bilibili"
            >
              <svg class="w-5 h-5" viewBox="0 0 24 24" fill="currentColor">
                <path d="M17.813 4.653h.854c1.51.054 2.769.578 3.773 1.574 1.004.995 1.524 2.249 1.56 3.76v7.36c-.036 1.51-.556 2.769-1.56 3.773s-2.262 1.524-3.773 1.56H5.333c-1.51-.036-2.769-.556-3.773-1.56S.036 18.858 0 17.347v-7.36c.036-1.511.556-2.765 1.56-3.76 1.004-.996 2.262-1.52 3.773-1.574h.774l-1.174-1.12a1.234 1.234 0 0 1-.373-.906c0-.356.124-.659.373-.907l.027-.027c.267-.249.573-.373.92-.373.347 0 .653.124.92.373L9.653 4.44c.071.071.134.142.187.213h4.267a.836.836 0 0 1 .16-.213l2.853-2.747c.267-.249.573-.373.92-.373.347 0 .662.151.929.4.267.249.391.551.391.907 0 .355-.124.657-.373.906zM5.333 7.24c-.746.018-1.373.276-1.88.773-.506.498-.769 1.13-.786 1.894v7.52c.017.764.28 1.395.786 1.893.507.498 1.134.756 1.88.773h13.334c.746-.017 1.373-.275 1.88-.773.506-.498.769-1.129.786-1.893v-7.52c-.017-.765-.28-1.396-.786-1.894-.507-.497-1.134-.755-1.88-.773zM8 11.107c.373 0 .684.124.933.373.25.249.383.569.4.96v1.173c-.017.391-.15.711-.4.96-.249.25-.56.374-.933.374s-.684-.125-.933-.374c-.25-.249-.383-.569-.4-.96V12.44c0-.373.129-.689.386-.947.258-.257.574-.386.947-.386zm8 0c.373 0 .684.124.933.373.25.249.383.569.4.96v1.173c-.017.391-.15.711-.4.96-.249.25-.56.374-.933.374s-.684-.125-.933-.374c-.25-.249-.383-.569-.4-.96V12.44c.017-.391.15-.711.4-.96.249-.249.56-.373.933-.373z"/>
              </svg>
            </a>
            <a
              :href="siteConfig.social.xiaohongshu"
              target="_blank"
              rel="noopener noreferrer"
              class="w-10 h-10 rounded-xl border flex items-center justify-center transition-all hover:border-cyber-red/50 hover:bg-cyber-red/5"
              :class="themeStore.isDark ? 'border-dark-border text-dark-subtitle hover:text-cyber-red' : 'border-light-border text-light-subtitle hover:text-cyber-red'"
              title="小红书"
            >
              <svg class="w-5 h-5" viewBox="0 0 24 24" fill="currentColor">
                <path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/>
              </svg>
            </a>
          </div>
        </div>
      </div>
      
      <!-- 底部声明 -->
      <div class="mt-12 pt-8 border-t" :class="themeStore.isDark ? 'border-dark-border' : 'border-light-border'">
        <div class="flex flex-col md:flex-row items-center justify-between gap-4 text-sm font-medium" :class="themeStore.isDark ? 'text-dark-subtitle/70' : 'text-light-subtitle/70'">
          <p>© {{ currentYear }} TecbinAI. All rights reserved.</p>
          <div class="flex items-center gap-4">
            <span class="flex items-center gap-2">
              <span class="w-2 h-2 rounded-full bg-cyber-green" />
              服务正常运行
            </span>
            <span>v2.3.1</span>
          </div>
        </div>
      </div>
    </div>
  </footer>
</template>
