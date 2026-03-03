package com.tecbinai;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.ArrayList;
import java.util.List;

/**
 * Tecbinai 后端服务启动类
 *
 * @author Tecbin
 */
@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties
public class TecbinaiApplication {

    public static void main(String[] args) {
        SpringApplication.run(TecbinaiApplication.class, args);
        System.out.println("====================================");
        System.out.println("  Tecbinai Backend Started!");
        System.out.println("  WAITING FOR AGI, ACTING NOW.");
        System.out.println("====================================");
    }

    /**
     * 生产环境启动时校验关键密钥是否已配置（非默认值）
     */
    @Bean
    public ApplicationRunner secretsValidator(
            @Value("${jwt.secret:}") String jwtSecret,
            @Value("${admin.secret:}") String adminSecret,
            @Value("${license.admin-key:}") String licenseAdminKey,
            @Value("${license.hmac-secret:}") String hmacSecret,
            @Value("${spring.profiles.active:default}") String profile) {
        return args -> {
            if (!"prod".equals(profile)) {
                return;
            }
            List<String> issues = new ArrayList<>();
            if (jwtSecret.isEmpty() || jwtSecret.contains("please-change")) {
                issues.add("JWT_SECRET");
            }
            if (adminSecret.isEmpty() || "clawd112233".equals(adminSecret)) {
                issues.add("ADMIN_SECRET");
            }
            if (licenseAdminKey.isEmpty()) {
                issues.add("LICENSE_ADMIN_KEY");
            }
            if (hmacSecret.isEmpty()) {
                issues.add("LICENSE_HMAC_SECRET");
            }
            if (!issues.isEmpty()) {
                throw new IllegalStateException(
                    "FATAL: 生产环境缺少关键密钥配置: " + issues +
                    "。请在 .env 文件中配置这些环境变量。");
            }
        };
    }
}
