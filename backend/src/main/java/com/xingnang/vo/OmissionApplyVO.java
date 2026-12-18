package com.xingnang.vo;

import lombok.Data;

import java.util.List;

/**
 * 补充遗漏项的结果：createdCount 新写入清单，skippedCount 清单中已有跳过。
 */
@Data
public class OmissionApplyVO {

    private Integer createdCount;
    private Integer skippedCount;
    private Integer totalRequested;
    private List<Long> appliedRuleIds;
    private List<AppliedItem> appliedItems;

    @Data
    public static class AppliedItem {
        private Long ruleId;
        private String itemName;
        private String category;
        private Boolean created;
    }
}
