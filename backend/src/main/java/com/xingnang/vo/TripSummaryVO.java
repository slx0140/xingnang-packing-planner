package com.xingnang.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class TripSummaryVO {
    private Long tripId;
    private Integer totalCount;
    private Integer packedCount;
    private Integer unpackedCount;
    private Integer essentialCount;
    private Integer essentialUnpackedCount;
    private List<String> essentialUnpackedNames;
    private BigDecimal totalWeight;
    private BigDecimal budgetWeight;
    private BigDecimal remainingWeight;
    private Boolean overweight;
    private BigDecimal overweightAmount;
    private BigDecimal weightPercent;
    private Integer progress;
    private Integer unusedCount;
    private BigDecimal unusedWeight;
    /** 分类重量列表（按重量从高到低），由 SQL 按 weight × quantity 汇总 */
    private List<com.xingnang.vo.CategoryWeightVO> categoryWeights;
    /** 最重分类名称（清单为空时为 null） */
    private String heaviestCategory;
    /** 最重分类重量（kg） */
    private BigDecimal heaviestCategoryWeight;
    /** 最重分类占总重量百分比 */
    private BigDecimal heaviestCategoryPercent;
}
