package com.xingnang.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 高风险遗漏规则（只读配置，由预置 SQL 维护；GET /api/omission-rules 仅管理员可读）。
 */
@Data
public class OmissionRuleVO {
    private Long id;
    private String name;
    /** 限定交通方式；空为不限 */
    private String transport;
    /** 限定最少天数；NULL 为不限 */
    private Integer minDays;
    /** 限定最多天数；NULL 为不限 */
    private Integer maxDays;
    /** 限定活动标签；空为不限 */
    private String activityTag;
    /** 限定目的地类型；空为不限 */
    private String destinationType;
    private String requiredItemName;
    private String requiredCategory;
    /** HIGH / MEDIUM */
    private String severity;
    private String message;
    private Boolean enabled;
    private LocalDateTime createdAt;
}
