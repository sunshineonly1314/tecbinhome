import { createApp } from 'vue'
import { createPinia } from 'pinia'
import App from './App.vue'
import router from './router'
import './styles/globals.css'

const app = createApp(App)

// 状态管理
const pinia = createPinia()
app.use(pinia)

// 路由
app.use(router)

// 初始化用户状态（必须在 pinia 安装后导入）
import { useUserStore } from '@/stores/user'
const userStore = useUserStore()
userStore.init()

// 挂载
app.mount('#app')
