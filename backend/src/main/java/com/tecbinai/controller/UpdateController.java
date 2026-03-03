package com.tecbinai.controller;

import com.tecbinai.common.Result;
import com.tecbinai.dto.*;
import com.tecbinai.service.UpdateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.Collections;
import java.util.Map;

/**
 * 热更新客户端接口
 *
 * API 路径: /api/v1/update
 * 完整路径: https://www.obplugins.cn/api/api/v1/update/...
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/update")
@RequiredArgsConstructor
public class UpdateController {

    private final UpdateService updateService;

    /**
     * 更新检查（核心接口）
     *
     * POST /api/v1/update/check
     * 客户端启动时调用，检查是否有新版本
     */
    @PostMapping("/check")
    public Result<UpdateCheckResponse> checkUpdate(@Valid @RequestBody UpdateCheckRequest request) {
        String deviceIdShort = request.getDeviceId() != null && request.getDeviceId().length() > 8
                ? request.getDeviceId().substring(0, 8) + "..." : request.getDeviceId();

        log.info("更新检查请求: key={}, deviceId={}, version={}, platform={}, arch={}, channel={}",
                maskKey(request.getKey()),
                deviceIdShort,
                request.getAppVersion(),
                request.getPlatform(),
                request.getArch(),
                request.getChannel());

        UpdateCheckResponse response = updateService.checkUpdate(request);
        return Result.success(response);
    }

    /**
     * 更新结果上报
     *
     * POST /api/v1/update/report
     * 客户端更新完成后上报结果，用于统计
     */
    @PostMapping("/report")
    public Result<Map<String, Boolean>> reportUpdate(@Valid @RequestBody UpdateReportRequest request) {
        log.info("更新上报: device={}, {} → {}, status={}, mode={}",
                request.getDeviceId() != null && request.getDeviceId().length() > 8
                        ? request.getDeviceId().substring(0, 8) + "..." : request.getDeviceId(),
                request.getFromVersion(),
                request.getToVersion(),
                request.getStatus(),
                request.getMode());

        try {
            updateService.reportUpdate(request);
            return Result.success(Collections.singletonMap("received", true));
        } catch (Exception e) {
            log.error("更新上报失败", e);
            // 上报失败不阻塞客户端
            return Result.success(Collections.singletonMap("received", false));
        }
    }

    private String maskKey(String key) {
        if (key == null || key.length() < 10) return "***";
        return key.substring(0, 10) + "***";
    }
}
