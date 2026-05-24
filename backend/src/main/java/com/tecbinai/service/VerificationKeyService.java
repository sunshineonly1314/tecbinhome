package com.tecbinai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.tecbinai.dto.VerifyKeyResponse;
import com.tecbinai.entity.KeyDevice;
import com.tecbinai.entity.VerificationKey;
import com.tecbinai.mapper.KeyDeviceMapper;
import com.tecbinai.mapper.VerificationKeyMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/**
 * 验证秘钥服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VerificationKeyService {
    
    private final VerificationKeyMapper keyMapper;
    private final KeyDeviceMapper deviceMapper;

    private final Object webGenerateLock = new Object();
    
    /**
     * 根据用户 ID 查询秘钥列表
     */
    public List<VerificationKey> findByUserId(Long userId) {
        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(VerificationKey::getUserId, userId)
               .orderByDesc(VerificationKey::getCreatedAt);
        return keyMapper.selectList(wrapper);
    }
    
    /**
     * 根据 ID 查询秘钥
     */
    public VerificationKey findById(Long keyId) {
        return keyMapper.selectById(keyId);
    }
    
    /**
     * 验证秘钥是否有效
     */
    public boolean isValidKey(String keyValue) {
        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(VerificationKey::getKeyValue, keyValue)
               .eq(VerificationKey::getStatus, "active")
               .and(w -> w.isNull(VerificationKey::getExpiresAt)
                          .or()
                          .gt(VerificationKey::getExpiresAt, LocalDateTime.now()));
        return keyMapper.selectCount(wrapper) > 0;
    }
    
    /**
     * 验证秘钥并返回详细信息
     * 每次验证会增加使用次数，超过最大次数（默认2次）后秘钥失效
     */
    public VerifyKeyResponse verifyKey(String keyValue) {
        if (keyValue == null || keyValue.trim().isEmpty()) {
            return VerifyKeyResponse.invalid("秘钥不能为空");
        }
        
        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(VerificationKey::getKeyValue, keyValue.trim());
        VerificationKey key = keyMapper.selectOne(wrapper);
        
        if (key == null) {
            return VerifyKeyResponse.invalid("秘钥不存在，请检查输入是否正确");
        }
        
        // 检查状态
        if ("revoked".equals(key.getStatus())) {
            // 如果有自定义撤销原因，优先使用
            if (key.getRevokeReason() != null && !key.getRevokeReason().isEmpty()) {
                return VerifyKeyResponse.invalid(key.getRevokeReason());
            }
            // 如果是 test 授权码被撤销，提示购买正式版
            if (keyValue.startsWith("test-")) {
                return VerifyKeyResponse.invalid("测试期已结束，感谢您的试用！如需继续使用请购买正式版：https://www.obplugins.cn");
            }
            return VerifyKeyResponse.invalid("秘钥已被撤销");
        }
        
        if ("expired".equals(key.getStatus())) {
            return VerifyKeyResponse.invalid("秘钥已过期");
        }
        
        if ("exhausted".equals(key.getStatus())) {
            return VerifyKeyResponse.invalid("秘钥使用次数已用尽");
        }
        
        // 检查过期时间
        if (key.getExpiresAt() != null && key.getExpiresAt().isBefore(LocalDateTime.now())) {
            // 更新状态为过期
            key.setStatus("expired");
            keyMapper.updateById(key);
            return VerifyKeyResponse.invalid("秘钥已过期");
        }
        
        // 检查使用次数
        int currentUseCount = key.getUseCount() != null ? key.getUseCount() : 0;
        int maxUseCount = key.getMaxUseCount() != null ? key.getMaxUseCount() : 2;
        
        if (currentUseCount >= maxUseCount) {
            // 已达到最大使用次数，更新状态
            key.setStatus("exhausted");
            keyMapper.updateById(key);
            return VerifyKeyResponse.invalid("秘钥使用次数已用尽（最大" + maxUseCount + "次）");
        }
        
        // 增加使用次数
        key.setUseCount(currentUseCount + 1);
        keyMapper.updateById(key);
        
        // 检查是否是最后一次使用
        int remainingUses = maxUseCount - currentUseCount - 1;
        String message = remainingUses > 0 
            ? "秘钥有效，剩余" + remainingUses + "次使用机会"
            : "秘钥有效，这是最后一次使用";
        
        return VerifyKeyResponse.validWithMessage(key.getStatus(), key.getExpiresAt(), message);
    }
    
    /**
     * 用户是否拥有有效秘钥
     */
    public boolean hasValidKey(Long userId) {
        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(VerificationKey::getUserId, userId)
               .eq(VerificationKey::getStatus, "active")
               .and(w -> w.isNull(VerificationKey::getExpiresAt)
                          .or()
                          .gt(VerificationKey::getExpiresAt, LocalDateTime.now()));
        return keyMapper.selectCount(wrapper) > 0;
    }
    
    // ========== 授权码类型配置 ==========
    // test 开头: 测试版，7天有效期
    // clawd 开头: 基础版，365天（1年）有效期
    // 单设备模式
    
    public static final int TEST_KEY_VALID_DAYS = 7;      // test 授权码有效期：7天
    public static final int CLAWD_KEY_VALID_DAYS = 365;   // clawd 授权码有效期：365天（1年）
    public static final int DEFAULT_DEVICE_LIMIT = 1;     // 默认设备限制：1台（单设备模式）
    
    /**
     * 生成新秘钥（正式版 clawd，1年有效期）
     */
    public VerificationKey generateKey(Long userId, String purchaseOrderId, int validDays) {
        return generateKeyWithType(userId, purchaseOrderId, validDays, "clawd");
    }

    /**
     * 生成测试版授权码（test，7天有效期）
     */
    public VerificationKey generateTestKey(Long userId, String purchaseOrderId) {
        return generateKeyWithType(userId, purchaseOrderId, TEST_KEY_VALID_DAYS, "test");
    }

    /**
     * 生成正式版授权码（clawd，1年有效期）
     */
    public VerificationKey generateClawdKey(Long userId, String purchaseOrderId) {
        return generateKeyWithType(userId, purchaseOrderId, CLAWD_KEY_VALID_DAYS, "clawd");
    }

    /**
     * 生成高级版授权码（clpro，1年有效期）
     */
    public VerificationKey generateProKey(Long userId, String purchaseOrderId) {
        return generateKeyWithType(userId, purchaseOrderId, CLAWD_KEY_VALID_DAYS, "clpro");
    }

    /**
     * 生成团队版授权码（clteam，1年有效期）
     */
    public VerificationKey generateTeamKey(Long userId, String purchaseOrderId) {
        return generateKeyWithType(userId, purchaseOrderId, CLAWD_KEY_VALID_DAYS, "clteam");
    }

    /**
     * 生成指定类型的授权码
     */
    private VerificationKey generateKeyWithType(Long userId, String purchaseOrderId, int validDays, String keyPrefix) {
        VerificationKey key = new VerificationKey();
        key.setUserId(userId);
        key.setKeyValue(generateKeyValueWithPrefix(keyPrefix));
        key.setPurchaseOrderId(purchaseOrderId);
        key.setStatus("active");
        // expiresAt 不在生成时设置，等用户首次激活（设备绑定）时再计算，
        // 避免提前生成的卡密有效期从生成时间开始倒计时
        key.setExpiresAt(null);
        key.setCreatedAt(LocalDateTime.now());
        key.setUseCount(0);
        key.setMaxUseCount(999);  // 不限使用次数
        key.setDeviceLimit(DEFAULT_DEVICE_LIMIT);
        key.setKeyType("license");

        // 根据前缀确定 tier
        if ("clpro".equals(keyPrefix)) {
            key.setTier("pro");
        } else if ("clteam".equals(keyPrefix)) {
            key.setTier("team");
        } else if ("test".equals(keyPrefix)) {
            key.setTier("test");
        } else if ("trial".equals(keyPrefix)) {
            key.setTier("trial");
        } else {
            key.setTier("basic");
        }

        keyMapper.insert(key);
        return key;
    }

    /**
     * 批量生成预置卡密（不绑定用户）
     * @param count 生成数量
     * @param keyType 类型：test 或 clawd
     * @param batchId 批次标识
     * @return 生成的卡密列表
     */
    public List<VerificationKey> batchGenerateKeys(int count, String keyType, String batchId) {
        return batchGenerateKeys(count, keyType, batchId, null);
    }

    /**
     * 批量生成预置卡密（不绑定用户），支持指定有效期
     * @param count 生成数量
     * @param keyType 类型：test 或 clawd
     * @param batchId 批次标识
     * @param expiresAt 过期时间（null 表示首次激活时再计算）
     * @return 生成的卡密列表
     */
    public List<VerificationKey> batchGenerateKeys(int count, String keyPrefix, String batchId, LocalDateTime expiresAt) {
        return batchGenerateKeys(count, keyPrefix, batchId, expiresAt, null);
    }

    /**
     * 批量生成预置卡密（不绑定用户），支持指定有效期和渠道
     */
    public List<VerificationKey> batchGenerateKeys(int count, String keyPrefix, String batchId, LocalDateTime expiresAt, String channel) {
        List<VerificationKey> keys = new java.util.ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        for (int i = 0; i < count; i++) {
            VerificationKey key = new VerificationKey();
            key.setUserId(null);
            key.setKeyValue(generateKeyValueWithPrefix(keyPrefix));
            key.setPurchaseOrderId(batchId + "-" + String.format("%04d", i + 1));
            key.setStatus("active");
            key.setExpiresAt(expiresAt);
            key.setCreatedAt(now);
            key.setUseCount(0);
            key.setMaxUseCount(999);
            key.setDeviceLimit(DEFAULT_DEVICE_LIMIT);
            key.setKeyType("license");
            key.setChannel(channel);

            // 根据前缀确定 tier
            if ("clpro".equals(keyPrefix)) {
                key.setTier("pro");
            } else if ("clteam".equals(keyPrefix)) {
                key.setTier("team");
            } else if ("test".equals(keyPrefix)) {
                key.setTier("test");
            } else if ("trial".equals(keyPrefix)) {
                key.setTier("trial");
            } else {
                key.setTier("basic");
            }

            keyMapper.insert(key);
            keys.add(key);
        }

        return keys;
    }

    /**
     * 批量生成升级码
     * @param count 数量
     * @param fromTier 源版本 (如 basic)
     * @param toTier 目标版本 (如 pro)
     * @param validDays 升级码有效期（购买后N天内需使用）
     * @param batchId 批次ID
     */
    public List<VerificationKey> batchGenerateUpgradeKeys(int count, String fromTier, String toTier, int validDays, String batchId) {
        List<VerificationKey> keys = new java.util.ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        String prefix = "upg-" + fromTier.charAt(0) + toTier.charAt(0); // e.g. upg-bp

        for (int i = 0; i < count; i++) {
            VerificationKey key = new VerificationKey();
            key.setUserId(null);
            key.setKeyValue(generateKeyValueWithPrefix(prefix));
            key.setPurchaseOrderId(batchId + "-" + String.format("%04d", i + 1));
            key.setStatus("active");
            key.setExpiresAt(now.plusDays(validDays));
            key.setCreatedAt(now);
            key.setUseCount(0);
            key.setMaxUseCount(1); // 升级码只能用1次
            key.setDeviceLimit(0); // 升级码不绑定设备
            key.setKeyType("upgrade");
            key.setTier(toTier);
            key.setUpgradeFromTier(fromTier);
            key.setUpgradeToTier(toTier);

            keyMapper.insert(key);
            keys.add(key);
        }

        return keys;
    }

    /**
     * 批量生成扩展包码
     * @param count 数量
     * @param addonType 扩展包类型 (skills_premium/skills_s1/skills_s2)
     * @param validDays 扩展包有效期
     * @param batchId 批次ID
     */
    public List<VerificationKey> batchGenerateAddonKeys(int count, String addonType, int validDays, String batchId) {
        List<VerificationKey> keys = new java.util.ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        // 根据 addonType 确定前缀
        String prefix;
        switch (addonType) {
            case "skills_premium": prefix = "skill-premium"; break;
            case "skills_s1": prefix = "skill-s1"; break;
            case "skills_s2": prefix = "skill-s2"; break;
            default: prefix = "skill-" + addonType; break;
        }

        for (int i = 0; i < count; i++) {
            VerificationKey key = new VerificationKey();
            key.setUserId(null);
            key.setKeyValue(generateKeyValueWithPrefix(prefix));
            key.setPurchaseOrderId(batchId + "-" + String.format("%04d", i + 1));
            key.setStatus("active");
            key.setExpiresAt(now.plusDays(validDays));
            key.setCreatedAt(now);
            key.setUseCount(0);
            key.setMaxUseCount(1); // 扩展包码只能用1次
            key.setDeviceLimit(0); // 扩展包码不绑定设备
            key.setKeyType("addon");
            key.setAddonType(addonType);

            keyMapper.insert(key);
            keys.add(key);
        }

        return keys;
    }
    
    /**
     * 批量生成预置卡密（旧接口兼容）
     */
    public List<VerificationKey> batchGenerateKeys(int count, int validDays, String batchId) {
        String keyType = validDays <= 30 ? "test" : "clawd";
        return batchGenerateKeys(count, keyType, batchId);
    }
    
    /**
     * 激活卡密（绑定用户）
     * @param keyValue 卡密值
     * @param userId 用户ID
     * @return 是否激活成功
     */
    public VerifyKeyResponse activateKey(String keyValue, Long userId) {
        if (keyValue == null || keyValue.trim().isEmpty()) {
            return VerifyKeyResponse.invalid("秘钥不能为空");
        }
        
        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(VerificationKey::getKeyValue, keyValue.trim());
        VerificationKey key = keyMapper.selectOne(wrapper);
        
        if (key == null) {
            return VerifyKeyResponse.invalid("秘钥不存在");
        }
        
        if (!"active".equals(key.getStatus())) {
            return VerifyKeyResponse.invalid("秘钥状态无效: " + key.getStatus());
        }
        
        if (key.getExpiresAt() != null && key.getExpiresAt().isBefore(LocalDateTime.now())) {
            key.setStatus("expired");
            keyMapper.updateById(key);
            return VerifyKeyResponse.invalid("秘钥已过期");
        }
        
        // 已被其他用户绑定
        if (key.getUserId() != null && !key.getUserId().equals(userId)) {
            return VerifyKeyResponse.invalid("秘钥已被其他用户使用");
        }
        
        // 绑定用户
        if (key.getUserId() == null) {
            key.setUserId(userId);
            keyMapper.updateById(key);
        }
        
        return VerifyKeyResponse.valid(key.getStatus(), key.getExpiresAt());
    }
    
    /**
     * 统计未使用的卡密数量
     */
    public long countUnusedKeys() {
        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.isNull(VerificationKey::getUserId)
               .eq(VerificationKey::getStatus, "active")
               .and(w -> w.isNull(VerificationKey::getExpiresAt)
                          .or()
                          .gt(VerificationKey::getExpiresAt, LocalDateTime.now()));
        return keyMapper.selectCount(wrapper);
    }
    
    /**
     * 生成秘钥值（默认 clawd 前缀）
     */
    private String generateKeyValue() {
        return generateKeyValueWithPrefix("clawd");
    }
    
    /**
     * 生成指定前缀的秘钥值
     * @param prefix 前缀：test 或 clawd
     */
    private String generateKeyValueWithPrefix(String prefix) {
        String uuid = UUID.randomUUID().toString().replace("-", "");
        long timestamp = System.currentTimeMillis();
        return String.format("%s-%d-%s", prefix, timestamp, uuid.substring(0, 8));
    }

    /**
     * 封禁/撤销激活码（客户退款等场景）
     * @param keyValue 激活码
     * @param reason 撤销原因（可选）
     * @return 操作结果信息
     */
    public String revokeKey(String keyValue, String reason) {
        if (keyValue == null || keyValue.trim().isEmpty()) {
            return "激活码不能为空";
        }

        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(VerificationKey::getKeyValue, keyValue.trim());
        VerificationKey key = keyMapper.selectOne(wrapper);

        if (key == null) {
            return "激活码不存在，请检查输入";
        }

        if ("revoked".equals(key.getStatus())) {
            return "该激活码已经是封禁状态，无需重复操作";
        }

        key.setStatus("revoked");
        key.setRevokeReason(reason != null && !reason.trim().isEmpty() ? reason.trim() : "客户退款，激活码已封禁");
        keyMapper.updateById(key);

        return null; // null 表示成功
    }

    /**
     * 重置激活码设备绑定（解绑所有设备）
     * @param keyValue 激活码
     * @return 操作结果信息
     */
    @Transactional
    public String resetDeviceBinding(String keyValue) {
        if (keyValue == null || keyValue.trim().isEmpty()) {
            return "激活码不能为空";
        }

        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(VerificationKey::getKeyValue, keyValue.trim());
        VerificationKey key = keyMapper.selectOne(wrapper);

        if (key == null) {
            return "激活码不存在，请检查输入";
        }

        if ("revoked".equals(key.getStatus())) {
            return "该激活码已被封禁，无法操作";
        }

        // 查询该激活码绑定的活跃设备数
        LambdaQueryWrapper<KeyDevice> deviceWrapper = new LambdaQueryWrapper<>();
        deviceWrapper.eq(KeyDevice::getKeyId, key.getId())
                     .eq(KeyDevice::getIsActive, true);
        long activeDeviceCount = deviceMapper.selectCount(deviceWrapper);

        if (activeDeviceCount == 0) {
            return "该激活码当前没有绑定任何设备";
        }

        // 将所有活跃设备标记为解绑
        // 注意：unbindAt 故意设为 null，运营/客服重置不应触发 24 小时冷却期
        LambdaUpdateWrapper<KeyDevice> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(KeyDevice::getKeyId, key.getId())
                     .eq(KeyDevice::getIsActive, true)
                     .set(KeyDevice::getIsActive, false)
                     .set(KeyDevice::getUnbindAt, null);
        deviceMapper.update(null, updateWrapper);

        return null; // null 表示成功，返回解绑数量通过外部查询
    }

    /**
     * 查询激活码信息摘要（供运营工具使用）
     */
    public VerificationKey findByKeyValue(String keyValue) {
        if (keyValue == null || keyValue.trim().isEmpty()) {
            return null;
        }
        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(VerificationKey::getKeyValue, keyValue.trim());
        return keyMapper.selectOne(wrapper);
    }

    /**
     * 浏览器访问专用：批量生成 clawd 卡密（不绑定用户）
     * - 每次固定生成 batchSize 个（建议 10）
     * - 每日最多 dailyLimit 个（建议 100）
     *
     * 额度统计通过 purchaseOrderId 前缀 "WEBGEN-YYYYMMDD-" 来区分本接口生成的卡密，避免影响其他生成来源。
     */
    public List<VerificationKey> webGenerateClawdKeys(int batchSize, int dailyLimit) {
        return webGenerateClawdKeys(batchSize, dailyLimit, null);
    }

    public List<VerificationKey> webGenerateClawdKeys(int batchSize, int dailyLimit, String channel) {
        return webGenerateKeysInternal(batchSize, dailyLimit, "WEBGEN", "clawd", 0, channel);
    }

    /**
     * 浏览器访问专用：批量生成 test 测试卡密（不绑定用户）
     * - 每次最多 10 个
     * - 每日最多 dailyLimit 个（建议 20）
     * - 测试卡密在生成时就设置过期时间（从生成时刻开始算 validDays 天）
     */
    public List<VerificationKey> webGenerateTestKeys(int batchSize, int dailyLimit, int validDays) {
        return webGenerateKeysInternal(batchSize, dailyLimit, "TESTGEN", "test", validDays, null);
    }

    /**
     * 浏览器访问专用：批量生成 clpro 高级版卡密
     */
    public List<VerificationKey> webGenerateProKeys(int batchSize, int dailyLimit) {
        return webGenerateProKeys(batchSize, dailyLimit, null);
    }

    public List<VerificationKey> webGenerateProKeys(int batchSize, int dailyLimit, String channel) {
        return webGenerateKeysInternal(batchSize, dailyLimit, "PROGEN", "clpro", 0, channel);
    }

    /**
     * 浏览器访问专用：批量生成 clteam 团队版卡密
     */
    public List<VerificationKey> webGenerateTeamKeys(int batchSize, int dailyLimit) {
        return webGenerateTeamKeys(batchSize, dailyLimit, null);
    }

    public List<VerificationKey> webGenerateTeamKeys(int batchSize, int dailyLimit, String channel) {
        return webGenerateKeysInternal(batchSize, dailyLimit, "TEAMGEN", "clteam", 0, channel);
    }

    /**
     * 通用的 web 端卡密生成逻辑
     * @param batchSize 本次生成数量
     * @param dailyLimit 每日上限
     * @param prefix purchaseOrderId 日期前缀（用于额度统计，如 WEBGEN / TESTGEN）
     * @param keyType 激活码类型（clawd / test）
     * @param validDays 有效期天数（>0 时在生成时就设置过期时间，0 表示首次激活时再设置）
     * @param channel 渠道标识
     */
    private List<VerificationKey> webGenerateKeysInternal(int batchSize, int dailyLimit, String prefix, String keyType, int validDays, String channel) {
        ZoneId zoneId = ZoneId.systemDefault();
        LocalDate today = LocalDate.now(zoneId);
        String yyyymmdd = today.format(DateTimeFormatter.BASIC_ISO_DATE);
        String dayPrefix = prefix + "-" + yyyymmdd + "-";

        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime dayEnd = dayStart.plusDays(1);

        // 规范化 channel：空字符串当作 null
        String normalizedChannel = (channel != null && !channel.trim().isEmpty()) ? channel.trim() : null;

        synchronized (webGenerateLock) {
            LambdaQueryWrapper<VerificationKey> countWrapper = new LambdaQueryWrapper<>();
            countWrapper.likeRight(VerificationKey::getPurchaseOrderId, dayPrefix)
                    .ge(VerificationKey::getCreatedAt, dayStart)
                    .lt(VerificationKey::getCreatedAt, dayEnd);

            long usedToday = keyMapper.selectCount(countWrapper);
            if (usedToday + batchSize > dailyLimit) {
                long remaining = Math.max(0, dailyLimit - usedToday);
                throw new IllegalStateException("今日可生成额度不足，剩余 " + remaining + " 个（每日上限 " + dailyLimit + " 个）");
            }

            String batchId = dayPrefix + System.currentTimeMillis();
            LocalDateTime expiresAt = validDays > 0 ? LocalDateTime.now().plusDays(validDays) : null;
            return batchGenerateKeys(batchSize, keyType, batchId, expiresAt, normalizedChannel);
        }
    }

    /**
     * 查询所有已使用过的渠道（去重，排除 null）
     */
    public List<String> listDistinctChannels() {
        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.isNotNull(VerificationKey::getChannel)
                .select(VerificationKey::getChannel)
                .groupBy(VerificationKey::getChannel)
                .orderByAsc(VerificationKey::getChannel);
        return keyMapper.selectList(wrapper).stream()
                .map(VerificationKey::getChannel)
                .distinct()
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * 定时清理过期激活码：每小时执行一次
     * 将 expires_at < NOW() 且 status 仍为 active 的 key 批量更新为 expired
     */
    @Scheduled(fixedDelay = 3600000)
    public void autoExpireKeys() {
        LambdaUpdateWrapper<VerificationKey> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(VerificationKey::getStatus, "active")
                .isNotNull(VerificationKey::getExpiresAt)
                .lt(VerificationKey::getExpiresAt, LocalDateTime.now())
                .set(VerificationKey::getStatus, "expired");
        int count = keyMapper.update(null, updateWrapper);
        if (count > 0) {
            log.info("定时清理：已将 {} 个过期激活码状态更新为 expired", count);
        }
    }
}
