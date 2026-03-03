package com.tecbinai.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tecbinai.dto.SupportQrcodeApiResponse;
import com.tecbinai.dto.SupportQrcodeRequest;
import com.tecbinai.entity.VerificationKey;
import com.tecbinai.mapper.VerificationKeyMapper;
import com.tecbinai.service.QrcodeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

/**
 * 技术支持控制器
 *
 * API 路径: /api/v1/support
 * 完整路径: https://www.tecbinai.com/api/api/v1/support/...
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support")
@RequiredArgsConstructor
public class SupportController {

    private final QrcodeService qrcodeService;
    private final VerificationKeyMapper keyMapper;

    /**
     * 独立二维码接口（支持版本缓存 304）
     *
     * POST /api/v1/support/qrcode
     */
    @PostMapping("/qrcode")
    public SupportQrcodeApiResponse getQrcode(@Valid @RequestBody SupportQrcodeRequest request) {
        log.info("独立二维码请求: key={}, deviceId={}, keyType={}, currentVersion={}",
            maskKey(request.getKey()),
            shortId(request.getDeviceId()),
            request.getKeyType(),
            request.getCurrentVersion());

        // 验证 key 存在且有效
        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(VerificationKey::getKeyValue, request.getKey());
        VerificationKey key = keyMapper.selectOne(wrapper);

        if (key == null) {
            log.warn("独立二维码: key 不存在, key={}", maskKey(request.getKey()));
            return SupportQrcodeApiResponse.fail("invalid key");
        }

        if (!"active".equals(key.getStatus())) {
            log.warn("独立二维码: key 状态异常, key={}, status={}", maskKey(request.getKey()), key.getStatus());
            return SupportQrcodeApiResponse.fail("key is not active");
        }

        // 获取二维码
        SupportQrcodeApiResponse response = qrcodeService.getQrcodeForApi(
            request.getKeyType(), request.getDeviceId(), request.getCurrentVersion());

        log.info("独立二维码响应: key={}, notModified={}, hasData={}",
            maskKey(request.getKey()),
            response.getNotModified(),
            response.getData() != null);

        return response;
    }

    private String maskKey(String key) {
        if (key == null || key.length() <= 8) return "***";
        return key.substring(0, 4) + "****" + key.substring(key.length() - 4);
    }

    private String shortId(String id) {
        if (id == null) return "null";
        return id.length() > 8 ? id.substring(0, 8) + "..." : id;
    }
}
