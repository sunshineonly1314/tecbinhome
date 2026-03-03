package com.tecbinai.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tecbinai.common.Result;
import com.tecbinai.config.SiteConfig;
import com.tecbinai.entity.SystemConfig;
import com.tecbinai.mapper.SystemConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * 站点配置 Controller
 * 提供公开的配置信息（如下载链接等）
 */
@RestController
@RequestMapping("/config")
@RequiredArgsConstructor
public class ConfigController {

    private final SiteConfig siteConfig;
    private final SystemConfigMapper systemConfigMapper;

    /**
     * 获取站点公开配置
     * 不需要登录即可访问
     */
    @GetMapping("/public")
    public Result<Map<String, Object>> getPublicConfig() {
        Map<String, Object> config = new HashMap<>();

        // 下载链接
        Map<String, String> download = new HashMap<>();
        download.put("clawbotcn", siteConfig.getDownload().getClawbotcn());
        config.put("download", download);

        // 购买链接 - 优先从数据库读取
        Map<String, String> purchase = new HashMap<>();
        String xianyuUrl = getConfigValue("purchase_xianyu_url");
        if (!StringUtils.hasText(xianyuUrl)) {
            xianyuUrl = siteConfig.getPurchase().getXianyu();
        }
        purchase.put("xianyu", xianyuUrl);
        config.put("purchase", purchase);

        return Result.success(config);
    }

    /**
     * 获取产品售卖链接（客户端专用接口）
     */
    @GetMapping("/purchase-url")
    public Result<Map<String, String>> getPurchaseUrl() {
        Map<String, String> result = new HashMap<>();
        String xianyuUrl = getConfigValue("purchase_xianyu_url");
        if (!StringUtils.hasText(xianyuUrl)) {
            xianyuUrl = siteConfig.getPurchase().getXianyu();
        }
        result.put("xianyu", xianyuUrl);
        return Result.success(result);
    }

    private String getConfigValue(String key) {
        try {
            LambdaQueryWrapper<SystemConfig> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(SystemConfig::getConfigKey, key);
            SystemConfig config = systemConfigMapper.selectOne(wrapper);
            return config != null ? config.getConfigValue() : null;
        } catch (Exception e) {
            return null;
        }
    }
}
