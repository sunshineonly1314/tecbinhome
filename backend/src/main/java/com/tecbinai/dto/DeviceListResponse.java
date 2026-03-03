package com.tecbinai.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 设备列表响应
 */
@Data
public class DeviceListResponse {
    
    /**
     * 最大设备数
     */
    private Integer deviceLimit;
    
    /**
     * 已绑定设备数
     */
    private Integer boundCount;
    
    /**
     * 设备列表
     */
    private List<DeviceItem> devices;
    
    @Data
    public static class DeviceItem {
        private String deviceId;
        private String deviceName;
        private String osInfo;
        private LocalDateTime firstBindAt;
        private LocalDateTime lastActiveAt;
        private Boolean isCurrent;  // 是否是当前设备
    }
}
