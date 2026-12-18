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
    /** 本次合并的“我的必带物品”数量（启用且设为默认带入） */
    private Integer userDefaultCount;
    /** 被个人必带同名同分类覆盖、未重复推荐的公共规则条数 */
    private Integer userOverriddenCount;
    /** 本次按套装依赖递归展开带入的依赖项数量 */
    private Integer dependencyCount;
    /** 高风险遗漏提示（只提示不自动加入清单）；无匹配或全部已带时为空数组 */
    private List<RiskItemVO> riskItems;
    private Integer riskCount;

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
        /** 备注：个人必带取“我的必带物品”的备注；套装依赖为带入说明；其余为空串 */
        private String note;
        /** 套装依赖：父物品在公共物品库中的 id（source=DEPENDENCY 时有值） */
        private Long parentItemId;
        /** 套装依赖：父物品名称快照 */
        private String parentName;
    }

    /** 高风险遗漏提示项：不写入清单，用户确认后由 apply-omissions 补充 */
    @Data
    public static class RiskItemVO {
        private Long ruleId;
        private String ruleName;
        private String itemName;
        private String category;
        /** HIGH / MEDIUM */
        private String severity;
        private String message;
        /** 命中条件说明，例如“交通：飞机” */
        private String matchedText;
        /** 公共物品库中同名同分类物品 id；不存在时为空 */
        private Long itemId;
        /** 参考单件重量（公共物品默认重量；不存在时为 0.00） */
        private BigDecimal weight;
    }
}
