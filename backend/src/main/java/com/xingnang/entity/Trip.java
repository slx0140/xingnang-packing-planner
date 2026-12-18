package com.xingnang.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class Trip {
    private Long id;
    private Long userId;
    private String title;
    private String destination;
    private LocalDate startDate;
    private LocalDate endDate;
    private String transport;
    private String activities;
    private String destinationType;
    private BigDecimal budgetWeight;
    private String status;
    private String weatherText;
    private String weatherTemp;
    private LocalDateTime createdAt;
}
