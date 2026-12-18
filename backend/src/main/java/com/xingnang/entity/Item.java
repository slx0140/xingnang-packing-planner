package com.xingnang.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class Item {
    private Long id;
    private String name;
    private Long categoryId;
    private BigDecimal defaultWeight;
    private Integer essential;
    private String seasonTags;
    private String activityTags;
    private Integer isPublic;
    private Long createdBy;
    private LocalDateTime createdAt;

    /** 联表查询附加字段，不属于 item 表 */
    private String categoryName;
    private Integer categorySort;
}
