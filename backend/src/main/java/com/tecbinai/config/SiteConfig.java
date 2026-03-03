package com.tecbinai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 站点配置
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "site")
public class SiteConfig {
    
    /**
     * 下载链接配置
     */
    private Download download = new Download();
    
    /**
     * 购买链接配置
     */
    private Purchase purchase = new Purchase();
    
    @Data
    public static class Download {
        /**
         * ClawdbotCN 安装包下载地址
         */
        private String clawbotcn = "https://www.alipan.com/s/xxxxx";
    }
    
    @Data
    public static class Purchase {
        /**
         * 闲鱼购买链接
         */
        private String xianyu = "";
        
        /**
         * 是否启用购买链接（控制 /verify 响应是否返回 purchaseUrl）
         */
        private boolean enabled = true;
    }
}
