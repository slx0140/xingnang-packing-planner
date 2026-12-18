package com.xingnang.dto;

import lombok.Data;

import javax.validation.constraints.DecimalMax;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

@Data
public class ItemSaveRequest {

    @NotBlank(message = "请填写物品名称")
    @Size(max = 30, message = "物品名称不能超过 30 个字")
    private String name;

    @NotNull(message = "请选择物品分类")
    private Long categoryId;

    @NotNull(message = "请填写默认单件重量")
    @DecimalMin(value = "0.01", message = "默认重量不能低于 0.01kg")
    @DecimalMax(value = "20", message = "默认重量不能高于 20kg")
    private BigDecimal defaultWeight;

    @NotNull(message = "请选择是否为必需品")
    private Boolean essential;

    @NotEmpty(message = "请至少选择一个适用季节")
    private List<String> seasonTags;

    @NotEmpty(message = "请至少选择一个适用活动")
    private List<String> activityTags;

    private Boolean isPublic;
}
