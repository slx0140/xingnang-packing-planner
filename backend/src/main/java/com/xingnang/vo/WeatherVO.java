package com.xingnang.vo;

import lombok.Data;

@Data
public class WeatherVO {
    /** LIVE（主源 Open-Meteo）/ LIVE_BACKUP（备用源 wttr.in）/ SEASON_FALLBACK（降级季节规则） */
    private String source;
    private Boolean live;
    private String message;
    private String text;
    private Integer tempMin;
    private Integer tempMax;
    private Boolean rainy;
    private String fallbackReason;
}
