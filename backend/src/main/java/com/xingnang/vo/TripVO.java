package com.xingnang.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class TripVO {
    private Long id;
    private Long userId;
    private String title;
    private String destination;
    private LocalDate startDate;
    private LocalDate endDate;
    private Integer days;
    private String transport;
    private List<String> activities;
    /** 目的地类型（可选）：海滨 / 城市 / 山地 / 雪原，空串为未标注 */
    private String destinationType;
    private BigDecimal budgetWeight;
    private String status;
    private String weatherText;
    private String weatherTemp;
    private LocalDateTime createdAt;
    /** 距出发天数（服务端按 today → start_date 计算）：无日期或已结束为 null，行程中可为负数 */
    private Integer daysUntilStart;

    private Integer itemCount;
    private Integer packedCount;
    private BigDecimal totalWeight;
    private Integer progress;
    private Boolean overweight;
    private BigDecimal overweightAmount;
    private Integer essentialUnpackedCount;
    private List<String> essentialUnpackedNames;
    private Integer unusedCount;
    private BigDecimal unusedWeight;
}
