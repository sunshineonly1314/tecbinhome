/** @type {import('tailwindcss').Config} */
export default {
  content: [
    "./index.html",
    "./src/**/*.{vue,js,ts,jsx,tsx}",
  ],
  darkMode: 'class',
  theme: {
    extend: {
      colors: {
        // 暗色模式 - 专业深色（从纯黑改为深海蓝灰，更专业可信）
        dark: {
          bg: '#0a0f14',          // 深海蓝灰，比纯黑更专业
          card: '#111921',         // 卡片背景带蓝调
          border: '#1e2a36',       // 边框更柔和
          title: '#F8FAFC',        // 略带暖白
          subtitle: '#94A3B8',     // slate-400，提高对比度
        },
        // 亮色模式
        light: {
          bg: '#F8FAFC',          // 更柔和的白
          card: '#FFFFFF',
          border: '#E2E8F0',       // slate-200
          title: '#0F172A',        // slate-900
          subtitle: '#64748B',     // slate-500
        },
        // 品牌色 - 专业翡翠绿（去掉霓虹感，更自然可信）
        cyber: {
          green: '#10B981',        // Emerald-500，自然翡翠绿
          blue: '#3B82F6',         // Blue-500，稳重蓝
          purple: '#8B5CF6',       // Violet-500，柔和紫
          red: '#EF4444',          // Red-500，标准红
          yellow: '#F59E0B',       // Amber-500，温暖黄
          orange: '#F97316',       // Orange-500，活力橙
        },
        // 品牌色 (兼容旧代码)
        brand: {
          primary: '#10B981',
          secondary: '#3B82F6',
          accent: '#8B5CF6',
        },
      },
      fontFamily: {
        sans: ['Inter', 'system-ui', '-apple-system', 'PingFang SC', 'Microsoft YaHei', 'sans-serif'],
        mono: ['JetBrains Mono', 'ui-monospace', 'Fira Code', 'Consolas', 'Monaco', 'monospace'],
        // 中文优化字体栈
        chinese: ['"PingFang SC"', '"Microsoft YaHei"', '"Noto Sans SC"', '"Source Han Sans SC"', 'system-ui', 'sans-serif'],
      },
      fontSize: {
        // 中文专用字号 - 适当放大以提升可读性
        'cn-xs': ['0.8125rem', { lineHeight: '1.5', letterSpacing: '0.02em' }],     // 13px
        'cn-sm': ['0.9375rem', { lineHeight: '1.6', letterSpacing: '0.02em' }],     // 15px
        'cn-base': ['1.0625rem', { lineHeight: '1.7', letterSpacing: '0.02em' }],   // 17px
        'cn-lg': ['1.1875rem', { lineHeight: '1.6', letterSpacing: '0.01em' }],     // 19px
        'cn-xl': ['1.375rem', { lineHeight: '1.5', letterSpacing: '0.01em' }],      // 22px
        'cn-2xl': ['1.625rem', { lineHeight: '1.4', letterSpacing: '0' }],          // 26px
        'cn-3xl': ['2rem', { lineHeight: '1.35', letterSpacing: '-0.01em' }],       // 32px
        'cn-4xl': ['2.5rem', { lineHeight: '1.25', letterSpacing: '-0.02em' }],     // 40px
      },
      animation: {
        'glow': 'glow 2s ease-in-out infinite alternate',
        'glow-green': 'glow-green 2s ease-in-out infinite alternate',
        'float': 'float 3s ease-in-out infinite',
        'typing': 'typing 3.5s steps(40, end)',
        'pulse-slow': 'pulse 3s cubic-bezier(0.4, 0, 0.6, 1) infinite',
        'flicker': 'flicker 0.15s infinite',
        'scan': 'scan 4s ease-in-out infinite',
        'blink': 'blink 1s step-end infinite',
      },
      keyframes: {
        glow: {
          '0%': { boxShadow: '0 4px 20px rgba(16, 185, 129, 0.2)' },
          '100%': { boxShadow: '0 4px 30px rgba(59, 130, 246, 0.3)' },
        },
        'glow-green': {
          '0%': { boxShadow: '0 4px 14px rgba(16, 185, 129, 0.2)' },
          '100%': { boxShadow: '0 4px 20px rgba(16, 185, 129, 0.35)' },
        },
        float: {
          '0%, 100%': { transform: 'translateY(0px)' },
          '50%': { transform: 'translateY(-10px)' },
        },
        typing: {
          'from': { width: '0' },
          'to': { width: '100%' },
        },
        flicker: {
          '0%, 19.999%, 22%, 62.999%, 64%, 64.999%, 70%, 100%': { opacity: '0.99' },
          '20%, 21.999%, 63%, 63.999%, 65%, 69.999%': { opacity: '0.4' },
        },
        scan: {
          '0%': { backgroundPosition: '0% -100%' },
          '50%': { backgroundPosition: '0% 100%' },
          '100%': { backgroundPosition: '0% -100%' },
        },
        blink: {
          '0%, 100%': { opacity: '1' },
          '50%': { opacity: '0' },
        },
      },
      backdropBlur: {
        xs: '2px',
      },
      boxShadow: {
        // 柔和的品牌阴影（去掉刺眼的霓虹发光）
        'brand-green': '0 4px 14px 0 rgba(16, 185, 129, 0.25)',
        'brand-blue': '0 4px 14px 0 rgba(59, 130, 246, 0.25)',
        'brand-purple': '0 4px 14px 0 rgba(139, 92, 246, 0.25)',
        // 保留旧名称兼容
        'neon-green': '0 4px 14px 0 rgba(16, 185, 129, 0.3)',
        'neon-blue': '0 4px 14px 0 rgba(59, 130, 246, 0.3)',
        'neon-purple': '0 4px 14px 0 rgba(139, 92, 246, 0.3)',
        'neon-red': '0 4px 14px 0 rgba(239, 68, 68, 0.3)',
      },
    },
  },
  plugins: [],
}
