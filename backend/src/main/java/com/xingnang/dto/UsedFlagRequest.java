package com.xingnang.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

@Data
public class UsedFlagRequest {

    @NotNull(message = "请选择是否使用")
    private Boolean used;
}
