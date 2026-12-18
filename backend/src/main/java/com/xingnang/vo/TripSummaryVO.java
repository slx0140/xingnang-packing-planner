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
}
