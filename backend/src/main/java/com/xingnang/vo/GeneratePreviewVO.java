package com.xingnang.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class GeneratePreviewVO {

    private Long tripId;
    private String tripTitle;
    private Integer days;
    private List<String> seasons;
    private List<String> activities;
    private List<PreviewItemVO> items;

    private Integer totalCount;
    private Integer selectedCount;
    private BigDecimal selectedWeight;
    private BigDecimal existingWeight;
    private BigDecimal projectedWeight;
    private BigDecimal budgetWeight;
    private Boolean projectedOverweight;
    private Integer essentialCount;
    private Integer downweightedCount;
    private Integer existsCount;

    /** LIVE 实时天气 / SEASON_FALLBACK 季节规则降级 */
    private String weatherSource;
    private String weatherMessage;
    private String weatherText;
    private String weatherTemp;
    private Integer tempMin;
    private Integer tempMax;
    private Boolean rainy;

    private List<String> ruleNotes;

    @Data
    public static class PreviewItemVO {
        private String key;
        private Long itemId;
        private String name;
        private String category;
        private Integer quantity;
        private BigDecimal weight;
        private Boolean essential;
        private Boolean selected;
        private String reason;
        private Boolean downweighted;
        private Boolean exists;
        private Integer existingQuantity;
        private BigDecimal recommendScore;
        private String source;
    }
}
