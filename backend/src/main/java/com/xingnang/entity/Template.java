package com.xingnang.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class Template {
    private Long id;
    private Long userId;
    private String name;
    private Integer isPublic;
    private LocalDateTime createdAt;
}
