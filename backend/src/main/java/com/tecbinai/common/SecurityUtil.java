package com.tecbinai.common;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * 安全工具类
 */
public final class SecurityUtil {
    private SecurityUtil() {}

    /**
     * 常量时间字符串比较，防止时序攻击。
     * 任一参数为 null 时返回 false。
     */
    public static boolean constantTimeEquals(String expected, String actual) {
        if (expected == null || actual == null) {
            return false;
        }
        byte[] a = expected.getBytes(StandardCharsets.UTF_8);
        byte[] b = actual.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(a, b);
    }
}
