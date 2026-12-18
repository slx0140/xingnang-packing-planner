package com.xingnang.dto;

import lombok.Data;

import javax.validation.constraints.DecimalMax;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.math.BigDecimal;

@Data
public class TripItemAddRequest {

    /** 从物品库添加时传入；自定义物品为空 */
    private Long itemId;

    @Size(max = 30, message = "物品名称不能超过 30 个字")
    private String name;

    @Size(max = 30, message = "分类名称不能超过 30 个字")
    private String category;

    @NotNull(message = "请填写数量")
    @Min(value = 1, message = "数量至少为 1")
    @Max(value = 99, message = "数量不能超过 99")
    private Integer quantity;

    @DecimalMin(value = "0.01", message = "请填写不小于 0.01kg 的单件重量")
    @DecimalMax(value = "20", message = "单件重量不能超过 20kg")
    private BigDecimal weight;

    @Size(max = 120, message = "备注不能超过 120 个字")
    private String note;

    /** 发现重复物品时，是否合并数量 */
    private Boolean merge;
}
