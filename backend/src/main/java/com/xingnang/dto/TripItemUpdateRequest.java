package com.xingnang.dto;

import lombok.Data;

import javax.validation.constraints.DecimalMax;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.Size;
import java.math.BigDecimal;

@Data
public class TripItemUpdateRequest {

    @Min(value = 1, message = "数量至少为 1")
    @Max(value = 99, message = "数量不能超过 99")
    private Integer quantity;

    /** 单件重量（kg），统一按 weight × quantity 汇总 */
    @DecimalMin(value = "0.01", message = "单件重量需在 0.01kg 到 20kg 之间")
    @DecimalMax(value = "20", message = "单件重量需在 0.01kg 到 20kg 之间")
    private BigDecimal weight;

    private Boolean packed;

    @Size(max = 120, message = "备注不能超过 120 个字")
    private String note;
}
