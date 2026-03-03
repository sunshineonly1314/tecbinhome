package com.tecbinai.controller;

import com.tecbinai.common.Result;
import com.tecbinai.dto.PurchasePlanResponse;
import com.tecbinai.service.PurchasePlanService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 套餐购买方案 Controller
 * 公开接口，客户端获取套餐信息
 *
 * 完整路径: GET /api/api/v1/config/purchase-plans
 * （context-path /api + RequestMapping /api/v1/config）
 */
@RestController
@RequestMapping("/api/v1/config")
@RequiredArgsConstructor
public class PurchasePlanController {

    private final PurchasePlanService purchasePlanService;

    @GetMapping("/purchase-plans")
    public Result<PurchasePlanResponse> getPurchasePlans() {
        return Result.success(purchasePlanService.getPurchasePlans());
    }
}
