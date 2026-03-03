import { defineStore } from 'pinia'
import { ref } from 'vue'

export const useThemeStore = defineStore('theme', () => {
  // 状态
  const isDark = ref(true)
  
  // 初始化主题
  function initTheme() {
    // 优先读取本地存储
    const savedTheme = localStorage.getItem('theme')
    if (savedTheme) {
      isDark.value = savedTheme === 'dark'
    } else {
      // 默认深色模式（赛博朋克风格）
      isDark.value = true
    }
    applyTheme()
  }
  
  // 切换主题
  function toggleTheme() {
    isDark.value = !isDark.value
    applyTheme()
    localStorage.setItem('theme', isDark.value ? 'dark' : 'light')
  }
  
  // 设置主题
  function setTheme(dark: boolean) {
    isDark.value = dark
    applyTheme()
    localStorage.setItem('theme', isDark.value ? 'dark' : 'light')
  }
  
  // 应用主题到 DOM
  function applyTheme() {
    const html = document.documentElement
    if (isDark.value) {
      html.classList.remove('light')
      html.classList.add('dark')
    } else {
      html.classList.remove('dark')
      html.classList.add('light')
    }
  }
  
  // 监听系统主题变化
  if (typeof window !== 'undefined') {
    window.matchMedia('(prefers-color-scheme: dark)').addEventListener('change', (e) => {
      // 只有在没有手动设置主题时才跟随系统
      if (!localStorage.getItem('theme')) {
        isDark.value = e.matches
        applyTheme()
      }
    })
  }
  
  return {
    isDark,
    initTheme,
    toggleTheme,
    setTheme,
  }
})
