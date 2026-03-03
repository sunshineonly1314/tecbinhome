package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 技术支持群二维码实体
 */
@Data
@TableName("support_qrcode_groups")
public class SupportQrcodeGroup {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 群类型：official=正式用户群，test=试用群
     */
    private String groupType;

    /**
     * 群显示名称
     */
    private String groupName;

    /**
     * 二维码图片原始数据
     */
    private byte[] qrcodeImage;

    /**
     * MIME 类型：image/png, image/jpeg, image/webp
     */
    private String imageMime;

    /**
     * 是否启用
     */
    private Boolean isEnabled;

    /**
     * 排序序号（用于稳定分配）
     */
    private Integer sortOrder;

    /**
     * 当前群人数（运维参考）
     */
    private Integer memberCount;

    /**
     * 群人数上限
     */
    private Integer maxMembers;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    /**
     * 二维码过期时间
     */
    private LocalDateTime expiredAt;
}
