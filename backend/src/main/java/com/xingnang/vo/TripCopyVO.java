package com.xingnang.vo;

import lombok.Data;

/**
 * 复制旅行的返回结果：只需把新旅行 ID 交给前端，随后跳转编辑页确认日期。
 */
@Data
public class TripCopyVO {
    private Long id;
    private Long sourceTripId;
    private String title;
    /** 复制过去的清单项条数 */
    private Integer copiedCount;
    /** 日期已置空，需用户重新选择出发与返程日期 */
    private Boolean needsSchedule;
}
