package com.xingnang.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ItemVO {
    private Long id;
    private String name;
    private Long categoryId;
    private String categoryName;
    private BigDecimal defaultWeight;
    private Boolean essential;
    private java.util.List<String> seasonTags;
    private java.util.List<String> activityTags;
    private Boolean isPublic;
    private Long createdBy;
    private LocalDateTime createdAt;
}
