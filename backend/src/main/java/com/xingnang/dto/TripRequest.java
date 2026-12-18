package com.xingnang.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import javax.validation.constraints.DecimalMax;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
public class TripRequest {

    @NotBlank(message = "请填写旅行名称")
    @Size(max = 40, message = "旅行名称不能超过 40 个字")
    private String title;

    @NotBlank(message = "请填写目的地")
    @Size(max = 30, message = "目的地不能超过 30 个字")
    private String destination;

    @NotNull(message = "请选择出发日期")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate startDate;

    @NotNull(message = "请选择返程日期")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate endDate;

    @NotBlank(message = "请选择交通方式")
    private String transport;

    @NotEmpty(message = "请至少选择一项行程活动")
    private List<String> activities;

    /** 可选目的地类型：海滨 / 城市 / 山地 / 雪原，空串或 null 表示未标注 */
    @Size(max = 20, message = "目的地类型不能超过 20 个字")
    private String destinationType;

    @NotNull(message = "请填写行李重量预算")
    @DecimalMin(value = "0.5", message = "重量预算不能低于 0.5kg")
    @DecimalMax(value = "50", message = "重量预算不能高于 50kg")
    private BigDecimal budgetWeight;

    /** 仅编辑时使用：PLANNING / PACKING / COMPLETED */
    private String status;
}
