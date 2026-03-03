<script setup lang="ts">
import { ref, onMounted, onUnmounted } from 'vue'

interface Props {
  icon?: string
  title?: string
  description?: string
  size?: 'sm' | 'md' | 'lg'
  hoverable?: boolean
}

const props = withDefaults(defineProps<Props>(), {
  size: 'md',
  hoverable: true,
})

const cardRef = ref<HTMLElement | null>(null)

function handleMouseMove(e: MouseEvent) {
  if (!cardRef.value || !props.hoverable) return
  
  const rect = cardRef.value.getBoundingClientRect()
  const x = e.clientX - rect.left
  const y = e.clientY - rect.top
  
  cardRef.value.style.setProperty('--mouse-x', `${x}px`)
  cardRef.value.style.setProperty('--mouse-y', `${y}px`)
}

onMounted(() => {
  if (cardRef.value && props.hoverable) {
    cardRef.value.addEventListener('mousemove', handleMouseMove)
  }
})

onUnmounted(() => {
  if (cardRef.value && props.hoverable) {
    cardRef.value.removeEventListener('mousemove', handleMouseMove)
  }
})
</script>

<template>
  <div
    ref="cardRef"
    class="cyber-card group"
    :class="{
      'p-4': size === 'sm',
      'p-6': size === 'md',
      'p-8': size === 'lg',
    }"
  >
    <!-- 顶部光线效果 - 更柔和 -->
    <div
      class="absolute inset-0 rounded-2xl pointer-events-none"
      style="background: radial-gradient(600px circle at var(--mouse-x, 50%) var(--mouse-y, 50%), rgba(16, 185, 129, 0.06), transparent 40%); opacity: 0; transition: opacity 0.3s;"
      :class="{ 'group-hover:opacity-100': hoverable }"
    />
    
    <div class="relative z-10">
      <!-- 图标 -->
      <div v-if="icon" class="mb-4">
        <div class="w-12 h-12 rounded-xl bg-cyber-green/10 border border-cyber-green/20 flex items-center justify-center text-2xl group-hover:scale-105 group-hover:bg-cyber-green/15 transition-all">
          {{ icon }}
        </div>
      </div>
      
      <!-- 标题 -->
      <h3 v-if="title" class="text-xl font-bold mb-3 group-hover:text-cyber-green transition-colors dark:text-white text-slate-800">
        {{ title }}
      </h3>
      
      <!-- 描述 -->
      <p v-if="description" class="text-[15px] leading-relaxed font-medium dark:text-dark-subtitle text-light-subtitle">
        {{ description }}
      </p>
      
      <!-- 插槽内容 -->
      <slot />
    </div>
  </div>
</template>
