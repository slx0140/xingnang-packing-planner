package com.xingnang.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 单个分类的重量汇总：weight = SUM(trip_item.weight * trip_item.quantity)
 */
@Data
public class CategoryWeightVO {
    private String category;
    /** 该分类下的清单项条数 */
    private Integer itemCount;
    /** 该分类下的总件数（数量求和） */
    private Integer quantity;
    /** 该分类总重量（kg） */
    private BigDecimal weight;
    /** 占总重量百分比（0~100，保留 1 位小数） */
    private BigDecimal percent;
    /** 是否为最重分类 */
    private Boolean heaviest;
}
