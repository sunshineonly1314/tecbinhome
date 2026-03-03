package com.tecbinai.common;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 密码强度验证器
 */
public class PasswordValidator {
    
    // 密码规则
    private static final int MIN_LENGTH = 8;
    private static final int MAX_LENGTH = 32;
    
    // 必须包含至少一个小写字母
    private static final Pattern LOWERCASE_PATTERN = Pattern.compile("[a-z]");
    // 必须包含至少一个大写字母
    private static final Pattern UPPERCASE_PATTERN = Pattern.compile("[A-Z]");
    // 必须包含至少一个数字
    private static final Pattern DIGIT_PATTERN = Pattern.compile("[0-9]");
    // 特殊字符（可选但推荐）
    private static final Pattern SPECIAL_PATTERN = Pattern.compile("[!@#$%^&*()_+\\-=\\[\\]{}|;':\",./<>?]");
    
    // 常见弱密码列表
    private static final String[] WEAK_PASSWORDS = {
            "password", "123456", "12345678", "qwerty", "abc123",
            "password123", "admin123", "letmein", "welcome",
            "monkey", "dragon", "master", "admin", "root"
    };
    
    /**
     * 验证密码强度
     * @param password 密码
     * @return 验证结果，如果为空则验证通过
     */
    public static List<String> validate(String password) {
        List<String> errors = new ArrayList<>();
        
        if (password == null || password.isEmpty()) {
            errors.add("密码不能为空");
            return errors;
        }
        
        // 长度检查
        if (password.length() < MIN_LENGTH) {
            errors.add("密码长度不能少于" + MIN_LENGTH + "位");
        }
        if (password.length() > MAX_LENGTH) {
            errors.add("密码长度不能超过" + MAX_LENGTH + "位");
        }
        
        // 复杂度检查
        if (!LOWERCASE_PATTERN.matcher(password).find()) {
            errors.add("密码必须包含至少一个小写字母");
        }
        if (!UPPERCASE_PATTERN.matcher(password).find()) {
            errors.add("密码必须包含至少一个大写字母");
        }
        if (!DIGIT_PATTERN.matcher(password).find()) {
            errors.add("密码必须包含至少一个数字");
        }
        
        // 弱密码检查
        String lowerPassword = password.toLowerCase();
        for (String weak : WEAK_PASSWORDS) {
            if (lowerPassword.contains(weak)) {
                errors.add("密码太简单，请勿使用常见密码");
                break;
            }
        }
        
        return errors;
    }
    
    /**
     * 快速检查密码是否有效
     * @param password 密码
     * @return true 如果有效
     */
    public static boolean isValid(String password) {
        return validate(password).isEmpty();
    }
    
    /**
     * 获取密码强度评分 (0-100)
     * @param password 密码
     * @return 强度评分
     */
    public static int getStrengthScore(String password) {
        if (password == null || password.isEmpty()) {
            return 0;
        }
        
        int score = 0;
        
        // 长度分数 (最多30分)
        score += Math.min(30, password.length() * 3);
        
        // 小写字母 (10分)
        if (LOWERCASE_PATTERN.matcher(password).find()) {
            score += 10;
        }
        
        // 大写字母 (15分)
        if (UPPERCASE_PATTERN.matcher(password).find()) {
            score += 15;
        }
        
        // 数字 (15分)
        if (DIGIT_PATTERN.matcher(password).find()) {
            score += 15;
        }
        
        // 特殊字符 (20分)
        if (SPECIAL_PATTERN.matcher(password).find()) {
            score += 20;
        }
        
        // 混合大小写字母 (10分)
        if (LOWERCASE_PATTERN.matcher(password).find() && UPPERCASE_PATTERN.matcher(password).find()) {
            score += 10;
        }
        
        return Math.min(100, score);
    }
    
    /**
     * 获取密码强度等级
     * @param password 密码
     * @return 强度等级：weak, medium, strong, very_strong
     */
    public static String getStrengthLevel(String password) {
        int score = getStrengthScore(password);
        if (score < 40) return "weak";
        if (score < 60) return "medium";
        if (score < 80) return "strong";
        return "very_strong";
    }
}
