package com.xingnang.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class UserItemVO {
    private Long id;
    private String name;
    private String category;
    private Integer defaultQuantity;
    private BigDecimal defaultWeight;
    private Boolean alwaysInclude;
    private Boolean enabled;
    private String note;
    private Integer sortOrder;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
