package com.xingnang.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 我的必带物品：仅属于单个用户，生成清单预览时按需合并，不影响历史 trip_item 快照。
 */
@Data
public class UserItem {
    private Long id;
    private Long userId;
    private String name;
    private String category;
    private Integer defaultQuantity;
    private BigDecimal defaultWeight;
    /** 1 每次生成清单默认带入 / 0 仅保存不自动带入 */
    private Integer alwaysInclude;
    /** 1 启用 / 0 停用（停用后不自动带入，记录保留） */
    private Integer enabled;
    private String note;
    private Integer sortOrder;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
