<script setup lang="ts">
import { useThemeStore } from '@/stores/theme'

interface Props {
  blur?: 'sm' | 'md' | 'lg' | 'xl'
  padding?: 'sm' | 'md' | 'lg'
  rounded?: 'md' | 'lg' | 'xl' | '2xl'
}

const { blur, padding, rounded } = withDefaults(defineProps<Props>(), {
  blur: 'xl',
  padding: 'md',
  rounded: 'xl',
})

const themeStore = useThemeStore()

const blurClasses = {
  sm: 'backdrop-blur-sm',
  md: 'backdrop-blur-md',
  lg: 'backdrop-blur-lg',
  xl: 'backdrop-blur-xl',
}

const paddingClasses = {
  sm: 'p-4',
  md: 'p-6',
  lg: 'p-8',
}

const roundedClasses = {
  md: 'rounded-md',
  lg: 'rounded-lg',
  xl: 'rounded-xl',
  '2xl': 'rounded-2xl',
}
</script>

<template>
  <div
    class="border transition-colors"
    :class="[
      blurClasses[blur],
      paddingClasses[padding],
      roundedClasses[rounded],
      themeStore.isDark
        ? 'bg-dark-card/80 border-dark-border'
        : 'bg-light-card/80 border-light-border shadow-sm',
    ]"
  >
    <slot />
  </div>
</template>
