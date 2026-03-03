/**
 * TecbinAI 全站配置
 * 统一管理所有可配置项，方便一处修改，处处生效
 */

export const siteConfig = {
  // 基本信息
  name: 'TecbinAI',
  title: 'TecbinAI - 让 AI 真正融入你的工作',
  description: '8年后端专家打造，专为中国用户优化的 AI 助手。10,000+ 用户信赖，开箱即用。',
  url: 'https://www.obplugins.cn',
  
  // 品牌
  brand: {
    slogan: '让 AI 真正融入你的工作',
    subSlogan: '期待 AGI，行动在当下',
    tagline: '8年大厂后端专家打造 · 专为中国用户深度优化 · 10,000+ 用户信赖',
  },
  
  // 社交媒体链接（统一管理，方便修改）
  social: {
    // 抖音主页
    douyin: 'https://v.douyin.com/-yTfn7APxzY/',
    // Bilibili 主页
    bilibili: 'https://b23.tv/OImBJZr',
    // 小红书主页
    xiaohongshu: 'https://xhslink.com/m/2JjOlz397ub',
    // 微信视频号二维码图片
    wechatVideoQR: '/images/wechat-video-qr.jpg',
    // 微信群二维码图片
    wechatGroupQR: '/qrcodes/zlq.jpg?v=20260224',
    // GitHub - 致敬原版 Moltbot
    github: 'https://github.com/moltbot/moltbot',
  },
  
  // 致敬原版
  tribute: {
    name: 'Clawdbot',
    url: 'https://github.com/moltbot/moltbot',
  },
  
  // 下载链接
  // 注意：此配置也可以从后端 API 获取：GET /api/config/public
  // 后端配置文件位置：backend/src/main/resources/application.yml
  // 配置项：site.download.clawbotcn
  download: {
    // 阿里云盘分享链接（不限速）
    clawbotcn: 'https://www.alipan.com/s/ugSvix2QTfN',
  },
  
  // 购买链接
  purchase: {
    // 闲鱼购买链接（淘宝短链接）
    xianyu: 'https://m.tb.cn/h.7r46XeB?tk=dg0QU7y6f4o',
  },
  
  // 支付/捐赠
  payment: {
    wechatQR: '/images/wechat-pay.png',
    alipayQR: '/images/alipay.png',
  },
  
  // 产品卖点
  features: [
    {
      icon: '🚀',
      title: '一键安装，开箱即用',
      description: '无需复杂配置，下载即可使用，小白也能轻松上手',
    },
    {
      icon: '🌐',
      title: '国内网络直连',
      description: '无需任何特殊网络配置，开箱即用',
    },
    {
      icon: '💎',
      title: '超值 Token 方案',
      description: '精选优质服务商，价格更优惠',
    },
    {
      icon: '🔄',
      title: '持续更新维护',
      description: '功能迭代、安全加固、技能推荐持续优化',
    },
    {
      icon: '🤖',
      title: '7+ 国产模型支持',
      description: 'DeepSeek、通义、豆包、GLM、混元等主流模型全覆盖',
    },
    {
      icon: '💬',
      title: '办公 IM 深度集成',
      description: '一键对接飞书、钉钉，工作流无缝衔接',
    },
    {
      icon: '🌏',
      title: '全链路中文优化',
      description: '界面、文档、提示词全部中文化',
    },
  ],
  
  // API 配置
  api: {
    baseUrl: import.meta.env.VITE_API_BASE_URL || '/api',
  },
  
  // 项目说明（从"预警"改为中性描述）
  notice: {
    title: '使用须知',
    content: '本工具功能强大，建议先阅读文档了解基本用法。',
    reference: 'https://github.com/search?q=moltbot&type=repositories',
  },
}

export type SiteConfig = typeof siteConfig
