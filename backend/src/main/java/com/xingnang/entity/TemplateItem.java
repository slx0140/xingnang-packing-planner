package com.xingnang.entity;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class TemplateItem {
    private Long id;
    private Long templateId;
    private Long itemId;
    private String name;
    private String category;
    private Integer quantity;
    private BigDecimal weight;
}
