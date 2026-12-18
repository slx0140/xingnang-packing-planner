package com.xingnang.dto;

import lombok.Data;

import java.util.List;

/**
 * 一键补充遗漏项请求：可传 ruleIds，或传生成预览返回的 riskItems（按 ruleId 识别）。
 */
@Data
public class ApplyOmissionRequest {

    private List<Long> ruleIds;

    private List<RiskRef> riskItems;

    @Data
    public static class RiskRef {
        private Long ruleId;
        private String itemName;
        private String category;
    }
}
