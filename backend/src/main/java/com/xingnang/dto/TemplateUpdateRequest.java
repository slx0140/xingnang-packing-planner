package com.xingnang.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@Data
public class TemplateUpdateRequest {

    @NotBlank(message = "请填写模板名称")
    @Size(max = 40, message = "模板名称不能超过 40 个字")
    private String name;

    private Boolean isPublic;
}
