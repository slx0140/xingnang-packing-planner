package com.xingnang.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class User {
    private Long id;
    private String username;
    private String passwordHash;
    private String realName;
    private String email;
    private String phone;
    private String role;
    private LocalDateTime createdAt;
}
