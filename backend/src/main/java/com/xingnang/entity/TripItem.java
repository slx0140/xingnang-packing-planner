package com.xingnang.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class TripItem {
    private Long id;
    private Long tripId;
    private Long itemId;
    private String name;
    private String category;
    private Integer quantity;
    private BigDecimal weight;
    private Integer packed;
    private String source;
    private Long parentItemId;
    private String parentName;
    private Integer usedFlag;
    private String note;
    private LocalDateTime createdAt;
}
