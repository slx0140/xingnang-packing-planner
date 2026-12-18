package com.xingnang.dto;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.Size;

@Data
public class TripItemUpdateRequest {

    @Min(value = 1, message = "数量至少为 1")
    @Max(value = 99, message = "数量不能超过 99")
    private Integer quantity;

    private Boolean packed;

    @Size(max = 120, message = "备注不能超过 120 个字")
    private String note;
}
