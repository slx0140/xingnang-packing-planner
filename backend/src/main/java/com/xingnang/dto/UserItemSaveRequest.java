package com.xingnang.dto;

import lombok.Data;

import javax.validation.constraints.DecimalMax;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * 新增 / 编辑“我的必带物品”。userId 一律不在此处，只从 JWT 读取。
 */
@Data
public class UserItemSaveRequest {

    @NotBlank(message = "请填写物品名称")
    @Size(max = 30, message = "物品名称不能超过 30 个字")
    private String name;

    @NotBlank(message = "请选择物品分类")
    @Size(max = 30, message = "物品分类不能超过 30 个字")
    private String category;

    @NotNull(message = "请填写默认数量")
    @Min(value = 1, message = "默认数量至少为 1")
    @Max(value = 99, message = "默认数量不能超过 99")
    private Integer defaultQuantity;

    @NotNull(message = "请填写单件重量")
    @DecimalMin(value = "0.01", message = "单件重量不能低于 0.01kg")
    @DecimalMax(value = "20", message = "单件重量不能超过 20kg")
    private BigDecimal defaultWeight;

    /** 是否每次生成新旅行清单时默认带入；新增不传按 false 处理，编辑不传保持原值 */
    private Boolean alwaysInclude;

    /** 是否启用；新增不传按 true 处理，编辑不传保持原值 */
    private Boolean enabled;

    @Size(max = 120, message = "备注不能超过 120 个字")
    private String note;

    private Integer sortOrder;
}
