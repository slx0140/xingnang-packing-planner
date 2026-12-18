package com.xingnang.dto;

import lombok.Data;

import javax.validation.Valid;
import javax.validation.constraints.DecimalMax;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

@Data
public class PreviewBatchRequest {

    @NotEmpty(message = "请至少选择一项要加入清单的物品")
    @Valid
    private List<BatchItem> items;

    @Data
    public static class BatchItem {

        private Long itemId;

        @NotBlank(message = "物品名称不能为空")
        @Size(max = 30, message = "物品名称不能超过 30 个字")
        private String name;

        @NotBlank(message = "物品分类不能为空")
        private String category;

        @NotNull(message = "物品数量不能为空")
        @Min(value = 1, message = "数量至少为 1")
        @Max(value = 99, message = "数量不能超过 99")
        private Integer quantity;

        @NotNull(message = "物品重量不能为空")
        @DecimalMin(value = "0", message = "重量不能为负数")
        @DecimalMax(value = "20", message = "单件重量不能超过 20kg")
        private BigDecimal weight;

        @Size(max = 120, message = "备注不能超过 120 个字")
        private String note;

        /** RULE / MANUAL / TEMPLATE / USER_DEFAULT / DEPENDENCY / OMISSION */
        private String source;

        /** 套装依赖：父物品 item.id（仅 source=DEPENDENCY 时保存） */
        private Long parentItemId;

        @Size(max = 60, message = "父项名称不能超过 60 个字")
        private String parentName;
    }
}
