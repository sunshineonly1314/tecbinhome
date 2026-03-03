<script setup lang="ts">
import { ref, onMounted, onUnmounted } from 'vue'

interface Props {
  lines?: string[]
  autoPlay?: boolean
  typingSpeed?: number
}

const props = withDefaults(defineProps<Props>(), {
  lines: () => [
    '// ClawdbotCN - 为中国用户深度优化',
    '',
    'import { Assistant } from "@clawdbot/cn";',
    '',
    'const ai = new Assistant({',
    '  model: "deepseek-v3",',
    '  language: "zh-CN"',
    '});',
    '',
    '// 连接国产大模型',
    'ai.addProvider("deepseek");',
    'ai.addProvider("qwen");',
    'ai.addProvider("doubao");',
    '',
    '// 启动助手',
    'await ai.start();',
    '',
    '✓ 助手已就绪',
    '✓ 支持 7+ 国产模型',
    '✓ 飞书/钉钉已对接',
    '',
    '欢迎使用 ClawdbotCN！',
  ],
  autoPlay: true,
  typingSpeed: 50,
})

const displayedLines = ref<string[]>([])
const currentLineIndex = ref(0)
const currentCharIndex = ref(0)
const isTyping = ref(false)

let typingInterval: ReturnType<typeof setInterval> | null = null

function startTyping() {
  if (isTyping.value) return
  isTyping.value = true
  
  typingInterval = setInterval(() => {
    if (currentLineIndex.value >= props.lines.length) {
      // 循环播放
      setTimeout(() => {
        displayedLines.value = []
        currentLineIndex.value = 0
        currentCharIndex.value = 0
      }, 3000)
      return
    }
    
    const currentLine = props.lines[currentLineIndex.value]
    
    if (currentCharIndex.value < currentLine.length) {
      // 继续输入当前行
      if (currentCharIndex.value === 0) {
        displayedLines.value.push('')
      }
      displayedLines.value[displayedLines.value.length - 1] = currentLine.slice(0, currentCharIndex.value + 1)
      currentCharIndex.value++
    } else {
      // 当前行输入完成，移动到下一行
      currentLineIndex.value++
      currentCharIndex.value = 0
    }
  }, props.typingSpeed)
}

function stopTyping() {
  if (typingInterval) {
    clearInterval(typingInterval)
    typingInterval = null
  }
  isTyping.value = false
}

onMounted(() => {
  if (props.autoPlay) {
    startTyping()
  }
})

onUnmounted(() => {
  stopTyping()
})

function getLineClass(line: string): string {
  if (line.startsWith('✓')) return 'text-cyber-green'
  if (line.startsWith('欢迎')) return 'text-cyber-green font-medium'
  if (line.startsWith('//')) return 'text-slate-500'
  if (line.startsWith('import') || line.startsWith('const') || line.startsWith('await')) return 'text-cyber-blue'
  if (line.includes('model:') || line.includes('language:')) return 'text-cyber-purple'
  if (line.startsWith('ai.')) return 'text-amber-400'
  return 'text-slate-400'
}

</script>

<template>
  <div class="terminal relative group">
    <!-- 光晕效果 - 更柔和 -->
    <div class="absolute -inset-1 bg-gradient-to-r from-cyber-green/10 to-cyber-blue/10 rounded-2xl blur opacity-0 group-hover:opacity-100 transition-opacity duration-500" />
    
    <div class="relative">
      <!-- 终端头部 - IDE 风格 -->
      <div class="terminal-header flex items-center justify-between">
        <div class="flex items-center gap-2">
          <span class="terminal-dot red" />
          <span class="terminal-dot yellow" />
          <span class="terminal-dot green" />
        </div>
        <span class="text-xs text-slate-500">demo.ts — ClawdbotCN</span>
      </div>
      
      <!-- 终端内容 -->
      <div class="terminal-body scrollbar-cyber h-80 overflow-auto">
        <div
          v-for="(line, index) in displayedLines"
          :key="index"
          class="flex items-start gap-4 mb-0.5"
        >
          <span class="text-slate-600 text-xs font-mono select-none w-6 text-right">{{ index + 1 }}</span>
          <span
            class="font-mono text-sm leading-relaxed"
            :class="getLineClass(line)"
          >
            {{ line || '&nbsp;' }}<span v-if="index === displayedLines.length - 1" class="text-cyber-green animate-blink">|</span>
          </span>
        </div>
      </div>
      
      <!-- 终端底部状态栏 - 更友好 -->
      <div class="flex items-center justify-between px-4 py-2 border-t border-slate-800 text-xs text-slate-500">
        <div class="flex items-center gap-4">
          <span class="flex items-center gap-1.5">
            <span class="w-2 h-2 rounded-full bg-cyber-green" />
            <span>TypeScript</span>
          </span>
          <span>UTF-8</span>
        </div>
        <span>Ln {{ displayedLines.length }}, Col 1</span>
      </div>
    </div>
  </div>
</template>
