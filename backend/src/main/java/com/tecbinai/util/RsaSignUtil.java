package com.tecbinai.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;

/**
 * RSA 签名工具类
 * 支持双私钥：v1（旧）和 v2（新），用于密钥轮换期间同时签名
 *
 * - sign()   使用 v1 私钥签名（兼容老客户端）
 * - signV2() 使用 v2 私钥签名（新客户端优先使用）
 * - 如果 v2 未配置，signV2() 返回 null，客户端回退到 v1
 */
@Slf4j
@Component
public class RsaSignUtil {

    @Value("${license.rsa.private-key:}")
    private String privateKeyBase64;

    @Value("${license.rsa.private-key-v2:}")
    private String privateKeyV2Base64;

    private PrivateKey privateKey;
    private PrivateKey privateKeyV2;

    @PostConstruct
    public void init() {
        // 加载 v1 私钥
        this.privateKey = loadPrivateKey(privateKeyBase64, "v1");
        if (this.privateKey == null) {
            log.warn("LICENSE_RSA_PRIVATE_KEY 未配置，v1 RSA 签名功能禁用");
        }

        // 加载 v2 私钥（可选）
        this.privateKeyV2 = loadPrivateKey(privateKeyV2Base64, "v2");
        if (this.privateKeyV2 == null) {
            log.info("LICENSE_RSA_PRIVATE_KEY_V2 未配置，v2 RSA 签名不启用（仅使用 v1）");
        }
    }

    private PrivateKey loadPrivateKey(String keyBase64, String label) {
        if (keyBase64 == null || keyBase64.trim().isEmpty()) {
            return null;
        }

        try {
            String cleanKey = keyBase64
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s", "");

            byte[] keyBytes = Base64.getDecoder().decode(cleanKey);
            PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(keyBytes);
            KeyFactory keyFactory = KeyFactory.getInstance("RSA");
            PrivateKey pk = keyFactory.generatePrivate(spec);

            log.info("RSA {} 私钥加载成功", label);
            return pk;
        } catch (Exception e) {
            log.error("RSA {} 私钥加载失败: {}", label, e.getMessage());
            throw new RuntimeException("RSA " + label + " 私钥配置错误", e);
        }
    }

    /**
     * 使用 v1 私钥签名（兼容老客户端）
     */
    public String sign(String content) {
        return doSign(content, privateKey);
    }

    /**
     * 使用 v2 私钥签名（新客户端优先使用）
     * @return Base64 签名，v2 未配置时返回 null
     */
    public String signV2(String content) {
        return doSign(content, privateKeyV2);
    }

    private String doSign(String content, PrivateKey key) {
        if (key == null) {
            return null;
        }

        try {
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initSign(key);
            signature.update(content.getBytes(StandardCharsets.UTF_8));
            byte[] signBytes = signature.sign();
            return Base64.getEncoder().encodeToString(signBytes);
        } catch (Exception e) {
            log.error("RSA 签名失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * v1 签名是否已启用
     */
    public boolean isEnabled() {
        return privateKey != null;
    }

    /**
     * v2 签名是否已启用
     */
    public boolean isV2Enabled() {
        return privateKeyV2 != null;
    }
}
