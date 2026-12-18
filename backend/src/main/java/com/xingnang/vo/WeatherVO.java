package com.xingnang.vo;

import lombok.Data;

@Data
public class WeatherVO {
    /** LIVE / SEASON_FALLBACK */
    private String source;
    private Boolean live;
    private String message;
    private String text;
    private Integer tempMin;
    private Integer tempMax;
    private Boolean rainy;
    private String fallbackReason;
}
