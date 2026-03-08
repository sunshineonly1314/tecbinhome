package com.tecbinai.config;

import com.tecbinai.security.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import org.springframework.beans.factory.annotation.Value;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Spring Security 配置
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Value("${cors.allow-localhost:false}")
    private boolean corsAllowLocalhost;
    
    /**
     * 密码编码器
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
    
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors().and()
            .csrf().disable()
            .sessionManagement()
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            .and()
            .authorizeRequests()
                // Actuator: 完全禁止公网访问（Nginx 层也已屏蔽，双重保险）
                .antMatchers("/actuator/**").denyAll()
                // ========== 公开接口 ==========
                // 注意：antMatchers 匹配的是 context-path(/api) 之后的路径
                // 即 Controller @RequestMapping 上的完整路径

                // Auth（@RequestMapping("/auth")）
                .antMatchers("/auth/**").permitAll()

                // Skills（@RequestMapping("/api/skills")）
                .antMatchers("/api/skills/sync").authenticated()  // 同步接口需要认证（必须在通配符前面）
                .antMatchers("/api/skills/**").permitAll()  // 技能接口公开

                // Admin 运营工具箱（keygen 页面）：使用 X-Admin-Secret 自行鉴权，无需 JWT
                .antMatchers("/admin/web-generate-clawd-keys").permitAll()
                .antMatchers("/admin/web-generate-pro-keys").permitAll()
                .antMatchers("/admin/web-generate-team-keys").permitAll()
                .antMatchers("/admin/web-generate-test-keys").permitAll()
                .antMatchers("/admin/generate-keys").permitAll()
                .antMatchers("/admin/revoke-key").permitAll()
                .antMatchers("/admin/reset-device").permitAll()
                .antMatchers("/admin/channels").permitAll()
                // CI/CD 发布保留 permitAll（使用 Bearer Token 而非 JWT）
                .antMatchers("/admin/api/v1/update/publish").permitAll()

                // License 客户端接口（@RequestMapping("/api/v1/license")，HMAC / X-Admin-Key）
                .antMatchers("/api/v1/license/**").permitAll()

                // 更新检查（@RequestMapping("/api/v1/update")）
                .antMatchers("/api/v1/update/**").permitAll()

                // 客户端反馈（@RequestMapping("/api/v1/feedback")）
                .antMatchers("/api/v1/feedback/**").permitAll()

                // 日志上报（@RequestMapping("/api/v1/log-report")）
                .antMatchers("/api/v1/log-report/**").permitAll()

                // 支持二维码（@RequestMapping("/api/v1/support")）
                .antMatchers("/api/v1/support/**").permitAll()

                // 模型能力卡片（@RequestMapping("/api/v1/capability-cards")）
                .antMatchers("/api/v1/capability-cards.json").permitAll()
                .antMatchers("/api/v1/capability-cards/**").permitAll()

                // 套餐购买方案（@RequestMapping("/api/v1/config")）
                .antMatchers("/api/v1/config/**").permitAll()

                // 站点配置（@RequestMapping("/config")）
                .antMatchers("/config/**").permitAll()

                // 简单验证接口（@RequestMapping("/api") + @PostMapping("/verify-key")）
                .antMatchers("/api/verify-key").permitAll()

                // 网页反馈（@RequestMapping("/api") + @PostMapping("/feedback")）
                .antMatchers("/api/feedback").permitAll()

                // ========== 需要认证的接口 ==========
                .antMatchers("/user/**").authenticated()
                .antMatchers("/admin/**").authenticated()  // 管理后台需要认证
                // 兜底策略：拒绝所有未显式声明的接口（安全默认）
                .anyRequest().denyAll()
            .and()
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        
        return http.build();
    }
    
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        List<String> origins = new ArrayList<>(Arrays.asList(
            "https://www.obplugins.cn",
            "https://obplugins.cn"
        ));
        // 仅在开发环境允许 localhost（生产环境 cors.allow-localhost=false）
        if (corsAllowLocalhost) {
            origins.add("http://localhost:5173");
            origins.add("http://localhost:6100");
        }
        configuration.setAllowedOrigins(origins);
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        configuration.setAllowedHeaders(Arrays.asList(
            "Authorization", "Content-Type", "Accept", "X-Requested-With",
            "X-Admin-Key", "X-Admin-Secret", "User-Agent"
        ));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
