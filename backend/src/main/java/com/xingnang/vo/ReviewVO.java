package com.xingnang.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class ReviewVO {
    private Long tripId;
    private String tripTitle;
    private String destination;
    private String startDate;
    private String endDate;
    private Integer totalCount;
    private Integer usedCount;
    private Integer unusedCount;
    private BigDecimal usedWeight;
    private BigDecimal unusedWeight;
    private List<TripItemVO> items;
}
