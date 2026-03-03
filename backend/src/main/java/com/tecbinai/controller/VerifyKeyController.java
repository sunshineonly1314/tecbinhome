package com.tecbinai.controller;

import com.tecbinai.common.Result;
import com.tecbinai.dto.VerifyKeyRequest;
import com.tecbinai.dto.VerifyKeyResponse;
import com.tecbinai.service.VerificationKeyService;
import javax.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 验证秘钥 Controller
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class VerifyKeyController {
    
    private final VerificationKeyService verificationKeyService;
    
    /**
     * 验证秘钥是否有效
     */
    @PostMapping("/verify-key")
    public Result<VerifyKeyResponse> verifyKey(@Valid @RequestBody VerifyKeyRequest request) {
        VerifyKeyResponse response = verificationKeyService.verifyKey(request.getKey());
        return Result.success(response);
    }
}
